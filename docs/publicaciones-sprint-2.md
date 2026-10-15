# Sprint 2 — Publicaciones, permisos y configuración

Estado: migración aplicada en Supabase de desarrollo el 15/10/2026. Función de eliminación actualizada y desplegada. Android implementado sin compilar ni generar APK y sin ejecutar pruebas, siguiendo la preferencia del usuario. La aceptación funcional y de permisos queda pendiente de sus pruebas.

## Configuración ya realizada

- Se reutilizan Firebase Auth, el proveedor externo de Supabase y el claim authenticated del Sprint 1. No se crean cuentas en Supabase Auth.
- Migración: supabase/migrations/202610150004_publicaciones.sql. Se aplicó una vez mediante Management API; no repetirla en el SQL Editor ni ejecutar db push sin reconciliar el historial de migraciones previas.
- Tablas public.categorias (8 opciones iniciales), public.estaciones (26) y public.publicaciones. Categorías y estaciones se consultan desde el servidor en los formularios. Coordenadas quedan sin poblar para Sprint 3.
- Bucket publicaciones privado, máximo 5 MiB por archivo, MIME permitido image/jpeg. Una foto obligatoria por reporte en este MVP. La aplicación convierte, reduce y corrige orientación antes de subirla; una galería futura necesitará una tabla de imágenes.
- Ruta fija: FirebaseUID/UUID-publicacion/foto.jpg. La base calcula foto_path; el cliente no puede guardar una URL arbitraria ni modificar ese campo.
- delete-account limpia fotos de publicaciones, avatar, perfil y publicaciones por cascada antes de eliminar la identidad Firebase. También incluye borradores. Si la limpieza falla conserva el bloqueo y permite reintentar.
- No se requieren nuevas claves, SDK de Maps, secretos en Android ni activar facturación.

## Qué revisar en el panel

1. Database → Tables: categorias, estaciones, publicaciones. Ver sus columnas y comprobar RLS habilitado. No introducir un autor ficticio: autor_uid referencia el perfil Firebase real.
2. Storage → publicaciones: Private, límite 5 MiB y JPEG. Policies contiene publicaciones_foto_leer, publicaciones_foto_crear y publicaciones_foto_reintentar. Se usa el token Firebase; no convertir el bucket en público.
3. Edge Functions → delete-account: versión actualizada. Se reutiliza el secreto administrativo existente exclusivamente en el servidor.
4. Las primeras filas reales aparecerán al publicar desde el teléfono. No se insertaron reportes ni cuentas de demostración.

## Tabla publicaciones

| Campo | Tipo y regla |
|---|---|
| id | UUID generado en Android una vez por formulario para reintentos; la base también tiene valor por defecto. |
| autor_uid | text, FK perfiles.firebase_uid, borrado en cascada. No UUID de Supabase Auth. |
| tipo | PERDIDO o ENCONTRADO, inmutable. |
| titulo | Texto de 3 a 100 caracteres. |
| descripcion | Texto de 10 a 1500 caracteres. |
| categoria_id | FK al catálogo categorias. |
| estacion_id | FK al catálogo estaciones. |
| fecha_suceso | Fecha, no futura respecto a Lima. |
| estado | BORRADOR al crear; ACTIVA al completar la foto. RECUPERADA y RETIRADA reservados, transiciones todavía bloqueadas. |
| foto_path | Generado por la base: UID/id/foto.jpg. |
| created_at / updated_at | Fechas asignadas por servidor; creación conservada al reintentar. |

No se guarda teléfono, correo ni ubicación GPS del autor en el reporte. Los perfiles siguen siendo privados. El UID técnico del autor forma parte del registro compartido.

## Permisos

| Acción | Regla |
|---|---|
| Catálogos | Lectura para una identidad Firebase válida y cuenta activa; cambios solo administrativos. |
| Leer publicaciones | Usuarios autenticados ven activas/recuperadas y sus propios borradores. Anónimos no tienen acceso. |
| Crear | Solo con el UID propio, perfil existente y estado inicial BORRADOR. |
| Modificar | Solo el borrador propio; identidad, tipo y fecha de creación no cambian. |
| Activar | Solo el autor; un trigger exige que la foto exista en Storage. |
| Leer fotos | Identidad válida; fotos de publicaciones visibles o del borrador propio. |
| Subir/reemplazar foto | Solo en la ruta calculada de un borrador propio. No reemplazar fotos de publicaciones activas. |
| Borrar | No hay DELETE desde Android en esta entrega. Eliminación de cuenta mediante código de servidor. |

Todas las políticas de publicaciones y fotos verifican el proyecto Firebase correcto y el bloqueo de account_deletions. No se comparte service_role ni Firebase Admin con la app.

## Arquitectura y flujo

PublicarActivity → PublicationFormViewModel → PublicationRepository → SupabaseClient → PostgREST/Storage.

- activity_perdi.xml y activity_encontre.xml reutilizan form_publicacion.xml, adaptado del formulario original. Se retiran Maps y el contacto telefónico público y se añade descripción al flujo Encontré.
- La UI elige categoría, estación y fecha; adjunta foto; acepta el protocolo; envía el formulario.
- El repositorio crea el borrador, guarda metadatos, sube JPEG con ruta estable y activa. Solo muestra éxito tras consultar el estado confirmado. Una respuesta perdida se puede reintentar con el mismo UUID.
- Un fallo deja un borrador privado reintentable. No se promete guardado si falta la foto. Cancelar tras un fallo puede dejar ese borrador en servidor; su limpieza automática y una bandeja de borradores no están implementadas. La eliminación de cuenta sí los limpia.
- SavedStateHandle conserva UUID, fecha y selecciones al recrear el formulario. La foto se mantiene en memoria: tras terminar el proceso Android puede ser necesario elegirla de nuevo.
- Inicio usa PublicationsViewModel; carga las últimas 100 activas, filtra por texto y tipo en toda la línea; solo Cerca de mi estación limita a la referencia y sus vecinas, y muestra hasta 20 coincidencias. Buscar en todo el historial desde servidor y Reportes avanzados corresponden al Sprint 3.
- Las miniaturas se descargan autenticadas, con concurrencia limitada y caché en memoria. El diseño y estados de carga/reintento siguen en XML.
- Publicar y aceptar la confirmación vuelve a Inicio y actualiza la lista. También se actualiza al regresar a la app o pulsar Inicio en la barra inferior.

## Pruebas manuales pendientes

1. Crear un Perdí con título, descripción, categoría, estación, fecha, foto y protocolo. Confirmar mensaje y tarjeta/foto en Inicio.
2. Repetir Encontré y comprobar tipo, filtros, nombre de estación y búsqueda por texto.
3. Revisar en Supabase estado ACTIVA y foto en ruta propia. Sin seleccionar foto o protocolo no debe publicar.
4. Interrumpir conexión durante guardado; volver y reintentar desde el mismo formulario. Debe existir un solo UUID, nunca dos publicaciones por el reintento.
5. Con otra cuenta, leer publicaciones activas y fotos; los borradores ajenos no deben aparecer. La edición y subida a una ruta ajena deben ser rechazadas por RLS (la UI no ofrece esas acciones).
6. Probar fecha futura/requisitos de texto y una categoría/estación no válida: la base debe rechazarlos aunque se evite la UI.
7. Con una cuenta desechable que tenga publicaciones, eliminar cuenta y comprobar retirada de filas/fotos junto al perfil. La prueba no se ejecutó automáticamente.

## Referencias

- https://supabase.com/docs/guides/storage/security/access-control
- https://supabase.com/docs/guides/auth/third-party/firebase-auth
