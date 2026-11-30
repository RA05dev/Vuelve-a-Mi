-- Expone únicamente el nombre público del otro participante y el tipo de publicación
-- en conversaciones propias, sin abrir la política RLS de public.perfiles ni exponer teléfono ni correo.
begin;

drop function public.listar_conversaciones(timestamptz, uuid);
drop function public.consultar_conversacion(uuid);

create function public.listar_conversaciones(
    p_despues_fecha timestamptz default null,
    p_despues_id uuid default null
)
returns table(
    id uuid,
    publicacion_id uuid,
    titulo text,
    estado text,
    autor_uid text,
    ultima_actividad timestamptz,
    ultimo_texto text,
    bloqueada boolean,
    bloqueada_por_mi boolean,
    otro_nombre text,
    tipo text
)
language sql stable security definer set search_path='' as $$
    select
        c.id,
        c.publicacion_id,
        p.titulo,
        p.estado,
        c.autor_uid,
        c.ultima_actividad,
        last_message.texto,
        exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id = c.id),
        exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id = c.id and b.usuario_uid = auth.jwt()->>'sub'),
        otro.nombre,
        p.tipo
    from public.conversaciones c
    join public.publicaciones p on p.id = c.publicacion_id
    left join public.perfiles otro on otro.firebase_uid = case
        when c.autor_uid = auth.jwt()->>'sub' then c.consultor_uid
        else c.autor_uid
    end
    left join lateral (
        select m.texto
        from public.mensajes m
        where m.conversacion_id = c.id
        order by m.created_at desc, m.id desc
        limit 1
    ) last_message on true
    where public.publicaciones_identidad_valida()
      and (c.autor_uid = auth.jwt()->>'sub' or c.consultor_uid = auth.jwt()->>'sub')
      and (p_despues_fecha is null or (c.ultima_actividad, c.id) < (p_despues_fecha, p_despues_id))
    order by c.ultima_actividad desc, c.id desc
    limit 30;
$$;

create function public.consultar_conversacion(p_id uuid)
returns table(
    id uuid,
    publicacion_id uuid,
    titulo text,
    estado text,
    autor_uid text,
    ultima_actividad timestamptz,
    ultimo_texto text,
    bloqueada boolean,
    bloqueada_por_mi boolean,
    otro_nombre text,
    tipo text
)
language sql stable security definer set search_path='' as $$
    select
        c.id,
        c.publicacion_id,
        p.titulo,
        p.estado,
        c.autor_uid,
        c.ultima_actividad,
        null::text,
        exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id = c.id),
        exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id = c.id and b.usuario_uid = auth.jwt()->>'sub'),
        otro.nombre,
        p.tipo
    from public.conversaciones c
    join public.publicaciones p on p.id = c.publicacion_id
    left join public.perfiles otro on otro.firebase_uid = case
        when c.autor_uid = auth.jwt()->>'sub' then c.consultor_uid
        else c.autor_uid
    end
    where c.id = p_id
      and public.publicaciones_identidad_valida()
      and (c.autor_uid = auth.jwt()->>'sub' or c.consultor_uid = auth.jwt()->>'sub');
$$;

revoke all on function public.listar_conversaciones(timestamptz, uuid) from public, anon;
revoke all on function public.consultar_conversacion(uuid) from public, anon;
grant execute on function public.listar_conversaciones(timestamptz, uuid) to authenticated;
grant execute on function public.consultar_conversacion(uuid) to authenticated;

notify pgrst, 'reload schema';
commit;
