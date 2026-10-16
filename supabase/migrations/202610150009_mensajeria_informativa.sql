-- Sprint 5, first increment. Private informational messages with server-approved templates.
begin;
create table public.plantillas_mensaje (
 codigo text primary key, texto text not null, rol text not null check(rol in ('AUTOR','CONSULTOR','AMBOS')), orden smallint not null
);
insert into public.plantillas_mensaje values
 ('COINCIDENCIA','Creo que este reporte podría coincidir con un objeto que busco.','CONSULTOR',1),
 ('ESTACION','¿La estación indicada es la referencia para consultar por este objeto?','CONSULTOR',2),
 ('REVISAR','¿Podrías revisar si la información de la publicación está actualizada?','CONSULTOR',3),
 ('REFERENCIA','La estación de referencia es la indicada en la publicación. Consulta allí el protocolo de recuperación.','AUTOR',4),
 ('ACTUALIZADO','He revisado la publicación. La información disponible es la indicada en el reporte.','AUTOR',5),
 ('PROTOCOLO','La recuperación debe gestionarse presencialmente en la estación, sin entregas directas entre usuarios.','AMBOS',6),
 ('GRACIAS','Gracias por la información.','AMBOS',7);
create table public.conversaciones (
 id uuid primary key default gen_random_uuid(),
 publicacion_id uuid not null references public.publicaciones(id) on delete cascade,
 autor_uid text not null references public.perfiles(firebase_uid) on delete cascade,
 consultor_uid text not null references public.perfiles(firebase_uid) on delete cascade,
 created_at timestamptz not null default now(), ultima_actividad timestamptz not null default now(),
 unique(publicacion_id,consultor_uid), check(autor_uid<>consultor_uid)
);
create table public.mensajes (
 id uuid primary key, conversacion_id uuid not null references public.conversaciones(id) on delete cascade,
 emisor_uid text not null references public.perfiles(firebase_uid) on delete cascade,
 plantilla_codigo text not null references public.plantillas_mensaje(codigo), created_at timestamptz not null default now()
);
create index conversaciones_autor on public.conversaciones(autor_uid,ultima_actividad desc,id desc);
create index conversaciones_consultor on public.conversaciones(consultor_uid,ultima_actividad desc,id desc);
create index mensajes_orden on public.mensajes(conversacion_id,created_at,id);
alter table public.plantillas_mensaje enable row level security;
alter table public.conversaciones enable row level security;
alter table public.mensajes enable row level security;
revoke all on public.plantillas_mensaje,public.conversaciones,public.mensajes from public,anon,authenticated;
grant select on public.plantillas_mensaje,public.conversaciones,public.mensajes to authenticated;
grant all on public.plantillas_mensaje,public.conversaciones,public.mensajes to service_role;
create policy plantillas_lectura on public.plantillas_mensaje for select to authenticated using(public.publicaciones_identidad_valida());
create policy conversaciones_lectura on public.conversaciones for select to authenticated
 using(public.publicaciones_identidad_valida() and (autor_uid=auth.jwt()->>'sub' or consultor_uid=auth.jwt()->>'sub'));
create policy mensajes_lectura on public.mensajes for select to authenticated
 using(public.publicaciones_identidad_valida() and exists(select 1 from public.conversaciones c where c.id=conversacion_id
 and (c.autor_uid=auth.jwt()->>'sub' or c.consultor_uid=auth.jwt()->>'sub')));
-- Narrow write RPCs: no direct INSERT/UPDATE/DELETE grants for Android.
create function public.abrir_conversacion(p_publicacion uuid) returns uuid
 language plpgsql security definer set search_path='' as $$
declare actor text:=auth.jwt()->>'sub'; author text; status text; result uuid;
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select p.autor_uid,p.estado into author,status from public.publicaciones p where p.id=p_publicacion for update;
 if not found or status<>'ACTIVA' or actor=author then raise exception 'Publicacion no disponible para consultas' using errcode='42501'; end if;
 insert into public.conversaciones(publicacion_id,autor_uid,consultor_uid) values(p_publicacion,author,actor)
 on conflict(publicacion_id,consultor_uid) do nothing;
 select c.id into result from public.conversaciones c where c.publicacion_id=p_publicacion and c.consultor_uid=actor;
 return result;
