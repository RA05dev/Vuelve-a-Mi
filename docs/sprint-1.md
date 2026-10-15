# Sprint 1 — Autenticación y perfil

Estado: cerrado por aprobación del usuario el 15/10/2026. Registro, sesión, recuperación, perfil, foto, teléfono, contraseña, eliminación, visibilidad de contraseña, verificación y avisos entregados. Ver cierre-sprint-1.md.

## Historias y aceptación

- HU01: registro con Firebase; perfil en Supabase. Si falla el perfil, reintento idempotente sin crear otra cuenta ni anunciar éxito completo.
- HU02: acceso desde otra instalación, sesión persistente, cierre y recuperación por correo. Nunca comparar contraseñas con filas locales.
- HU08: lectura/edición de nombre y avatar; Inicio y Perfil deben observar la misma fuente de datos. Contraseña/correo se gestionan mediante Firebase y su reautenticación cuando corresponda.
- Un usuario no puede leer ni modificar el perfil privado de otro. Probar acceso anónimo, identidad ajena y token de otro proyecto.

## Orden de trabajo

1. Revisar/aplicar migración de perfiles en entorno de desarrollo y validar RLS con dos identidades.
2. Configurar Firebase como proveedor externo de Supabase para proyecto `vuelve-a-mi` y emisión confiable del claim `role: authenticated`. Usar la Edge Function firebase-access y renovar token tras respuesta satisfactoria; ver autorizacion-firebase-supabase.md.
3. Integrar SDK Firebase Android, repositorio de identidad y estados de UI; configurar acceso a Supabase con token Firebase.
4. Registro, acceso, recuperación, cierre y recuperación de registro parcial.
5. Perfil y Storage privado para avatar con políticas por propietario.
6. Pruebas de errores/red/permisos, dos instalaciones y compilación. Integrar rama en main solo al cerrar criterios.

## Configuración conocida

- applicationId: `com.example.aplicacionesmoviles`.
- Firebase: `vuelve-a-mi`; JSON local presente. Proveedor email/contraseña habilitado según usuario, validado mediante cuentas temporales.
- Supabase: `https://obqvmdvrxhgdijktvfqz.supabase.co`; clave publicable ya recibida. No hacen falta nuevas claves de cliente.
- Las credenciales de servidor no se guardan en Android ni en el repositorio. Se mantiene Firebase Spark y se usan Edge Functions de Supabase dentro del plan gratuito. No activar facturación.

## Validación pendiente de la migración

Aplicar en base de desarrollo vacía. Con dos tokens Firebase del proyecto correcto y el claim de rol:
- A crea/lee/actualiza su perfil; updated_at cambia y created_at permanece.
- A no puede insertar con UID B ni cambiar su UID a B.
- A no ve ni actualiza el perfil B.
- Anónimo y emisor/audiencia ajenos no obtienen datos.
- Nombre vacío o mayor de 100 caracteres se rechaza.
- Reintentar alta mediante inserción y lectura tras conflicto conserva una sola fila.

El SQL se ejecutó en Supabase el 15/10/2026 y se probaron los permisos con dos cuentas reales temporales. El avatar se añade junto con sus políticas Storage, no mediante una URL arbitraria.

Actualización de UI: ver pantallas-restauradas.md. Diseños originales recuperados, teléfono añadido y pruebas manuales delegadas al usuario.
