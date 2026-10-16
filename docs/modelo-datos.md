# Modelo lógico de datos

Perfiles del Sprint 1 y publicaciones/catálogos del Sprint 2 creados en Supabase el 15/10/2026; las demás entidades continúan como diseño propuesto. Publicaciones pendiente de validación manual. Se conserva el dominio de la matriz HU01–HU10 del informe y se adapta la persistencia a PostgreSQL.

| Entidad del informe | Diseño propuesto | Sprint |
|---|---|---|
| USUARIOS | perfiles: firebase_uid text PK, nombre, telefono, created_at, updated_at; avatar privado en avatars/<UID>/avatar.jpg. Identidad y contraseña en Firebase Auth. | 1 |
| PUBLICACIONES | publicaciones: UUID PK, autor_uid FK perfiles ON DELETE CASCADE, tipo, titulo, descripcion, categoria_id, estacion_id, fecha_suceso, estado, foto_path generado, created_at, updated_at. | 2 |
| CATEGORIAS | categorias: id PK, nombre único, activo. Catálogo común para ambos tipos. | 2 |
| ESTACIONES | estaciones: id PK, nombre único, latitud, longitud, orden. 26 estaciones con coordenadas y fuente_coordenadas (OpenStreetMap); cargadas en Sprint 3. | 2–3 |
| Imágenes | MVP: una foto por publicación, foto_path generado en publicaciones y bucket privado publicaciones. Tabla imagenes_publicacion reservada para una galería futura. | 2 |
| MENSAJES | conversaciones: publicación, autor_uid y consultor_uid, únicas por publicación/consultante; mensajes: UUID, conversación, emisor, texto (1–500), plantilla opcional histórica y fecha; bloqueos por participante/conversación y reportes privados con motivo/estado; plantillas_mensaje: código/texto/rol/orden. Primer incremento implementado, pendiente de validación. | 5 |
| COINCIDENCIAS | coincidencias: par de publicaciones con unicidad, estado y fecha; cálculo desde servidor. | 6 |
| Notificaciones | dispositivos para tokens FCM y notificaciones/entregas para evitar duplicados. | 6 |

Relaciones: perfil 1:N publicaciones; categoría y estación 1:N publicaciones; publicación 1:N imágenes y conversaciones; conversación vinculada a dos perfiles mediante autor_uid/consultor_uid; conversación 1:N mensajes. Coincidencias relaciona dos publicaciones.

En Sprint 1 cada usuario solo lee y modifica su propio perfil. Cualquier perfil público futuro será una proyección limitada, no una apertura de datos privados. Los permisos de mensajes se basarán en pertenencia a la conversación; Realtime deberá respetar esos mismos permisos. RLS y políticas Storage se versionarán junto con sus pruebas.

No duplicar contraseñas ni usar `auth.users` de Supabase como referencia de identidades Firebase. El correo autenticado procede de Firebase; cualquier copia futura será informativa y no determinará el acceso. Borrado de cuenta, conservación de reportes y estado recuperado requieren reglas explícitas antes de sus respectivas migraciones.

Ver publicaciones-sprint-2.md para campos, permisos y límites implementados. Sprint 4 habilita edición de datos de publicaciones ACTIVA y retirada lógica ACTIVA → RETIRADA por el autor. La foto original se conserva; su reemplazo no se habilita en este incremento. Sprint 6 habilita ACTIVA → RECUPERADA como declaración del autor, con recuperada_at y recuperada_por definidos por servidor, y el listado Recuperados. No es certificación del operador ni cierre de publicaciones ajenas. Pendiente de validación del usuario. Ver reportes-sprint-4.md.
