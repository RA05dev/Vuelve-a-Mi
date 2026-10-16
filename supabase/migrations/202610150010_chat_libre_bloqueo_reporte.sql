-- Free text, conversation blocking and private abuse reports. Existing messages preserved.
begin;
alter table public.mensajes add column texto text;
update public.mensajes m set texto=t.texto from public.plantillas_mensaje t where t.codigo=m.plantilla_codigo;
alter table public.mensajes alter column texto set not null;
alter table public.mensajes alter column plantilla_codigo drop not null;
alter table public.mensajes add constraint mensajes_texto_limite check(char_length(btrim(texto)) between 1 and 500);
create table public.bloqueos_conversacion (
 conversacion_id uuid not null references public.conversaciones(id) on delete cascade,
 usuario_uid text not null references public.perfiles(firebase_uid) on delete cascade,
 created_at timestamptz not null default now(), primary key(conversacion_id,usuario_uid)
);
create table public.reportes_conversacion (
 id uuid primary key default gen_random_uuid(), conversacion_id uuid not null references public.conversaciones(id) on delete cascade,
 denunciante_uid text not null references public.perfiles(firebase_uid) on delete cascade,
 motivo text not null check(motivo in ('ENTREGA_DIRECTA','DATOS_PERSONALES','ACOSO_SPAM','OTRO')),
 estado text not null default 'PENDIENTE' check(estado in ('PENDIENTE','REVISADO')),
 created_at timestamptz not null default now(), unique(conversacion_id,denunciante_uid)
);
alter table public.bloqueos_conversacion enable row level security;
alter table public.reportes_conversacion enable row level security;
revoke all on public.bloqueos_conversacion,public.reportes_conversacion from public,anon,authenticated;
grant select on public.bloqueos_conversacion,public.reportes_conversacion to authenticated;
grant all on public.bloqueos_conversacion,public.reportes_conversacion to service_role;
create policy bloqueos_propios on public.bloqueos_conversacion for select to authenticated
 using(public.publicaciones_identidad_valida() and usuario_uid=auth.jwt()->>'sub');
create policy reportes_chat_propios on public.reportes_conversacion for select to authenticated
 using(public.publicaciones_identidad_valida() and denunciante_uid=auth.jwt()->>'sub');

create function public.enviar_texto(p_conversacion uuid,p_id uuid,p_texto text) returns uuid
 language plpgsql security definer set search_path='' as $$
declare actor text:=auth.jwt()->>'sub'; c public.conversaciones; previous public.mensajes;
 status text; sent_at timestamptz; body text:=btrim(p_texto);
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 if body is null or char_length(body) not between 1 and 500 then raise exception 'Texto entre 1 y 500 caracteres' using errcode='22023'; end if;
 select * into c from public.conversaciones where id=p_conversacion;
 if not found or actor not in (c.autor_uid,c.consultor_uid) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select p.estado into status from public.publicaciones p where p.id=c.publicacion_id for update;
 if not found then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into previous from public.mensajes where id=p_id;
 if found then
   if previous.conversacion_id=p_conversacion and previous.emisor_uid=actor and previous.texto=body then return p_id; end if;
   raise exception 'Identificador ya utilizado' using errcode='23505';
 end if;
 if status<>'ACTIVA' or exists(select 1 from public.bloqueos_conversacion where conversacion_id=p_conversacion) then
   raise exception 'Conversacion de solo lectura' using errcode='42501';
 end if;
 insert into public.mensajes(id,conversacion_id,emisor_uid,texto,created_at)
 values(p_id,p_conversacion,actor,body,clock_timestamp()) returning created_at into sent_at;
 update public.conversaciones set ultima_actividad=sent_at where id=p_conversacion;
 return p_id;
end;
$$;
-- Older builds still use templates; route them through the same blocking/length checks.
create or replace function public.enviar_mensaje(p_conversacion uuid,p_id uuid,p_plantilla text) returns uuid
 language plpgsql security definer set search_path='' as $$
declare c public.conversaciones; t public.plantillas_mensaje; actor text:=auth.jwt()->>'sub';
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into c from public.conversaciones where id=p_conversacion;
 if not found or actor not in(c.autor_uid,c.consultor_uid) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into t from public.plantillas_mensaje where codigo=p_plantilla;
 if not found or not(t.rol='AMBOS' or (t.rol='AUTOR' and actor=c.autor_uid) or (t.rol='CONSULTOR' and actor=c.consultor_uid)) then
   raise exception 'Mensaje no permitido' using errcode='42501';
 end if;
 return public.enviar_texto(p_conversacion,p_id,t.texto);
end;
$$;
create function public.bloquear_conversacion(p_conversacion uuid,p_bloquear boolean) returns boolean
 language plpgsql security definer set search_path='' as $$
