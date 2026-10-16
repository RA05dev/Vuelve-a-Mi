-- Approximate user dates: +/-5 days; prioritize chronologically consistent pairs.
begin;
create or replace function public.coincidencias_publicacion(p_id uuid)
returns table(id uuid,titulo text,descripcion text,tipo text,estado text,fecha_suceso date,
 created_at timestamptz,foto_path text,estacion_nombre text,categoria_nombre text,total bigint)
language sql stable security invoker set search_path='' as $$
 with origen as (
 select p.*,e.orden from public.publicaciones p join public.estaciones e on e.id=p.estacion_id
 where p.id=p_id and p.autor_uid=auth.jwt()->>'sub' and p.estado='ACTIVA'
 and public.publicaciones_identidad_valida()
 ), candidatos as (
 select p.*,e.nombre estacion_nombre,c.nombre categoria_nombre,
 abs(e.orden-o.orden) distancia,
 ts_rank(to_tsvector('pg_catalog.spanish',p.titulo||' '||p.descripcion),
         plainto_tsquery('pg_catalog.spanish',o.titulo)) similitud,
 abs(p.fecha_suceso-o.fecha_suceso) dias,
 case when o.tipo='PERDIDO' then p.fecha_suceso<o.fecha_suceso
      else o.fecha_suceso<p.fecha_suceso end revisar_fechas
 from origen o join public.publicaciones p on p.estado='ACTIVA' and p.tipo<>o.tipo
 and p.autor_uid<>o.autor_uid and p.categoria_id=o.categoria_id
 join public.estaciones e on e.id=p.estacion_id
 join public.categorias c on c.id=p.categoria_id
 where abs(p.fecha_suceso-o.fecha_suceso)<=5
 )
 select p.id,p.titulo,p.descripcion,p.tipo,p.estado,p.fecha_suceso,p.created_at,p.foto_path,
 p.estacion_nombre,p.categoria_nombre,count(*) over()
 from candidatos p order by p.revisar_fechas,p.distancia,p.similitud desc,p.dias,p.created_at desc,p.id desc limit 20;
$$;
revoke all on function public.coincidencias_publicacion(uuid) from public,anon;
grant execute on function public.coincidencias_publicacion(uuid) to authenticated;
notify pgrst,'reload schema';
commit;
