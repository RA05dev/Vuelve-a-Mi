-- Independent scope/status/type filters. Keep the previous RPC for older clients.
begin;
create function public.listar_reportes_filtrados(p_ambito text default 'COMUNIDAD',p_estado text default 'ACTIVA',
 p_tipo text default 'TODOS',p_despues_fecha timestamptz default null,p_despues_id uuid default null,p_limite integer default 30)
returns table(id uuid,titulo text,descripcion text,tipo text,estado text,fecha_suceso date,
 created_at timestamptz,foto_path text,estacion_nombre text,categoria_nombre text,total bigint)
language sql stable security invoker set search_path='' as $$
 with filtered as (
 select p.*,count(*) over() cantidad from public.publicaciones p
 where ((p_ambito='COMUNIDAD' and p_estado in ('ACTIVA','RECUPERADA'))
     or (p_ambito='MIAS' and p.autor_uid=auth.jwt()->>'sub' and p_estado in ('ACTIVA','RETIRADA','RECUPERADA')))
 and p.estado=p_estado and (p_tipo='TODOS' or (p_tipo in ('PERDIDO','ENCONTRADO') and p.tipo=p_tipo))
 )
 select p.id,p.titulo,p.descripcion,p.tipo,p.estado,p.fecha_suceso,p.created_at,p.foto_path,e.nombre,c.nombre,p.cantidad
 from filtered p join public.estaciones e on e.id=p.estacion_id join public.categorias c on c.id=p.categoria_id
 where p_despues_fecha is null or (p.created_at,p.id)<(p_despues_fecha,p_despues_id)
 order by p.created_at desc,p.id desc limit greatest(1,least(coalesce(p_limite,30),50));
$$;
revoke all on function public.listar_reportes_filtrados(text,text,text,timestamptz,uuid,integer) from public,anon;
grant execute on function public.listar_reportes_filtrados(text,text,text,timestamptz,uuid,integer) to authenticated;
notify pgrst,'reload schema';
commit;
