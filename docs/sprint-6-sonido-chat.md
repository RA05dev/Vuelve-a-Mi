# Sprint 6 — Sonido local del chat

Se conserva la consulta existente cada 8 segundos. No se agregan consultas, tablas, servicios, permisos, FCM ni notificaciones del sistema. El sonido usa el tono de notificación elegido en el teléfono y atributos de audio de notificación, sin modificar volumen ni modo del sistema. En silencio/vibración, volumen de notificaciones cero o tono desactivado no reproduce. Android aplica sus políticas de audio/No molestar.

ChatViewModel establece una línea base silenciosa en la primera carga exitosa al entrar o reanudar. Las consultas posteriores emiten un evento sin replay, una vez por lote con IDs nuevos de otro emisor, solo en conversación ACTIVA sin bloqueo. La carga de mensajes antiguos y los propios no emiten eventos. ChatInformativoActivity escucha únicamente en estado RESUMED; no reproduce eventos anteriores al recrearse o volver. El sonido se detiene al perder primer plano. Reanudar no alerta de mensajes acumulados mientras estuvo fuera.

El mensaje se conserva aunque falle el sonido. Latencia aproximada de la consulta: 8 segundos más la red; no promete avisos en segundo plano. No hay cambios de diseño; la ayuda explica el alcance.

## Prueba manual pendiente

El agente no compiló ni generó APK ni ejecutó pruebas.

- Con dos dispositivos/cuentas, abrir la conversación en el receptor, esperar su carga inicial y enviar desde la otra cuenta: un sonido por lote de mensajes nuevos.
- Abrir historial, cargar anteriores, girar, enviar mensajes propios y actualizar sin novedades: sin sonido.
- Salir del chat o poner la app en segundo plano: sin sonido; volver carga lo acumulado silenciosamente.
- Probar silencio, vibración, volumen cero, tono desactivado y No molestar. Revisar que el chat sigue funcionando aunque no haya audio.
- En un solo teléfono alternando cuentas no se valida recepción audible simultánea, porque el receptor deja de tener el chat visible.
