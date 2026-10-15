# Registro → autorización → perfil

## Implementado el 15 de octubre de 2026

- UI basada en los campos etNombre, etCorreo y etPassword de LoginActivity/RegistroActivity de LineaUno; logo.png copiado del prototipo. Formulario adaptado a ScrollView, tema con contraste y botones accesibles. El controlador antiguo se reemplazó porque descargaba/comparaba contraseñas y dependía de Room.
- Firebase Android Auth con BoM 33.7.0, compatible con la base Kotlin 1.9.24/SDK 34. Google Services procesa el JSON local ignorado.
- AccountViewModel conserva el estado durante recreación y coordina acciones sin consultas en la Activity. AccountRepository encapsula Firebase y HTTP a Supabase. No se guardan contraseñas ni tokens manualmente.
- La identidad Firebase persiste por el SDK; al abrir se autoriza y se consulta el perfil remoto. No se crea otra cuenta si falla después del alta; la pantalla Completar perfil permite reintentar.
- Alta, acceso, cierre de sesión, recuperación por email, lectura y edición del nombre. El saludo y el formulario observan el nombre persistido. Avatar privado implementado; ver cierre-sprint-1.md.
- La autorización llama a firebase-access, renueva el ID token y consulta PostgREST con clave publicable. La clave administrativa solo está en Secrets de Supabase.

## Base de datos

La inspección previa no encontró tablas public. Se ejecutó `supabase/migrations/202610140001_perfiles.sql` mediante `supabase db query --linked --project-ref obqvmdvrxhgdijktvfqz --file ...` el 15/10/2026. Se verificaron las cuatro políticas: proyecto Firebase, leer propio, crear propio y editar propio. No ejecutar otra vez esta migración sobre la misma tabla. Se aplicó por Management API, no mediante db push; antes de adoptar db push debe reconciliarse el historial de migraciones.

Perfiles contiene UID Firebase textual, nombre y fechas. Firebase mantiene la identidad y la contraseña. El propietario solo puede introducir UID/nombre; fecha de creación se conserva y updated_at se actualiza en servidor. No se concede borrado al cliente.

## Evidencia

- `assembleDebug testDebugUnitTest lintDebug`: BUILD SUCCESSFUL (4 min 23 s). Dos pruebas de validación de entradas aprobadas; Lint 0 errores y 21 advertencias de versiones, ubicación del logo y catálogo de dependencias.
- `scripts/probar-recorrido-remoto.py`: dos cuentas temporales reales, autorización en Edge Function, renovación de tokens, creación de perfiles, consulta aislada por propietario, rechazo de creación/edición ajena, edición propia, login independiente, nombre persistente, rechazo anónimo, nombre vacío rechazado y conflicto sin duplicado al reintentar.
- Se eliminaron las dos filas y cuentas de prueba al terminar.
- La firma inicial generada en el entorno temporal no coincidía con la instalada. Se recompiló con la clave de depuración estándar existente, que coincide con la del prototipo; compilación adicional exitosa en 28 s. No se desinstaló ni borró la app anterior.
- Prueba visual en dispositivo pendiente de reconexión USB. No se acredita aún el recorrido completo desde Android.
- Recuperación por email implementada; no se envió correo de prueba a terceros ni se comprobó su recepción.

## Repetir pruebas remotas

Con la CLI autenticada y configuración local: `python3 scripts/probar-recorrido-remoto.py --cli /ruta/al/supabase`. Crea cuentas temporales example.com sin enviar correo y elimina únicamente sus datos. Requiere proveedor email/contraseña habilitado, función desplegada y migración aplicada.

## Prueba manual en Android

1. Crear cuenta con correo propio, nombre y contraseña. Esperar perfil confirmado.
2. Cambiar nombre y comprobar saludo. Cerrar sesión y volver a entrar.
3. Cerrar la app completamente y abrir: debe recuperar sesión y perfil.
4. Probar credenciales incorrectas y errores de conexión sin mensajes de éxito falso.
5. Solicitar recuperación a correo propio y comprobar el enlace recibido.
6. Acceder desde otra instalación y verificar el mismo nombre.

Actualización de cierre: el usuario confirmó el recorrido y aprobó finalizar el Sprint 1. Ver cierre-sprint-1.md para las funciones finales y su validación.
