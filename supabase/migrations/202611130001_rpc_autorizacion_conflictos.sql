-- Normaliza las respuestas de autorización y concurrencia de las RPC de gestión.
-- 42501 se traduce a HTTP 403 para usuarios autenticados.
-- PT409 se traduce a HTTP 409 para estados o revisiones desactualizados.
begin;

create or replace function public.editar_publicacion(
 p_id uuid,p_revision timestamptz,p_titulo text,p_descripcion text,
 p_categoria text,p_estacion smallint,p_fecha date
) returns setof public.publicaciones
language plpgsql security invoker set search_path='' as $$
begin
 if not exists(
   select 1 from public.publicaciones
   where id=p_id and autor_uid=auth.jwt()->>'sub'
 ) then
   raise exception 'Sin acceso a la publicación' using errcode='42501';
 end if;

 if not exists(
   select 1 from public.publicaciones
   where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA'
 ) then
   raise sqlstate 'PT409' using message='La publicación ya no está activa';
 end if;

 return query update public.publicaciones
 set titulo=btrim(p_titulo),descripcion=btrim(p_descripcion),categoria_id=p_categoria,
     estacion_id=p_estacion,fecha_suceso=p_fecha
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA' and updated_at=p_revision
 returning *;

 if not found then
   raise sqlstate 'PT409' using message='La publicación fue modificada por otra operación';
 end if;
end;
$$;

create or replace function public.retirar_publicacion(p_id uuid,p_revision timestamptz)
returns setof public.publicaciones
language plpgsql security invoker set search_path='' as $$
begin
 -- Reintentar después de una respuesta incierta es seguro para el propietario.
 return query select * from public.publicaciones
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='RETIRADA';
 if found then return; end if;

 if not exists(
   select 1 from public.publicaciones
   where id=p_id and autor_uid=auth.jwt()->>'sub'
 ) then
   raise exception 'Sin acceso a la publicación' using errcode='42501';
 end if;

 if not exists(
   select 1 from public.publicaciones
   where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA'
 ) then
   raise sqlstate 'PT409' using message='La publicación ya no está activa';
 end if;

 return query update public.publicaciones set estado='RETIRADA'
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA' and updated_at=p_revision
 returning *;

 if not found then
   raise sqlstate 'PT409' using message='La publicación fue modificada por otra operación';
 end if;
end;
$$;

create or replace function public.recuperar_publicacion(p_id uuid,p_revision timestamptz)
returns setof public.publicaciones
language plpgsql security invoker set search_path='' as $$
begin
 -- Reintentar después de una respuesta incierta es seguro para el propietario.
 return query select * from public.publicaciones
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='RECUPERADA';
 if found then return; end if;

 if not exists(
   select 1 from public.publicaciones
   where id=p_id and autor_uid=auth.jwt()->>'sub'
 ) then
   raise exception 'Sin acceso a la publicación' using errcode='42501';
 end if;

 if not exists(
   select 1 from public.publicaciones
   where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA'
 ) then
   raise sqlstate 'PT409' using message='La publicación ya no está activa';
 end if;

 return query update public.publicaciones set estado='RECUPERADA'
 where id=p_id and autor_uid=auth.jwt()->>'sub' and estado='ACTIVA' and updated_at=p_revision
 returning *;

 if not found then
   raise sqlstate 'PT409' using message='La publicación fue modificada por otra operación';
 end if;
end;
$$;

revoke all on function public.editar_publicacion(uuid,timestamptz,text,text,text,smallint,date) from public,anon;
revoke all on function public.retirar_publicacion(uuid,timestamptz) from public,anon;
revoke all on function public.recuperar_publicacion(uuid,timestamptz) from public,anon;
grant execute on function public.editar_publicacion(uuid,timestamptz,text,text,text,smallint,date) to authenticated;
grant execute on function public.retirar_publicacion(uuid,timestamptz) to authenticated;
grant execute on function public.recuperar_publicacion(uuid,timestamptz) to authenticated;

notify pgrst,'reload schema';
commit;
