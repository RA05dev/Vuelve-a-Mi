# Planificación acordada — seis sprints

Actualizada al cierre del Sprint 6 por acuerdo del usuario.

| Sprint | Entregable | Estado |
|---|---|---|
| 1. Usuarios y perfil | Acceso por correo, recuperación/cambio de contraseña, perfil/foto, verificación y eliminación de cuenta. | Cerrado; Google Login pendiente explícito. |
| 2. Inicio y publicación | Home, crear Perdí/Encontré, fotografías, Supabase, publicaciones recientes, filtros rápidos y navegación inferior. Estados borrador y activa. | Cierre funcional aprobado por el usuario. |
| 3. Búsqueda avanzada | Sección Buscar: texto, categoría, estación, tipo, fecha desde, limpiar filtros, resultados y lista/mapa. Estaciones con coordenadas. | Cierre funcional aprobado por el usuario; versión 0.3.0. |
| 4. Reportes y gestión | Todos, Perdidos, Encontrados, Mis publicaciones, detalle, editar y retirar publicaciones propias. | Cierre funcional aprobado por el usuario; versión 0.4.0. |
| 5. Comunicación y experiencia | Mensajería informativa, protocolo, Ayuda, accesibilidad y consistencia visual. Drawer ya eliminado. | Cierre funcional aprobado por el usuario; versión 0.5.0. Auditoría completa de TalkBack y pruebas integrales pendientes para Sprint 6. |
| 6. Recuperación e integración | Recuperación declarada por autor, listado Recuperados, coincidencias y sonido local del chat. | Cerrado por solicitud del usuario; versión 0.6.0. Coincidencias validadas con dos cuentas. FCM se difiere como mejora futura; sonido y validación integral pendientes de comprobaciones descritas en cierre-sprint-6.md. |

El mapa se desarrolla en Sprint 3 y se reutiliza; Reportes no vuelve a implementarlo. Ayuda y accesibilidad se desarrollan en Sprint 5 y se validan en Sprint 6. Las HU01–HU10 mantienen sus identificadores aunque una historia se complete mediante varios incrementos.

Criterios de Buscar: conservar la navegación Inicio/Perfil, construir su UI en XML y conectar filtros a consultas del servidor. La búsqueda avanzada debe consultar el conjunto completo con paginación; no reutilizar como única fuente las últimas 100 publicaciones del Home. Google Maps requiere configuración y restricción de clave que se resolverá durante ese sprint. No se activará facturación automáticamente.

Validación pendiente que se conserva en el backlog: aislamiento entre dos cuentas, reintentos con fallos de red y limpieza de publicaciones/fotos al eliminar una cuenta. El usuario puede usar dos cuentas sucesivamente desde un solo dispositivo; la revisión de RLS con operaciones ajenas sigue siendo una comprobación separada. El cierre funcional del Sprint 2 no afirma que esas pruebas se hayan ejecutado.

Base visual previa a accesibilidad en rama derivada mejora-temas-accesibilidad: paletas clara/oscura y estilos compartidos validados por el usuario e integrados al Sprint 5 con tag base-visual-claro-oscuro. Ver temas-base-visual.md.
