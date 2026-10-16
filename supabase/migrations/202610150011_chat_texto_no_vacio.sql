-- Reject whitespace-only messages even when requests bypass Android.
begin;
alter table public.mensajes add constraint mensajes_texto_no_vacio check(texto ~ '[^[:space:]]');
create or replace function public.enviar_texto(p_conversacion uuid,p_id uuid,p_texto text) returns uuid
 language plpgsql security definer set search_path='' as $$
declare actor text:=auth.jwt()->>'sub'; c public.conversaciones; previous public.mensajes;
 status text; sent_at timestamptz; body text:=btrim(p_texto);
begin
 if not coalesce(public.publicaciones_identidad_valida(),false) then raise exception 'Sin acceso' using errcode='42501'; end if;
 if body is null or char_length(body) not between 1 and 500 or body !~ '[^[:space:]]' then raise exception 'Texto entre 1 y 500 caracteres' using errcode='22023'; end if;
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
notify pgrst,'reload schema';
commit;
