-- Owner-only quick filter; preserve existing RLS and function grants.
begin;
create or replace function public.listar_reportes(p_vista text default 'TODOS',p_despues_fecha timestamptz default null,
 p_despues_id uuid default null,p_limite integer default 30)
 returns table(id uuid,titulo text,descripcion text,tipo text,estado text,fecha_suceso date,
 created_at timestamptz,foto_path text,estacion_nombre text,categoria_nombre text,total bigint)
 language sql stable security invoker set search_path='' as $$
 with filtered as (
 select p.*,count(*) over() cantidad from public.publicaciones p
 where (p_vista='MIAS' and p.autor_uid=auth.jwt()->>'sub' and p.estado in ('ACTIVA','RETIRADA','RECUPERADA'))
 or (p_vista='RETIRADOS' and p.autor_uid=auth.jwt()->>'sub' and p.estado='RETIRADA')
 or (p.estado='ACTIVA' and (p_vista='TODOS' or (p_vista='PERDIDOS' and p.tipo='PERDIDO')
   or (p_vista='ENCONTRADOS' and p.tipo='ENCONTRADO')))
 )
 select p.id,p.titulo,p.descripcion,p.tipo,p.estado,p.fecha_suceso,p.created_at,p.foto_path,e.nombre,c.nombre,p.cantidad
 from filtered p join public.estaciones e on e.id=p.estacion_id join public.categorias c on c.id=p.categoria_id
 where p_despues_fecha is null or (p.created_at,p.id)<(p_despues_fecha,p_despues_id)
 order by p.created_at desc,p.id desc limit greatest(1,least(coalesce(p_limite,30),50));
$$;
notify pgrst,'reload schema';
commit;
