# Sprint 4 — Reportes y gestión

Cierre funcional aprobado por el usuario después de probar Reportes, edición, retirada, permisos entre cuentas y filtro Retirados. Versión 0.4.0, tags sprint-4-completo y v0.4.0. El agente no compiló, generó ni instaló el APK ni ejecutó pruebas funcionales o de seguridad.

## Reutilización y pantallas

- activity_reportes.xml adapta la cabecera y el estilo del original LineaUno/activity_reportes.xml. Añade secciones Todos, Perdidos, Encontrados, Mis publicaciones, Retirados y el aviso Recuperados. Usa las tarjetas del Sprint 3 para mantener consistencia y la navegación XML compartida.
- layout_detalle_reporte.xml adapta el archivo homónimo original (imagen, nombre, fecha y acciones), elimina ejemplos fijos y cambia Eliminar por Retirar. activity_reporte_detalle.xml es su pantalla contenedora común para Inicio, Buscar y Reportes.
- activity_editar_publicacion.xml y form_editar_publicacion.xml reutilizan los controles de creación: título, descripción, categoría, estación, fecha y vista de foto original. Los elementos están en XML; Kotlin enlaza datos, eventos, carga y visibilidad.
- Strings organizados bajo SPRINT 4; utilidades ReportPresentation para fecha/estado, ReportsRepository y ViewModels separados para lista/detalle/edición.

## Comportamiento

Todos, Perdidos y Encontrados muestran publicaciones activas de toda la línea. Mis publicaciones filtra por el UID autenticado en el servidor y muestra activas, retiradas y, cuando exista esa transición, recuperadas. Retirados es un filtro exclusivo de las publicaciones RETIRADA del UID autenticado, con un aviso explícito en pantalla. La migración 202610150008_filtro_retirados.sql actualiza la consulta sin ampliar los permisos. Los borradores técnicos incompletos de creación no se listan ni se convierten en publicaciones activas mediante este flujo.

Lista de 30 elementos por página, cursor created_at/id, contador total, Cargar más, Actualizar, estado vacío, error y reintento. Los totales no dependen del límite de Inicio.

El detalle consulta el registro actual en Supabase, no los datos antiguos de una tarjeta; muestra fotografía privada, descripción, categoría, estación, fecha, tipo y estado. Se incluye protocolo de recuperación presencial sin contactos personales ni entrega directa. Solo el autor ve Editar y Retirar en publicaciones ACTIVA.

La edición corrige título, descripción, categoría, estación y fecha. Tipo, autor, ID, fecha de creación y foto original se conservan. Reemplazar la fotografía de una publicación activa no se habilita en este incremento; Storage sigue impidiendo sobrescribirla. Al guardar se confirma el éxito antes de volver al detalle.

Retirar requiere confirmación y realiza una retirada lógica: ACTIVA → RETIRADA. Desaparece de Inicio, Buscar, mapa y listados públicos tras actualizar la consulta. Se conserva en Mis publicaciones y su detalle/foto solo quedan accesibles al propietario. No equivale a recuperar ni elimina el archivo de Storage. No hay restauración ni edición de retiradas. El borrado de cuenta mantiene su limpieza existente.

Al regresar de un detalle, Inicio, Buscar y Reportes refrescan resultados; Buscar conserva filtros aplicados y cambios aún no aplicados. La actualización de otras sesiones requiere refrescar o volver a consultar; no se añadió Realtime.

Recuperados muestra expresamente su disponibilidad en Sprint 6. No se habilitan la transición RECUPERADA, coincidencias, chat ni notificaciones en este sprint.

## Persistencia y permisos

Migración 202610150007_reportes_gestion.sql aplicada a Supabase. Mantiene RLS y validación de emisor/audiencia Firebase/cuenta activa existentes. Añade política de actualización de registros ACTIVA del propietario y modifica el trigger de transiciones: BORRADOR → BORRADOR/ACTIVA; ACTIVA → ACTIVA/RETIRADA. Identidad y tipo inmutables; retiradas y recuperadas no admiten modificaciones desde el cliente.

RPC SECURITY INVOKER (sin saltarse RLS): listar_reportes, editar_publicacion y retirar_publicacion. Ejecución solo para authenticated. Edición y retirada requieren id, autor autenticado, estado activo y revisión updated_at; si cambió la revisión se avisa de conflicto en lugar de sobrescribir. El reintento de retirada ya confirmada es idempotente para su propietario. No se otorga DELETE y no se exponen credenciales administrativas.

Referencias: [RLS](https://supabase.com/docs/guides/database/postgres/row-level-security), [funciones](https://supabase.com/docs/guides/database/functions).

## Recorrido manual de referencia

1. Entrar a Reportes desde Inicio y Buscar; probar categorías Todos/Perdidos/Encontrados/Mis publicaciones, regreso y Perfil. Recuperados debe mostrar el aviso del Sprint 6.
2. Abrir la misma publicación desde Inicio, Buscar y Reportes: mismo detalle, foto y protocolo.
3. Abrir una publicación propia activa, editar datos, guardar y verificar confirmación, detalle y listados actualizados. Cancelar edición no debe guardar.
4. Intentar título corto, descripción corta, categorías/estaciones sin seleccionar y comprobar fecha. Girar pantalla durante la edición para revisar conservación de datos.
5. Retirar una publicación de prueba: cancelar primero y luego confirmar. Debe desaparecer de resultados públicos y permanecer como Retirada en Mis publicaciones sin botones de edición/retirada.
6. Usar otra cuenta: no debe ver acciones sobre publicaciones ajenas ni ver la retirada de la primera cuenta. Verificar autorización también por API antes del cierre de seguridad; esconder botones no es prueba de RLS.
7. Probar paginación si hay más de 30 registros, sin conexión/reintento y datos modificados desde otra sesión. Un conflicto debe pedir volver al detalle y actualizar antes de editar otra vez.

El usuario confirmó las comprobaciones funcionales solicitadas para el cierre. Los casos adicionales de paginación, red, concurrencia y autorización por API siguen como recorrido de referencia; no se afirma que se hayan ejecutado pruebas automatizadas ni de seguridad por API.
