# Sprint 1 — cierre aprobado

Fecha: 15/10/2026. Cierre aprobado por el usuario tras validar los recorridos del Sprint 1. Se incluyen sus diseños y los controles de visibilidad de contraseña.

## Implementado

- Registro, ingreso, cierre de sesión y perfil remoto existentes conservados.
- Foto: tocar la imagen en Editar perfil abre el selector del sistema. Guardado inmediato, JPEG de
  hasta 1024 píxeles, orientación EXIF, sin permisos generales de galería. Se carga al iniciar
  sesión. El bucket avatars es privado y limita a 1 MiB; no se comparte una URL pública.
- Cambio de contraseña con los dos campos existentes: actual y nueva. Firebase reautentica al
  usuario. Si falla, el aviso distingue nombre/teléfono guardados de contraseña sin cambiar.
  Contraseñas ocultas y excluidas del estado guardado de vistas.
- Eliminar cuenta: botón existente, confirmación y contraseña actual. Edge Function verifica token
  Firebase, revocación y autenticación de menos de cinco minutos; toma el UID exclusivamente del
  token.
- Antes de borrar se bloquean escrituras con account_deletions. Se eliminan avatar y perfil y luego la identidad Firebase. Si falla la limpieza, se puede reintentar desde el perfil incluso al reabrir la app. Se conserva únicamente el UID técnico y la fecha de solicitud en esa tabla privada para impedir recreación con tokens aún vigentes; no guarda nombre, teléfono, correo ni foto. No se afirma borrado de copias de seguridad del proveedor.
- El correo permanece de solo lectura. Cambiarlo requeriría un flujo propio de verificación y no se
  implementó.

## Infraestructura

Migración 202610150003_avatar_delete.sql aplicada una vez mediante Management API. Función
delete-account desplegada con comprobación Firebase interna (verify_jwt=false en gateway). Secretos
administrativos solo en servidor. No se cambió el plan ni se activó facturación.

Antes de usar db push debe reconciliarse el historial, porque estas migraciones se aplicaron
manualmente mediante Management API. No repetirlas sobre las tablas existentes.

## Evidencia

- Compilación Android y pruebas unitarias aprobadas.
- Seis pruebas de la función: sin token, token revocado, autenticación antigua, UID del cuerpo
  ignorado, fallo de limpieza recuperable y consulta de eliminación pendiente.
- scripts/probar-avatar-eliminacion.py: dos cuentas temporales reales; subir/reemplazar/leer imagen
  propia, impedir lectura/escritura ajena y pública, eliminar solo al llamante, rechazo de login
  posterior, rechazo de recreación mediante token antiguo y otra cuenta intacta. Ambas cuentas de
  prueba eliminadas.
- Se preservó el diseño de las pantallas y se añadieron los ojos de contraseña solicitados en los XML.

## Recorridos de aceptación

1. Instalar el APK como actualización. Registrar una cuenta de prueba con un correo propio.
2. Editar nombre y teléfono; guardar, cerrar sesión y entrar de nuevo. Confirmar persistencia.
3. En Editar perfil tocar la foto; elegir una imagen vertical y otra horizontal. Confirmar
   orientación y persistencia al reabrir la aplicación.
4. Probar contraseña actual incorrecta: no debe cambiarla. Después cambiarla correctamente; salir y
   entrar con la nueva. La anterior debe fallar.
5. Solicitar recuperación desde Login, comprobar bandeja y Spam, abrir enlace y entrar con la
   contraseña restablecida. El usuario confirmó el recorrido de recuperación.
6. Con una cuenta desechable: cancelar eliminación y probar contraseña incorrecta (cuenta
   conservada); luego eliminar correctamente. Comprobar que desaparecen usuario Firebase, fila
   perfiles y archivo en avatars. El marcador técnico privado de eliminación permanece
   deliberadamente.
7. Repetir acceso tras cerrar completamente la app y, si es posible, en otra instalación; comprobar
   errores sin conexión.

El usuario confirmó el cierre del Sprint 1. Ayuda, accesibilidad, alertas, reportes, búsqueda y nueva navegación quedan para los siguientes sprints. El texto «Cambiar foto» no tiene ID: el control interactivo es la imagen existente.

El cierre se guarda en la rama sprint-1-autenticacion-perfil con el tag sprint-1-finalizado. Se integra en main con un commit de merge y el tag v0.1.0. La rama sprint-2-home-publicaciones parte de ese main actualizado. La publicación en GitHub es un paso posterior.

## Actualización: verificación y confirmaciones

El usuario confirmó que registro, login, recuperación, cierre de sesión, edición, foto, teléfono, contraseña y eliminación funcionan, y después confirmó los ojos de contraseña.

Se añadió solicitud de email de verificación al registrar la cuenta. Si falla ese envío, la cuenta sigue creada y se muestra cómo reintentar. El estado del correo en Perfil abre las acciones Actualizar estado y Reenviar enlace. Al volver a la app se consulta Firebase de nuevo y se renueva el token. Un envío aceptado no marca por sí solo el correo como verificado; se refleja el valor de Firebase después de abrir el enlace.

Los resultados de las operaciones se muestran también mediante un aviso con botón Entendido, además del texto de estado existente. Tras esta entrega el usuario aprobó cerrar el sprint. El APK final compiló correctamente; no se ejecutaron pruebas automáticas de estos últimos cambios, a petición del usuario.
