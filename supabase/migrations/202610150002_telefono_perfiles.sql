begin;
alter table public.perfiles add column telefono text not null default ''
    check (char_length(telefono) <= 25 and telefono ~ '^[+0-9 ()-]*$');
grant insert (telefono), update (telefono) on public.perfiles to authenticated;
commit;
