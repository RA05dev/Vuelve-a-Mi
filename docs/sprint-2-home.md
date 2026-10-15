# Sprint 2 — Inicio y publicaciones (cerrado)

Cierre aprobado por el usuario el 15/10/2026 tras probar publicaciones Perdí/Encontré, persistencia y visualización en Inicio. Las comprobaciones de permisos entre cuentas y fallos de red siguen pendientes; no se presentan como aprobadas.

Inicio está conectado a publicaciones y fotografías privadas de Supabase mediante PublicationsViewModel. Los botones Perdí y Encontré abren formularios adaptados del original con una base XML compartida. El buscador y los filtros actúan sobre las publicaciones recientes cargadas.

La navegación entre Inicio y Perfil comparte AccountViewModel. Se conserva el diseño XML y los textos organizados en strings.xml. El menú lateral se eliminó; la información del tren se muestra desde linea1.xml en un flotante con Cerrar y Web oficial. La estación preferida se guarda por cuenta en el teléfono y el acceso Cerca incluye esa estación y sus vecinas inmediatas, sin GPS.

Contrato, migración aplicada, arquitectura, permisos y pruebas pendientes: [Publicaciones Sprint 2](publicaciones-sprint-2.md). La búsqueda avanzada y el mapa quedan en Sprint 3; Reportes, edición y retirada de publicaciones propias quedan en Sprint 4. No se compila ni se genera APK en esta entrega.

## Alcance de los filtros de Inicio

Todos, Perdidos y Encontrados abarcan todas las estaciones dentro de las publicaciones recientes cargadas. La estación de referencia solo afecta a Cerca de mi estación, que incluye la estación elegida y la anterior/siguiente según el catálogo; en los extremos usa solo la vecina existente. El texto de búsqueda se combina con el filtro rápido activo. Elegir o guardar una estación no filtra los otros accesos ni cambia el título a resultados por sí solo. Cada entrada nueva a Inicio selecciona Todos.

Guardar como mi estación conserva la selección por cuenta en este teléfono. Cambiar temporalmente la selección no sobrescribe la preferencia; marcar la casilla guarda la nueva estación y desmarcar la estación guardada la elimina. La preferencia se restaura al entrar a Inicio. Sin referencia válida, Cerca vuelve a Todos y solicita elegir una estación. Etiquetas y ayuda se mantienen en XML/strings. No se compila ni se genera APK en esta actualización.

## Limpieza de Inicio y formularios

Se retira el alias InicioActivity sin llamadas y su declaración del manifiesto. MainActivity continúa mostrando activity_inicio.xml bajo un único AccountViewModel; la navegación no cambia. HomeController toma las publicaciones directamente del estado del feed y calcula la carga sin duplicar esas variables. Se centralizan los indicadores de carga/reintento.

La ruta de foto es obligatoria, como exige el contrato de publicación activa; se retira la rama opcional que nunca se utilizaba. El método de publicación deja de devolver un UUID que ningún llamante consumía, conservando el UUID del formulario y los reintentos idempotentes. Se retiran textos y gráficos antiguos sin referencias y se ordenan los dos XML de entrada; los campos siguen compartidos en form_publicacion.xml.

No cambia el alcance de filtros: guardar estación no los activa; Cerca limita a la referencia y sus vecinas. El buscador compara nombre y descripción de las últimas 100 publicaciones cargadas y mantiene el filtro rápido activo. La búsqueda completa por otros campos sigue pendiente para la sección Buscar. No se compila ni se ejecutan pruebas.

## Hito de cierre

Commit de logro de publicaciones y tag sprint-2-completo en la rama sprint-2-home-publicaciones. Integración en main con commit de merge y tag v0.2.0. La rama sprint-3-busqueda-avanzada parte de main actualizado. Se conserva el historial de commits y no se modifica el tag del Sprint 1.

Alcance entregado: Inicio, crear Perdí/Encontré, una fotografía por reporte, persistencia Supabase, estados borrador/activa, publicaciones recientes, filtros rápidos y acceso mediante navegación inferior. Edición/retirada se planifican en Sprint 4 y Recuperado en Sprint 6. Google Login no se da por implementado. Véase planificacion-sprints.md.
