# Sprint 1 — Autenticación y perfil

Estado: iniciado con diseño y migración local propuesta. Integraciones remotas y pantallas pendientes.

## Historias y aceptación

- HU01: registro con Firebase; perfil en Supabase. Si falla el perfil, reintento idempotente sin crear otra cuenta ni anunciar éxito completo.
- HU02: acceso desde otra instalación, sesión persistente, cierre y recuperación por correo. Nunca comparar contraseñas con filas locales.
- HU08: lectura/edición de nombre y avatar; Inicio y Perfil deben observar la misma fuente de datos. Contraseña/correo se gestionan mediante Firebase y su reautenticación cuando corresponda.
- Un usuario no puede leer ni modificar el perfil privado de otro. Probar acceso anónimo, identidad ajena y token de otro proyecto.

## Orden de trabajo

1. Revisar/aplicar migración de perfiles en entorno de desarrollo y validar RLS con dos identidades.
2. Configurar Firebase como proveedor externo de Supabase para proyecto `vuelve-a-mi` y emisión confiable del claim `role: authenticated`. Renovar token con reintento limitado tras alta; el trigger puede ser asíncrono.
3. Integrar SDK Firebase Android, repositorio de identidad y estados de UI; configurar acceso a Supabase con token Firebase.
4. Registro, acceso, recuperación, cierre y recuperación de registro parcial.
5. Perfil y Storage privado para avatar con políticas por propietario.
6. Pruebas de errores/red/permisos, dos instalaciones y compilación. Integrar rama en main solo al cerrar criterios.

## Configuración conocida

- applicationId: `com.example.aplicacionesmoviles`.
- Firebase: `vuelve-a-mi`; JSON local presente. Proveedor email/contraseña habilitado según usuario, aún no probado por esta base.
- Supabase: `https://obqvmdvrxhgdijktvfqz.supabase.co`; clave publicable ya recibida. No hacen falta nuevas claves de cliente.
- Las credenciales de servidor no se guardan en Android ni en el repositorio. Si se requiere activar facturación para desplegar funciones, revisar costo y solicitar decisión antes de hacerlo.

## Validación pendiente de la migración

Aplicar en base de desarrollo vacía. Con dos tokens Firebase del proyecto correcto y el claim de rol:
- A crea/lee/actualiza su perfil; updated_at cambia y created_at permanece.
- A no puede insertar con UID B ni cambiar su UID a B.
- A no ve ni actualiza el perfil B.
- Anónimo y emisor/audiencia ajenos no obtienen datos.
- Nombre vacío o mayor de 100 caracteres se rechaza.
- Reintentar alta mediante upsert conserva una sola fila.

El SQL está versionado para revisión, no se ha ejecutado en Supabase. El avatar se añade junto con sus políticas Storage, no mediante una URL arbitraria.
