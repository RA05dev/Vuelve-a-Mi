-- Sprint 1: propuesta para ejecutar una vez en Supabase de desarrollo.
-- Identidad externa Firebase; no depende de auth.users ni guarda contraseñas.
begin;

create table public.perfiles (
    firebase_uid text primary key check (char_length(firebase_uid) between 1 and 128),
    nombre text not null check (char_length(btrim(nombre)) between 1 and 100),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create function public.perfiles_conservar_identidad()
returns trigger language plpgsql set search_path = '' as $$
begin
    if new.firebase_uid is distinct from old.firebase_uid then
        raise exception 'La identidad del perfil no se puede cambiar';
    end if;
    new.created_at := old.created_at;
    new.updated_at := now();
    return new;
end;
$$;

create trigger perfiles_actualizar_fecha
before update on public.perfiles
for each row execute function public.perfiles_conservar_identidad();

alter table public.perfiles enable row level security;
revoke all on public.perfiles from anon, authenticated;
grant select on public.perfiles to authenticated;
grant insert (firebase_uid, nombre) on public.perfiles to authenticated;
grant update (firebase_uid, nombre) on public.perfiles to authenticated;

create policy perfiles_proyecto_firebase on public.perfiles
as restrictive for all to authenticated
using (
    (select auth.jwt()->>'iss') = 'https://securetoken.google.com/vuelve-a-mi'
    and (select auth.jwt()->>'aud') = 'vuelve-a-mi'
)
with check (
    (select auth.jwt()->>'iss') = 'https://securetoken.google.com/vuelve-a-mi'
    and (select auth.jwt()->>'aud') = 'vuelve-a-mi'
);

create policy perfiles_leer_propios on public.perfiles
for select to authenticated
using (firebase_uid = (select auth.jwt()->>'sub'));

create policy perfiles_crear_propios on public.perfiles
for insert to authenticated
with check (firebase_uid = (select auth.jwt()->>'sub'));

create policy perfiles_editar_propios on public.perfiles
for update to authenticated
using (firebase_uid = (select auth.jwt()->>'sub'))
with check (firebase_uid = (select auth.jwt()->>'sub'));

commit;
