# Cierre del Sprint 6 — versión 0.6.0

Cierre autorizado por el usuario, con alcance ajustado: recuperación declarada por autor, coincidencias bajo demanda y sonido local mientras se ve el chat. FCM y avisos fuera de la app se difieren explícitamente como mejoras futuras. Este cierre no declara completados los entregables diferidos ni todas las pruebas integrales.

## Entregables

- Solo el autor puede marcar su publicación activa como recuperada, con confirmación explícita, fecha del servidor y advertencia de que no es certificación del personal de Línea 1. No cambia publicaciones ajenas. Listado Recuperados y conversaciones cerradas de solo lectura.
- Mis publicaciones y detalle propio activo muestran posibles coincidencias con otras cuentas, tipo opuesto, misma categoría, toda la línea y tolerancia de ±5 días en las fechas del suceso. Primero resultados cronológicamente coherentes; hallazgos anteriores llevan advertencia. Texto y cercanía ordenan; no certifica propiedad. Máximo 20 sugerencias, con acceso a detalle/chat.
- Sonido local para nuevos mensajes ajenos en conversación visible, sin consultas adicionales. Historial, carga inicial, retorno y mensajes propios no alertan. Respeta configuración de sonido; sin servicio ni permisos de notificación.

El usuario confirmó coincidencias con dos cuentas. Para recuperación consta revisión estática y reglas descritas en sprint-6-recuperacion.md. El sonido fue implementado pero no hay una prueba funcional confirmada. El agente no compiló, generó/instaló APK ni ejecutó pruebas funcionales. El número 0.6.0 identifica este código; no acredita la generación de un APK.

## Pendientes posteriores

- FCM, tokens de dispositivo, eventos de servidor, notificaciones de mensajes/coincidencias y avisos fuera del chat.
- Prueba de sonido con dos dispositivos, silencio/vibración/No molestar, historial y ciclo de vida.
- Pruebas integrales de RLS entre cuentas, errores de red, concurrencia, eliminación/limpieza y accesibilidad/TalkBack.
- Google Login sigue pendiente. Validación por personal de estación y confirmación entre autores quedan fuera del MVP actual.

Tags de cierre: sprint-6-completo y v0.6.0. Se conserva historial de incrementos y se integra con merge explícito a main.
