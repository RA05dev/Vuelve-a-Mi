# Planificación acordada — seis sprints

Actualizada al cierre del Sprint 4 por acuerdo del usuario.

| Sprint | Entregable | Estado |
|---|---|---|
| 1. Usuarios y perfil | Acceso por correo, recuperación/cambio de contraseña, perfil/foto, verificación y eliminación de cuenta. | Cerrado; Google Login pendiente explícito. |
| 2. Inicio y publicación | Home, crear Perdí/Encontré, fotografías, Supabase, publicaciones recientes, filtros rápidos y navegación inferior. Estados borrador y activa. | Cierre funcional aprobado por el usuario. |
| 3. Búsqueda avanzada | Sección Buscar: texto, categoría, estación, tipo, fecha desde, limpiar filtros, resultados y lista/mapa. Estaciones con coordenadas. | Cierre funcional aprobado por el usuario; versión 0.3.0. |
| 4. Reportes y gestión | Todos, Perdidos, Encontrados, Mis publicaciones, detalle, editar y retirar publicaciones propias. | Cierre funcional aprobado por el usuario; versión 0.4.0. |
| 5. Comunicación y experiencia | Mensajería informativa, protocolo, Ayuda, accesibilidad y consistencia visual. Drawer ya eliminado. | En desarrollo: mensajería con texto libre, bloqueo y reporte validada funcionalmente por el usuario; Ayuda adaptada del proyecto anterior, pendiente de validación; accesibilidad pendiente. |
| 6. Recuperación e integración | Marcar Recuperado y listado Recuperados, coincidencias, FCM y pruebas integrales. | Planificado. |

El mapa se desarrolla en Sprint 3 y se reutiliza; Reportes no vuelve a implementarlo. Ayuda y accesibilidad se desarrollan en Sprint 5 y se validan en Sprint 6. Las HU01–HU10 mantienen sus identificadores aunque una historia se complete mediante varios incrementos.

Criterios de Buscar: conservar la navegación Inicio/Perfil, construir su UI en XML y conectar filtros a consultas del servidor. La búsqueda avanzada debe consultar el conjunto completo con paginación; no reutilizar como única fuente las últimas 100 publicaciones del Home. Google Maps requiere configuración y restricción de clave que se resolverá durante ese sprint. No se activará facturación automáticamente.

Validación pendiente que se conserva en el backlog: aislamiento entre dos cuentas, reintentos con fallos de red y limpieza de publicaciones/fotos al eliminar una cuenta. El usuario puede usar dos cuentas sucesivamente desde un solo dispositivo; la revisión de RLS con operaciones ajenas sigue siendo una comprobación separada. El cierre funcional del Sprint 2 no afirma que esas pruebas se hayan ejecutado.

Base visual previa a accesibilidad en rama derivada mejora-temas-accesibilidad: paletas clara/oscura y estilos compartidos, pendiente de validación manual. Ver temas-base-visual.md.
