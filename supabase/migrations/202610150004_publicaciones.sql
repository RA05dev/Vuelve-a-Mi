-- Sprint 2. Firebase UID is text; the client never receives administrative credentials.
begin;
create table public.categorias (
 id text primary key, nombre text not null unique, activo boolean not null default true
);
insert into public.categorias(id,nombre) values
 ('documentos','Documentos'), ('electronica','Electrónica'), ('ropa','Ropa'),
 ('accesorios','Accesorios'), ('mochilas','Mochilas y bolsos'), ('llaves','Llaves'),
 ('billeteras','Billeteras'), ('otros','Otros');
create table public.estaciones (
 id smallint primary key, nombre text not null unique, orden smallint not null unique,
 latitud double precision, longitud double precision,
 check(latitud between -90 and 90), check(longitud between -180 and 180)
);
insert into public.estaciones(id,nombre,orden) values
 (1,'Villa El Salvador',1),
 (2,'Parque Industrial',2),
 (3,'Pumacahua',3),
 (4,'Villa María',4),
 (5,'María Auxiliadora',5),
 (6,'San Juan',6),
 (7,'Atocongo',7),
 (8,'Jorge Chávez',8),
 (9,'Ayacucho',9),
 (10,'Cabitos',10),
 (11,'Angamos',11),
 (12,'San Borja Sur',12),
 (13,'La Cultura',13),
 (14,'Nicolás Arriola',14),
 (15,'Gamarra',15),
 (16,'Miguel Grau',16),
 (17,'El Ángel',17),
 (18,'Presbítero Maestro',18),
 (19,'Caja de Agua',19),
 (20,'Pirámide del Sol',20),
 (21,'Los Jardines',21),
 (22,'Los Postes',22),
 (23,'San Carlos',23),
 (24,'San Martín',24),
 (25,'Santa Rosa',25),
 (26,'Bayóvar',26);
create table public.publicaciones (
 id uuid primary key default gen_random_uuid(),
 autor_uid text not null references public.perfiles(firebase_uid) on delete cascade,
 tipo text not null check(tipo in ('PERDIDO','ENCONTRADO')),
 titulo text not null check(char_length(btrim(titulo)) between 3 and 100),
 descripcion text not null check(char_length(btrim(descripcion)) between 10 and 1500),
 categoria_id text not null references public.categorias(id),
 estacion_id smallint not null references public.estaciones(id),
 fecha_suceso date not null check(fecha_suceso <= (now() at time zone 'America/Lima')::date),
 estado text not null default 'BORRADOR' check(estado in ('BORRADOR','ACTIVA','RECUPERADA','RETIRADA')),
 foto_path text generated always as (autor_uid || '/' || id::text || '/foto.jpg') stored unique,
 created_at timestamptz not null default now(), updated_at timestamptz not null default now()
);
create index publicaciones_recientes on public.publicaciones(created_at desc) where estado='ACTIVA';
create index publicaciones_autor on public.publicaciones(autor_uid);
create index publicaciones_estacion_tipo on public.publicaciones(estacion_id,tipo,created_at desc);
create index publicaciones_categoria on public.publicaciones(categoria_id);

create function public.publicaciones_identidad_valida() returns boolean language sql stable set search_path='' as $$
 select auth.jwt()->>'iss'='https://securetoken.google.com/vuelve-a-mi'
 and auth.jwt()->>'aud'='vuelve-a-mi' and public.account_active();
$$;
revoke all on function public.publicaciones_identidad_valida() from public;
grant execute on function public.publicaciones_identidad_valida() to authenticated;

