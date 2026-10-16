# Sprint 5 — Primer incremento: mensajería informativa

Rama sprint-5-comunicacion-experiencia creada desde main después del merge 448871a de las mejoras. Commit de mejoras 7134f78 publicado, incluidos los commits previos del usuario. Avance de mensajería validado funcionalmente por el usuario y guardado en un commit propio del Sprint 5. Respuestas rápidas retiradas por preferencia del usuario. El agente no compiló, generó APK ni ejecutó pruebas. El Sprint 5 sigue abierto para Ayuda y accesibilidad.

## Accesos y pantallas

Inicio mantiene sus cuatro pestañas inferiores y añade icono Mensajes junto a Notificaciones. Mensajes abre la bandeja con publicación, interlocutor por rol, último mensaje y fecha. No se muestran teléfonos, correos ni nombres de perfil ajenos.

El detalle compartido ofrece Consultar sobre este objeto para publicaciones activas ajenas; el autor puede abrir Ver mensajes y responder desde la bandeja. No puedes iniciar una conversación contigo mismo. Una consulta existente se reutiliza por publicación y persona consultante. Abrir la consulta crea su conversación, inicialmente vacía; enviar siempre requiere elegir un mensaje y pulsar Enviar.

activity_mensajes.xml, activity_chat_informativo.xml, item_conversacion.xml e item_mensaje_propio/recibido.xml definen la UI. Texto del protocolo y controles están en XML/strings; el envío utiliza exclusivamente el texto escrito por el usuario. MensajesActivity/InboxViewModel y ChatInformativoActivity/ChatViewModel usan MessagingRepository y la identidad Firebase existente.

## Protocolo y texto libre

Por decisión del usuario, el chat permite texto libre de 1 a 500 caracteres, con contador en XML y validación adicional en PostgreSQL. Se retiraron el selector de respuestas rápidas y su lógica de Android para simplificar la pantalla. Las plantillas de la migración inicial se conservan como historial y compatibilidad del servidor; no se consultan desde esta app. El borrador se conserva durante recreación de la pantalla y se borra solo tras confirmar el envío. UUID por texto pendiente para reintentos inciertos.

El aviso permanente resalta la entrega al personal de la estación, recuperación presencial y prohibición de coordinar entregas directas. No hay adjuntos ni campos de contacto, ni se exponen perfiles ajenos. El texto libre sí puede contener datos escritos por las personas: el aviso y los controles no garantizan que nadie proponga una entrega directa o comparta datos. No se implementa filtrado automático ni se promete moderación inmediata.

### Bloqueo y reporte

Bloquear detiene los envíos de ambos participantes dentro de esa conversación, conserva el historial y permite quitar únicamente el bloqueo propio. Si ambos bloquearon, ambos deben quitar su bloqueo; la publicación también debe seguir ACTIVA para enviar. El bloqueo es por conversación, no una prohibición global entre cuentas. Rige en el servidor, incluido el RPC anterior de mensajes predefinidos.

Reportar abre un diálogo XML con motivos: entrega directa fuera de estación, datos personales, acoso/spam u otro. Se guarda un reporte por participante/conversación; reintentar devuelve el mismo registro. Reportar no bloquea automáticamente. La confirmación informa que no garantiza atención inmediata.

Revisión administrativa del MVP: el propietario del proyecto debe entrar en Supabase Table Editor, consultar reportes_conversacion con estado PENDIENTE, revisar los mensajes del conversacion_id y cambiar el estado a REVISADO cuando los haya atendido. No se añadió panel de moderación, alerta a administradores, sanción automática ni equipo de atención. La otra persona no puede leer el reporte; el denunciante solo puede consultar su propio registro. No se entregan credenciales administrativas al APK.

## Datos, permisos y actualización

Migraciones 202610150009_mensajeria_informativa.sql , 202610150010_chat_libre_bloqueo_reporte.sql y 202610150011_chat_texto_no_vacio.sql aplicadas a Supabase. Crea plantillas_mensaje, conversaciones y mensajes; la segunda migración preserva el historial, añade texto a mensajes y crea bloqueos_conversacion y reportes_conversacion, con claves foráneas ON DELETE CASCADE hacia publicación y perfiles. La limpieza de cuenta ya existente elimina en cascada estas conversaciones/mensajes al eliminar el perfil; no crea archivos nuevos en Storage.