end;
$$;
create function public.enviar_mensaje(p_conversacion uuid,p_id uuid,p_plantilla text) returns uuid
 language plpgsql security definer set search_path='' as $$
declare actor text:=auth.jwt()->>'sub'; c public.conversaciones; previous public.mensajes; status text; allowed_role text; sent_at timestamptz;
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into c from public.conversaciones where id=p_conversacion;
 if not found or actor not in (c.autor_uid,c.consultor_uid) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select p.estado into status from public.publicaciones p where p.id=c.publicacion_id for update;
 if not found then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into previous from public.mensajes where id=p_id;
 if found then
   if previous.conversacion_id=p_conversacion and previous.emisor_uid=actor and previous.plantilla_codigo=p_plantilla then return p_id; end if;
   raise exception 'Identificador ya utilizado' using errcode='23505';
 end if;
 if status<>'ACTIVA' then raise exception 'Conversacion de solo lectura' using errcode='42501'; end if;
 select rol into allowed_role from public.plantillas_mensaje where codigo=p_plantilla;
 if not found or not (allowed_role='AMBOS' or (allowed_role='AUTOR' and actor=c.autor_uid)
 or (allowed_role='CONSULTOR' and actor=c.consultor_uid)) then raise exception 'Mensaje no permitido' using errcode='42501'; end if;
 insert into public.mensajes(id,conversacion_id,emisor_uid,plantilla_codigo,created_at) values(p_id,p_conversacion,actor,p_plantilla,clock_timestamp()) returning created_at into sent_at;
 update public.conversaciones set ultima_actividad=sent_at where id=p_conversacion;
 return p_id;
end;
$$;
create function public.listar_conversaciones(p_despues_fecha timestamptz default null,p_despues_id uuid default null)
 returns table(id uuid,publicacion_id uuid,titulo text,estado text,autor_uid text,ultima_actividad timestamptz,ultimo_texto text)
 language sql stable security definer set search_path='' as $$
 select c.id,c.publicacion_id,p.titulo,p.estado,c.autor_uid,c.ultima_actividad,last_message.texto
 from public.conversaciones c join public.publicaciones p on p.id=c.publicacion_id
 left join lateral(select t.texto from public.mensajes m join public.plantillas_mensaje t on t.codigo=m.plantilla_codigo
 where m.conversacion_id=c.id order by m.created_at desc,m.id desc limit 1) last_message on true
 where public.publicaciones_identidad_valida() and (c.autor_uid=auth.jwt()->>'sub' or c.consultor_uid=auth.jwt()->>'sub')
 and (p_despues_fecha is null or (c.ultima_actividad,c.id)<(p_despues_fecha,p_despues_id))
 order by c.ultima_actividad desc,c.id desc limit 30;
$$;
-- Only participants can read the conversation header even if the post is later withdrawn.
create function public.consultar_conversacion(p_id uuid)
 returns table(id uuid,publicacion_id uuid,titulo text,estado text,autor_uid text,ultima_actividad timestamptz,ultimo_texto text)
 language sql stable security definer set search_path='' as $$
 select c.id,c.publicacion_id,p.titulo,p.estado,c.autor_uid,c.ultima_actividad,null::text
 from public.conversaciones c join public.publicaciones p on p.id=c.publicacion_id
 where c.id=p_id and public.publicaciones_identidad_valida()
 and (c.autor_uid=auth.jwt()->>'sub' or c.consultor_uid=auth.jwt()->>'sub');
$$;
revoke all on function public.consultar_conversacion(uuid) from public,anon;
grant execute on function public.consultar_conversacion(uuid) to authenticated;
revoke all on function public.abrir_conversacion(uuid) from public,anon;
revoke all on function public.enviar_mensaje(uuid,uuid,text) from public,anon;
revoke all on function public.listar_conversaciones(timestamptz,uuid) from public,anon;
grant execute on function public.abrir_conversacion(uuid) to authenticated;
grant execute on function public.enviar_mensaje(uuid,uuid,text) to authenticated;
grant execute on function public.listar_conversaciones(timestamptz,uuid) to authenticated;
notify pgrst,'reload schema';
commit;