create function public.publicaciones_controlar_cambios() returns trigger language plpgsql security definer set search_path='' as $$
begin
 if TG_OP='INSERT' then
   if new.estado <> 'BORRADOR' then raise exception 'Crear primero un borrador'; end if;
   new.created_at := now();
 else
   if new.id <> old.id or new.autor_uid <> old.autor_uid or new.tipo <> old.tipo then
     raise exception 'La identidad y el tipo no se pueden cambiar';
   end if;
   if old.estado <> 'BORRADOR' then raise exception 'La edicion de publicaciones activas aun no esta habilitada'; end if;
   new.created_at := old.created_at;
 end if;
 if new.estado not in ('BORRADOR','ACTIVA') then raise exception 'Transicion aun no habilitada'; end if;
 if not exists(select 1 from public.categorias where id=new.categoria_id and activo) then
   raise exception 'Categoria no disponible';
 end if;
 if new.estado='ACTIVA' and not exists(
   select 1 from storage.objects where bucket_id='publicaciones'
   and name=new.autor_uid||'/'||new.id::text||'/foto.jpg'
 ) then raise exception 'Falta subir la fotografia'; end if;
 new.updated_at := now();
 return new;
end;
$$;
revoke all on function public.publicaciones_controlar_cambios() from public;
create trigger publicaciones_guardar before insert or update on public.publicaciones
 for each row execute function public.publicaciones_controlar_cambios();

alter table public.categorias enable row level security;
alter table public.estaciones enable row level security;
alter table public.publicaciones enable row level security;
revoke all on public.categorias,public.estaciones,public.publicaciones from public,anon,authenticated;
grant select on public.categorias,public.estaciones,public.publicaciones to authenticated;
grant insert(id,autor_uid,tipo,titulo,descripcion,categoria_id,estacion_id,fecha_suceso)
 on public.publicaciones to authenticated;
grant update(titulo,descripcion,categoria_id,estacion_id,fecha_suceso,estado)
 on public.publicaciones to authenticated;
grant all on public.categorias,public.estaciones,public.publicaciones to service_role;
create policy categorias_lectura on public.categorias for select to authenticated using(public.publicaciones_identidad_valida());
create policy estaciones_lectura on public.estaciones for select to authenticated using(public.publicaciones_identidad_valida());
create policy publicaciones_contexto on public.publicaciones as restrictive for all to authenticated
 using(public.publicaciones_identidad_valida()) with check(public.publicaciones_identidad_valida());
create policy publicaciones_lectura on public.publicaciones for select to authenticated
 using(estado in ('ACTIVA','RECUPERADA') or autor_uid=auth.jwt()->>'sub');
create policy publicaciones_crear on public.publicaciones for insert to authenticated
 with check(autor_uid=auth.jwt()->>'sub' and estado='BORRADOR');
create policy publicaciones_editar_borrador on public.publicaciones for update to authenticated
 using(autor_uid=auth.jwt()->>'sub' and estado='BORRADOR')
 with check(autor_uid=auth.jwt()->>'sub' and estado in ('BORRADOR','ACTIVA'));

insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
 values('publicaciones','publicaciones',false,5242880,array['image/jpeg']);
create policy publicaciones_foto_leer on storage.objects for select to authenticated using(
 bucket_id='publicaciones' and public.publicaciones_identidad_valida() and exists(
  select 1 from public.publicaciones p where p.foto_path=name
  and (p.estado in ('ACTIVA','RECUPERADA') or p.autor_uid=auth.jwt()->>'sub')
 ));
create policy publicaciones_foto_crear on storage.objects for insert to authenticated with check(
 bucket_id='publicaciones' and public.publicaciones_identidad_valida() and exists(
  select 1 from public.publicaciones p where p.foto_path=name and p.estado='BORRADOR' and p.autor_uid=auth.jwt()->>'sub'
 ));
create policy publicaciones_foto_reintentar on storage.objects for update to authenticated using(
 bucket_id='publicaciones' and public.publicaciones_identidad_valida() and exists(
  select 1 from public.publicaciones p where p.foto_path=name and p.estado='BORRADOR' and p.autor_uid=auth.jwt()->>'sub'
 )) with check(
 bucket_id='publicaciones' and public.publicaciones_identidad_valida() and exists(
  select 1 from public.publicaciones p where p.foto_path=name and p.estado='BORRADOR' and p.autor_uid=auth.jwt()->>'sub'
 ));
-- No anonymous access, no client DELETE. Account deletion cleans Storage on the server.
notify pgrst, 'reload schema';
commit;