RLS permite leer conversaciones y mensajes solo a sus participantes y exige identidad Firebase del proyecto y cuenta activa. El cliente no tiene INSERT/UPDATE/DELETE directos. Las RPC abrir_conversacion y enviar_texto son SECURITY DEFINER con search_path vacío y verifican identidad, pertenencia, estado de publicación y bloqueos explícitamente. Emisor, autor y fechas se determinan en servidor. Los UUID de mensaje permiten reintentar envíos inciertos sin duplicarlos; el servidor serializa por publicación antes de comprobar el identificador y enviar.

listar_conversaciones y consultar_conversacion también son SECURITY DEFINER y filtran explícitamente por participante e identidad. Solo exponen metadatos limitados; esto permite seguir viendo el historial cuando la publicación se retira sin abrir el reporte retirado a otros usuarios. Todos los RPC revocan ejecución a PUBLIC/anon y la conceden a authenticated.

Mientras una publicación esté ACTIVA y no haya bloqueos se permite enviar; al retirarse o recuperarse la conversación queda de solo lectura. El servidor vuelve a comprobar el estado bajo bloqueo al enviar. Tras eliminar cuenta o publicación, sus conversaciones y mensajes se eliminan en cascada.

La bandeja pagina de 30 en 30 con Actualizar y Cargar más. El chat carga los últimos 50, permite mensajes anteriores y consulta incrementos de hasta 50 cada ocho segundos mientras su Activity está visible. La actualización posterior al envío consulta servidor, sin fingir mensajes entregados. Los fallos muestran estado de error/reintento. No se implementó Realtime WebSocket, estado leído/no leído, push ni FCM; la actualización periódica es la estrategia de este primer incremento. FCM pertenece al Sprint 6. No se requieren nuevas cuentas ni claves administrativas en Android.

## Pruebas del usuario pendientes

1. Cuenta A: crear o usar una publicación activa. Cerrar sesión.
2. Cuenta B: abrir su detalle, pulsar Consultar sobre este objeto, escribir una consulta y enviar. Comprobar confirmación y mensaje.
3. Cuenta A: entrar a Inicio → Mensajes, abrir conversación y responder escribiendo texto.
4. Cuenta B: volver a Mensajes y comprobar respuesta; con dos dispositivos, comprobar actualización automática con la conversación visible.
5. Volver al mismo reporte: debe reabrir la conversación existente. La propia publicación no debe permitir consultarte a ti mismo.
6. Retirar la publicación con A. A y B deben conservar historial sin envío; una tercera cuenta C no debe poder leerlo. La comprobación por API de aislamiento sigue pendiente antes de afirmar seguridad validada.
7. Comprobar error de red/reintento, salida y regreso, giro de pantalla y paginación cuando exista suficiente volumen. El UUID se conserva para reintentos de un envío incierto; verificar que no se duplique.
8. Revisar limpieza de conversaciones al eliminar una cuenta de prueba, dentro de la validación integral.

## Comprobaciones adicionales del chat libre

- Escribir mensajes propios; comprobar contador y límite 500, rechazo de texto vacío, conservación al girar y limpieza después de enviar.
- Comprobar que los mensajes anteriores siguen visibles y el último texto aparece en la bandeja.
- Bloquear con A: A y B no deben poder enviar. Quitar solo el bloqueo propio; si B bloqueó también, el chat permanece bloqueado.
- Registrar un reporte desde A y comprobar el registro PENDIENTE en reportes_conversacion desde la cuenta administradora de Supabase. B no debe leer el reporte. Verificar también aislamiento por API como parte de las pruebas de seguridad pendientes.
- Reintentar envío/bloqueo/reporte con fallos de red y comprobar confirmaciones sin duplicados. No se afirma que estas pruebas se hayan ejecutado.

## Resto del Sprint 5

Ayuda adaptada del proyecto anterior, pendiente de validación (ver sprint-5-ayuda.md); accesibilidad desde Perfil y revisión de contraste/consistencia pendientes. No se cierra el Sprint 5 con este incremento. Quedan fuera coincidencias, recuperación confirmada y notificaciones del Sprint 6.

Referencias: https://supabase.com/docs/guides/database/postgres/row-level-security y https://supabase.com/docs/guides/database/functions.
