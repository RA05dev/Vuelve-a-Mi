# Modelo lógico de datos

Perfiles implementado y validado en Supabase el 15/10/2026; las demás entidades continúan como diseño propuesto. Se conserva el dominio de la matriz HU01–HU10 del informe y se adapta la persistencia a PostgreSQL.

| Entidad del informe | Diseño propuesto | Sprint |
|---|---|---|
| USUARIOS | perfiles: firebase_uid text PK, nombre, telefono, created_at, updated_at; avatar privado en avatars/<UID>/avatar.jpg. Identidad y contraseña en Firebase Auth. | 1 |
| PUBLICACIONES | publicaciones: UUID PK, autor_uid FK perfiles, tipo perdido/encontrado, descripción, categoria_id, estacion_id, fecha del suceso, estado, created_at. | 2 |
| CATEGORIAS | categorias: id PK, nombre único, activo. Catálogo común para ambos tipos. | 2 |
| ESTACIONES | estaciones: id PK, nombre único, latitud, longitud, orden. Validar catálogo completo antes del mapa. | 2–3 |
| Imágenes | imagenes_publicacion: UUID PK, publicacion_id FK, storage_path, orden. Archivos en Storage. | 2 |
| MENSAJES | conversaciones vinculadas a publicación; participantes vinculados a perfiles; mensajes con conversación, emisor, tipo informativo y fecha. | 4 |
| COINCIDENCIAS | coincidencias: par de publicaciones con unicidad, estado y fecha; cálculo desde servidor. | 5 |
| Notificaciones | dispositivos para tokens FCM y notificaciones/entregas para evitar duplicados. | 5 |

Relaciones: perfil 1:N publicaciones; categoría y estación 1:N publicaciones; publicación 1:N imágenes y conversaciones; conversación N:M perfiles mediante participantes; conversación 1:N mensajes. Coincidencias relaciona dos publicaciones.

En Sprint 1 cada usuario solo lee y modifica su propio perfil. Cualquier perfil público futuro será una proyección limitada, no una apertura de datos privados. Los permisos de mensajes se basarán en pertenencia a la conversación; Realtime deberá respetar esos mismos permisos. RLS y políticas Storage se versionarán junto con sus pruebas.

No duplicar contraseñas ni usar `auth.users` de Supabase como referencia de identidades Firebase. El correo autenticado procede de Firebase; cualquier copia futura será informativa y no determinará el acceso. Borrado de cuenta, conservación de reportes y estado recuperado requieren reglas explícitas antes de sus respectivas migraciones.
