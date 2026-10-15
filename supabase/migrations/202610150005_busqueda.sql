-- Sprint 3: read-only server search. SECURITY INVOKER preserves existing RLS.
begin;
create function public.filtrar_publicaciones(
 p_texto text default '', p_categoria text default null, p_estacion integer default null,
 p_tipo text default null, p_fecha_desde date default null
) returns setof public.publicaciones language sql stable security invoker set search_path='' as $$
 select p.* from public.publicaciones p
 where p.estado='ACTIVA'
 and position(lower(btrim(coalesce(p_texto,''))) in lower(p.titulo||' '||p.descripcion)) > 0
 and (p_categoria is null or p.categoria_id=p_categoria)
 and (p_estacion is null or p.estacion_id=p_estacion)
 and (p_tipo is null or p.tipo=p_tipo)
 and (p_fecha_desde is null or p.fecha_suceso>=p_fecha_desde);
$$;
create function public.buscar_publicaciones(
 p_texto text default '', p_categoria text default null, p_estacion integer default null,
 p_tipo text default null, p_fecha_desde date default null,
 p_despues_fecha timestamptz default null, p_despues_id uuid default null, p_limite integer default 30
) returns table(
 id uuid,titulo text,descripcion text,tipo text,fecha_suceso date,created_at timestamptz,
 foto_path text,estacion_id smallint,estacion_nombre text,categoria_nombre text,
 latitud double precision,longitud double precision,total bigint
) language sql stable security invoker set search_path='' as $$
 with filtered as (
  select p.*, count(*) over() as cantidad
  from public.filtrar_publicaciones(p_texto,p_categoria,p_estacion,p_tipo,p_fecha_desde) p
 )
 select p.id,p.titulo,p.descripcion,p.tipo,p.fecha_suceso,p.created_at,p.foto_path,
        p.estacion_id,e.nombre,c.nombre,e.latitud,e.longitud,p.cantidad
 from filtered p join public.estaciones e on e.id=p.estacion_id
 join public.categorias c on c.id=p.categoria_id
 where p_despues_fecha is null or (p.created_at,p.id)<(p_despues_fecha,p_despues_id)
 order by p.created_at desc,p.id desc
 limit greatest(1,least(coalesce(p_limite,30),50));
$$;
create function public.buscar_publicaciones_mapa(
 p_texto text default '', p_categoria text default null, p_estacion integer default null,
 p_tipo text default null, p_fecha_desde date default null
) returns table(estacion_id smallint,estacion_nombre text,latitud double precision,longitud double precision,
 total bigint,perdidos bigint,encontrados bigint)
 language sql stable security invoker set search_path='' as $$
 select e.id,e.nombre,e.latitud,e.longitud,count(*),
 count(*) filter(where p.tipo='PERDIDO'),count(*) filter(where p.tipo='ENCONTRADO')
 from public.filtrar_publicaciones(p_texto,p_categoria,p_estacion,p_tipo,p_fecha_desde) p
 join public.estaciones e on e.id=p.estacion_id
 group by e.id,e.nombre,e.latitud,e.longitud order by e.id;
$$;
revoke all on function public.filtrar_publicaciones(text,text,integer,text,date) from public,anon;
revoke all on function public.buscar_publicaciones(text,text,integer,text,date,timestamptz,uuid,integer) from public,anon;
revoke all on function public.buscar_publicaciones_mapa(text,text,integer,text,date) from public,anon;
grant execute on function public.filtrar_publicaciones(text,text,integer,text,date) to authenticated;
grant execute on function public.buscar_publicaciones(text,text,integer,text,date,timestamptz,uuid,integer) to authenticated;
grant execute on function public.buscar_publicaciones_mapa(text,text,integer,text,date) to authenticated;
create index publicaciones_fecha_suceso on public.publicaciones(fecha_suceso,created_at desc,id desc) where estado='ACTIVA';
notify pgrst, 'reload schema';
commit;
