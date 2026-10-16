-- Sprint 6. Self-declared recovery; no station/operator validation recorded.
begin;
alter table public.publicaciones add column recuperada_at timestamptz;
alter table public.publicaciones add column recuperada_por text;
alter table public.publicaciones add constraint publicaciones_recuperacion_autor check(
 (estado='RECUPERADA' and recuperada_at is not null and recuperada_por is not null and recuperada_por=autor_uid)
 or (estado<>'RECUPERADA' and recuperada_at is null and recuperada_por is null));
create or replace function public.publicaciones_controlar_cambios() returns trigger
language plpgsql security definer set search_path='' as $$
begin
 if TG_OP='INSERT' then
   if new.estado <> 'BORRADOR' then raise exception 'Crear primero un borrador'; end if;
   new.created_at := now();
 else
   if new.id <> old.id or new.autor_uid <> old.autor_uid or new.tipo <> old.tipo then
     raise exception 'La identidad y el tipo no se pueden cambiar';
   end if;
   new.created_at := old.created_at;
   if old.estado='BORRADOR' then
     if new.estado not in ('BORRADOR','ACTIVA') then raise exception 'Transicion no permitida'; end if;
   elsif old.estado='ACTIVA' then
     if new.estado not in ('ACTIVA','RETIRADA','RECUPERADA') then raise exception 'Transicion no permitida'; end if;
     if new.estado in ('RETIRADA','RECUPERADA') and (new.titulo,new.descripcion,new.categoria_id,new.estacion_id,new.fecha_suceso)
       is distinct from (old.titulo,old.descripcion,old.categoria_id,old.estacion_id,old.fecha_suceso) then
       raise exception 'Cerrar un reporte no debe modificar el contenido';
     end if;
   else raise exception 'La publicacion ya no se puede modificar';
   end if;
 end if;
 if not exists(select 1 from public.categorias where id=new.categoria_id and activo) then
   -- An existing inactive category must not prevent withdrawal of an old report.
   if not (TG_OP='UPDATE' and new.estado in ('RETIRADA','RECUPERADA')) then raise exception 'Categoria no disponible'; end if;
 end if;
 if new.estado='ACTIVA' and not exists(select 1 from storage.objects
   where bucket_id='publicaciones' and name=new.autor_uid||'/'||new.id::text||'/foto.jpg') then
   raise exception 'Falta subir la fotografia';
 end if;
 if new.estado='RECUPERADA' then
   if TG_OP <> 'UPDATE' or not coalesce(public.publicaciones_identidad_valida(),false)
      or (auth.jwt()->>'sub') is distinct from old.autor_uid then
     raise exception 'Solo el autor puede declarar la recuperacion' using errcode='42501';
   end if;
   new.recuperada_at := clock_timestamp();
   new.recuperada_por := old.autor_uid;
 else
   new.recuperada_at := null;
   new.recuperada_por := null;
 end if;
 new.updated_at := now();
 return new;
end;
$$;

alter policy publicaciones_gestionar_propias on public.publicaciones
 using(autor_uid=auth.jwt()->>'sub' and estado='ACTIVA')
 with check(autor_uid=auth.jwt()->>'sub' and estado in ('ACTIVA','RETIRADA','RECUPERADA'));
create function public.recuperar_publicacion(p_id uuid,p_revision timestamptz) returns setof public.publicaciones
 language plpgsql security invoker set search_path='' as $$
begin
 -- A retry after an uncertain response returns the author's already recovered record.
 return query select * from public.publicaciones where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='RECUPERADA';
 if found then return; end if;
 return query update public.publicaciones set estado='RECUPERADA'
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA' and updated_at=p_revision returning *;
 if not found then raise exception 'Publicacion modificada o no disponible' using errcode='40001'; end if;
end;
$$;
revoke all on function public.recuperar_publicacion(uuid,timestamptz) from public,anon;
grant execute on function public.recuperar_publicacion(uuid,timestamptz) to authenticated;
create or replace function public.listar_reportes(p_vista text default 'TODOS',p_despues_fecha timestamptz default null,
 p_despues_id uuid default null,p_limite integer default 30)
 returns table(id uuid,titulo text,descripcion text,tipo text,estado text,fecha_suceso date,
 created_at timestamptz,foto_path text,estacion_nombre text,categoria_nombre text,total bigint)
 language sql stable security invoker set search_path='' as $$
 with filtered as (
 select p.*,count(*) over() cantidad from public.publicaciones p
 where (p_vista='MIAS' and p.autor_uid=auth.jwt()->>'sub' and p.estado in ('ACTIVA','RETIRADA','RECUPERADA'))
 or (p_vista='RECUPERADOS' and p.estado='RECUPERADA')
 or (p_vista='RETIRADOS' and p.autor_uid=auth.jwt()->>'sub' and p.estado='RETIRADA')
 or (p.estado='ACTIVA' and (p_vista='TODOS' or (p_vista='PERDIDOS' and p.tipo='PERDIDO')
   or (p_vista='ENCONTRADOS' and p.tipo='ENCONTRADO')))
 )
 select p.id,p.titulo,p.descripcion,p.tipo,p.estado,p.fecha_suceso,p.created_at,p.foto_path,e.nombre,c.nombre,p.cantidad
 from filtered p join public.estaciones e on e.id=p.estacion_id join public.categorias c on c.id=p.categoria_id
 where p_despues_fecha is null or (p.created_at,p.id)<(p_despues_fecha,p_despues_id)
 order by p.created_at desc,p.id desc limit greatest(1,least(coalesce(p_limite,30),50));
$$;
create index publicaciones_recuperadas on public.publicaciones(created_at desc,id desc) where estado='RECUPERADA';
-- Existing SELECT and Storage policies already expose RECUPERADA to signed-in users.
-- Send-message RPCs already require ACTIVA, so recovered conversations become read-only.
notify pgrst,'reload schema';
commit;