declare c public.conversaciones; actor text:=auth.jwt()->>'sub';
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into c from public.conversaciones where id=p_conversacion;
 if not found or actor not in(c.autor_uid,c.consultor_uid) then raise exception 'Sin acceso' using errcode='42501'; end if;
 perform 1 from public.publicaciones where id=c.publicacion_id for update;
 if p_bloquear then insert into public.bloqueos_conversacion(conversacion_id,usuario_uid) values(p_conversacion,actor) on conflict do nothing;
 else delete from public.bloqueos_conversacion where conversacion_id=p_conversacion and usuario_uid=actor; end if;
 return exists(select 1 from public.bloqueos_conversacion where conversacion_id=p_conversacion and usuario_uid=actor);
end;
$$;
create function public.reportar_conversacion(p_conversacion uuid,p_motivo text) returns uuid
 language plpgsql security definer set search_path='' as $$
declare c public.conversaciones; actor text:=auth.jwt()->>'sub'; result uuid;
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 select * into c from public.conversaciones where id=p_conversacion;
 if not found or actor not in(c.autor_uid,c.consultor_uid) then raise exception 'Sin acceso' using errcode='42501'; end if;
 if p_motivo is null or p_motivo not in('ENTREGA_DIRECTA','DATOS_PERSONALES','ACOSO_SPAM','OTRO') then raise exception 'Motivo no valido' using errcode='22023'; end if;
 insert into public.reportes_conversacion(conversacion_id,denunciante_uid,motivo) values(p_conversacion,actor,p_motivo) on conflict do nothing;
 select id into result from public.reportes_conversacion where conversacion_id=p_conversacion and denunciante_uid=actor;
 return result;
end;
$$;
-- New return fields require replacing the two header functions, not only their bodies.
drop function public.listar_conversaciones(timestamptz,uuid);
drop function public.consultar_conversacion(uuid);
create function public.listar_conversaciones(p_despues_fecha timestamptz default null,p_despues_id uuid default null)
 returns table(id uuid,publicacion_id uuid,titulo text,estado text,autor_uid text,ultima_actividad timestamptz,ultimo_texto text,bloqueada boolean,bloqueada_por_mi boolean)
 language sql stable security definer set search_path='' as $$
 select c.id,c.publicacion_id,p.titulo,p.estado,c.autor_uid,c.ultima_actividad,last_message.texto,
 exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id=c.id),
 exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id=c.id and b.usuario_uid=auth.jwt()->>'sub')
 from public.conversaciones c join public.publicaciones p on p.id=c.publicacion_id
 left join lateral(select m.texto from public.mensajes m where m.conversacion_id=c.id order by m.created_at desc,m.id desc limit 1) last_message on true
 where public.publicaciones_identidad_valida() and (c.autor_uid=auth.jwt()->>'sub' or c.consultor_uid=auth.jwt()->>'sub')
 and(p_despues_fecha is null or(c.ultima_actividad,c.id)<(p_despues_fecha,p_despues_id))
 order by c.ultima_actividad desc,c.id desc limit 30;
$$;
create function public.consultar_conversacion(p_id uuid)
 returns table(id uuid,publicacion_id uuid,titulo text,estado text,autor_uid text,ultima_actividad timestamptz,ultimo_texto text,bloqueada boolean,bloqueada_por_mi boolean)
 language sql stable security definer set search_path='' as $$
 select c.id,c.publicacion_id,p.titulo,p.estado,c.autor_uid,c.ultima_actividad,null::text,
 exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id=c.id),
 exists(select 1 from public.bloqueos_conversacion b where b.conversacion_id=c.id and b.usuario_uid=auth.jwt()->>'sub')
 from public.conversaciones c join public.publicaciones p on p.id=c.publicacion_id
 where c.id=p_id and public.publicaciones_identidad_valida()
 and(c.autor_uid=auth.jwt()->>'sub' or c.consultor_uid=auth.jwt()->>'sub');
$$;
revoke all on function public.enviar_texto(uuid,uuid,text) from public,anon;
grant execute on function public.enviar_texto(uuid,uuid,text) to authenticated;
revoke all on function public.bloquear_conversacion(uuid,boolean) from public,anon;
grant execute on function public.bloquear_conversacion(uuid,boolean) to authenticated;
revoke all on function public.reportar_conversacion(uuid,text) from public,anon;
grant execute on function public.reportar_conversacion(uuid,text) to authenticated;
revoke all on function public.listar_conversaciones(timestamptz,uuid) from public,anon;
grant execute on function public.listar_conversaciones(timestamptz,uuid) to authenticated;
revoke all on function public.consultar_conversacion(uuid) from public,anon;
grant execute on function public.consultar_conversacion(uuid) to authenticated;
notify pgrst,'reload schema';
commit;
