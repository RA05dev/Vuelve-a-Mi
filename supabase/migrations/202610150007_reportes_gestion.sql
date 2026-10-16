-- Sprint 4. Owner-only edits and soft withdrawal; no recovery transitions yet.
begin;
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
     if new.estado not in ('ACTIVA','RETIRADA') then raise exception 'Transicion no permitida'; end if;
     if new.estado='RETIRADA' and (new.titulo,new.descripcion,new.categoria_id,new.estacion_id,new.fecha_suceso)
       is distinct from (old.titulo,old.descripcion,old.categoria_id,old.estacion_id,old.fecha_suceso) then
       raise exception 'Retirar no debe modificar el contenido';
     end if;
   else raise exception 'La publicacion ya no se puede modificar';
   end if;
 end if;
 if not exists(select 1 from public.categorias where id=new.categoria_id and activo) then
   -- An existing inactive category must not prevent withdrawal of an old report.
   if not (TG_OP='UPDATE' and new.estado='RETIRADA') then raise exception 'Categoria no disponible'; end if;
 end if;
 if new.estado='ACTIVA' and not exists(select 1 from storage.objects
   where bucket_id='publicaciones' and name=new.autor_uid||'/'||new.id::text||'/foto.jpg') then
   raise exception 'Falta subir la fotografia';
 end if;
 new.updated_at := now();
 return new;
end;
$$;
create policy publicaciones_gestionar_propias on public.publicaciones for update to authenticated
 using(autor_uid=auth.jwt()->>'sub' and estado='ACTIVA')
 with check(autor_uid=auth.jwt()->>'sub' and estado in ('ACTIVA','RETIRADA'));

-- Functions run under the caller's grants and RLS. Revision prevents stale overwrites.
create function public.editar_publicacion(p_id uuid,p_revision timestamptz,p_titulo text,
 p_descripcion text,p_categoria text,p_estacion smallint,p_fecha date)
 returns setof public.publicaciones language plpgsql security invoker set search_path='' as $$
begin
 return query update public.publicaciones set titulo=btrim(p_titulo),descripcion=btrim(p_descripcion),
 categoria_id=p_categoria,estacion_id=p_estacion,fecha_suceso=p_fecha
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA' and updated_at=p_revision returning *;
 if not found then raise exception 'Publicacion modificada o no disponible' using errcode='40001'; end if;
end;
$$;
create function public.retirar_publicacion(p_id uuid,p_revision timestamptz)
 returns setof public.publicaciones language plpgsql security invoker set search_path='' as $$
begin
 -- Repeat after an uncertain response is safe, but can never withdraw another account's post.
 return query select * from public.publicaciones where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='RETIRADA';
 if found then return; end if;
 return query update public.publicaciones set estado='RETIRADA'
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA' and updated_at=p_revision returning *;
 if not found then raise exception 'Publicacion modificada o no disponible' using errcode='40001'; end if;
end;
$$;
create function public.listar_reportes(p_vista text default 'TODOS',p_despues_fecha timestamptz default null,
 p_despues_id uuid default null,p_limite integer default 30)
 returns table(id uuid,titulo text,descripcion text,tipo text,estado text,fecha_suceso date,
 created_at timestamptz,foto_path text,estacion_nombre text,categoria_nombre text,total bigint)
 language sql stable security invoker set search_path='' as $$
 with filtered as (
 select p.*,count(*) over() cantidad from public.publicaciones p
 where (p_vista='MIAS' and p.autor_uid=auth.jwt()->>'sub' and p.estado in ('ACTIVA','RETIRADA','RECUPERADA'))
 or (p.estado='ACTIVA' and (p_vista='TODOS' or (p_vista='PERDIDOS' and p.tipo='PERDIDO')
   or (p_vista='ENCONTRADOS' and p.tipo='ENCONTRADO')))
 )
 select p.id,p.titulo,p.descripcion,p.tipo,p.estado,p.fecha_suceso,p.created_at,p.foto_path,e.nombre,c.nombre,p.cantidad
 from filtered p join public.estaciones e on e.id=p.estacion_id join public.categorias c on c.id=p.categoria_id
 where p_despues_fecha is null or (p.created_at,p.id)<(p_despues_fecha,p_despues_id)
 order by p.created_at desc,p.id desc limit greatest(1,least(coalesce(p_limite,30),50));
$$;
revoke all on function public.editar_publicacion(uuid,timestamptz,text,text,text,smallint,date) from public,anon;
revoke all on function public.retirar_publicacion(uuid,timestamptz) from public,anon;
revoke all on function public.listar_reportes(text,timestamptz,uuid,integer) from public,anon;
grant execute on function public.editar_publicacion(uuid,timestamptz,text,text,text,smallint,date) to authenticated;
grant execute on function public.retirar_publicacion(uuid,timestamptz) to authenticated;
grant execute on function public.listar_reportes(text,timestamptz,uuid,integer) to authenticated;
-- Storage policy is unchanged: active photos remain immutable; withdrawn images are owner-only via RLS.
notify pgrst,'reload schema';
commit;
