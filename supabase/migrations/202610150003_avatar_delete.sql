begin;
create table public.account_deletions(firebase_uid text primary key, created_at timestamptz not null default now());
alter table public.account_deletions enable row level security;
revoke all on public.account_deletions from public, anon, authenticated;
grant all on public.account_deletions to service_role;
create function public.account_active() returns boolean language sql stable security definer set search_path='' as $$
 select not exists(select 1 from public.account_deletions where firebase_uid = auth.jwt()->>'sub');
$$;
revoke all on function public.account_active() from public;
grant execute on function public.account_active() to authenticated;
create policy perfiles_cuenta_activa on public.perfiles as restrictive for all to authenticated using (public.account_active()) with check(public.account_active());
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('avatars','avatars',false,1048576,array['image/jpeg']);
create policy avatar_propio on storage.objects for all to authenticated
using(bucket_id='avatars' and name=(auth.jwt()->>'sub')||'/avatar.jpg' and auth.jwt()->>'iss'='https://securetoken.google.com/vuelve-a-mi' and auth.jwt()->>'aud'='vuelve-a-mi' and public.account_active())
with check(bucket_id='avatars' and name=(auth.jwt()->>'sub')||'/avatar.jpg' and auth.jwt()->>'iss'='https://securetoken.google.com/vuelve-a-mi' and auth.jwt()->>'aud'='vuelve-a-mi' and public.account_active());
commit;
