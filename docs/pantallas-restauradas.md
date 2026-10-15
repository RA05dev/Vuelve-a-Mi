# Pantallas originales restauradas — 15/10/2026

Se copiaron y adaptaron los seis layouts originales: bienvenida, ingreso, registro, recuperación, perfil y edición de perfil; junto con fondo, logo, foto de referencia, tarjeta, gradiente y fondo de campos. Se mantiene la distribución y el verde claro del prototipo. Los formularios tienen desplazamiento para el teclado y los mensajes.

Flujo: Bienvenida → Ingresar o Regístrate; dentro de Ingresar está Recuperar contraseña. Una sesión persistente abre Perfil. Volver y cerrar sesión tienen acciones separadas.

El perfil vuelve a tener cabecera, imagen, nombre, correo, teléfono, edición y ajustes. Nombre y teléfono se guardan en Supabase. El correo se muestra sin edición porque cambiarlo exige un flujo Firebase de verificación/reautenticación. Foto personal todavía pendiente; la imagen recuperada es la referencia del prototipo. Los antiguos contadores fijos 12/5 se sustituyen por — y las alertas se muestran desactivadas hasta su sprint. La etiqueta de correo verificado usa el estado de Firebase, no una afirmación fija.

Se aplicó la migración 202610150002_telefono_perfiles.sql: teléfono privado opcional, límite 25 caracteres, formato telefónico, permisos del propietario heredados de RLS. Las cuentas existentes conservan nombre y UID, con teléfono vacío inicialmente.

## Acceso y recuperación

El error de acceso sigue siendo genérico e invita a registrarse si no se tiene cuenta. La protección contra enumeración impide distinguir de forma segura una cuenta inexistente de una contraseña errónea. No se añadió una consulta pública de existencia de correos.

Recuperación usa sendPasswordResetEmail de Firebase, ahora con idioma español y pantalla dedicada. La contraseña nueva se establece mediante el enlace del email, no directamente en la app. Se aclara que la respuesta de aceptación no acredita entrega y se muestra un error específico si se limita la frecuencia de intentos. No se ha diagnosticado ni confirmado resuelta la falta de entrega observada por el usuario.

## Comprobaciones a cargo del usuario

1. Cerrar sesión para ver Bienvenida. Probar Ingresar → Recuperar y el enlace Regístrate.
2. Registrar cuenta propia con teléfono; consultar Firebase Auth y la fila perfiles. Editar nombre/teléfono y comprobar que persisten tras volver a entrar.
3. Solicitar recuperación una vez con el correo exacto visible en Firebase Auth. Revisar bandeja y Spam.
4. Si no llega, probar la opción de restablecer contraseña desde Firebase Console → Authentication → Users para esa misma cuenta. Informar si llega desde la consola pero no desde la app, o si no llega desde ninguna. No compartir el enlace de recuperación.
5. Revisar que el teclado no tape campos y botones.

No se han enviado correos ni manejado el teléfono en esta revisión; la prueba visual y la entrega del email quedan para el usuario, según su solicitud.

Fuente: https://docs.cloud.google.com/identity-platform/docs/admin/email-enumeration-protection
