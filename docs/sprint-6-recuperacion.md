# Sprint 6 — Primer incremento: Recuperados

Rama sprint-6-recuperacion-integracion creada y publicada desde main aff0cf4 (Sprint 5 cerrado). Main permanece sin cambios. Incremento Recuperados revisado estáticamente y preparado para commit por solicitud del usuario. La revisión confirma la restricción por autor en interfaz, ViewModel, RPC, política RLS y trigger; no implementa doble confirmación ni modifica publicaciones ajenas. Las comprobaciones funcionales del usuario siguen pendientes; el agente no ejecutó compilación, APK ni pruebas. Este commit no cierra el Sprint 6.

## Regla del MVP

Solo el autor de una publicación ACTIVA puede marcar esa publicación como RECUPERADA. La confirmación requiere aceptar que la recuperación presencial ya se completó, siguiendo las indicaciones de la estación. Entregar un objeto encontrado al personal todavía no significa que su dueño lo recuperó.

La aplicación registra una declaración del autor, no una validación del personal de Línea 1. El procedimiento presencial puede existir fuera de la app, pero esta versión no tiene rol de operador ni registra su certificación. Se muestra explícitamente en confirmación, listado, estados y detalle. Ninguna publicación ajena cambia automáticamente; si existen dos reportes relacionados, cada autor gestiona el suyo. No hay doble confirmación ni vinculación de recuperación entre cuentas en este incremento.

Esta regla se aplica a Perdí y Encontré. En Encontré, la confirmación se refiere a que el dueño ya recuperó el objeto, no únicamente a su entrega al personal. El estado no puede revertirse desde la app. RETIRADA conserva su significado de ocultar un reporte sin declarar recuperación.

## Datos y pantallas

Migración 202610150012_recuperacion_autor.sql aplicada en Supabase. Agrega recuperada_at y recuperada_por, estampados por trigger con hora del servidor y UID del autor autenticado. El cliente no recibe permiso para editar esos campos; una restricción vincula metadatos al estado/autor. La política de gestión propia admite ACTIVA → RECUPERADA; trigger mantiene identidad/contenido y rechaza modificar publicaciones ya cerradas.

RPC recuperar_publicacion SECURITY INVOKER, ejecución solo authenticated y RLS existente. Requiere autor, estado activo y revisión updated_at; si la respuesta se pierde, el reintento devuelve su registro ya recuperado. Un conflicto solicita actualizar el detalle. Los permisos de lectura existentes permiten consultar publicaciones/fotos RECUPERADA a usuarios autenticados, igual que el diseño anterior.

Detalle compartido: botón dentro de acciones propias, dialog_confirmar_recuperacion.xml con casilla obligatoria, mensaje de éxito, fecha de declaración y explicación. Controles/textos en XML con estilos y colores ya compartidos. Recuperados deja de mostrar el aviso pendiente y consulta todas las publicaciones recuperadas de la línea, con paginación/actualización. Mis publicaciones también las conserva. Inicio/Buscar/mapa/listados activos ya filtran ACTIVA, de modo que dejan de incluirlas al actualizar. Los chats existentes pasan a solo lectura mediante sus comprobaciones de estado en cliente y servidor, sin cambiar su historial.

## Pruebas manuales pendientes

1. Cuenta A: abrir un reporte propio ACTIVA desde Mis publicaciones. Marcar como recuperado; Confirmar debe permanecer deshabilitado hasta marcar la casilla. Cancelar no guarda nada.
2. Confirmar: comprobar éxito, etiqueta de declaración del autor y fecha. No debe ofrecer editar, retirar ni volver a recuperar.
3. Regresar a Inicio/Buscar y actualizar: ya no debe aparecer entre activos. En Reportes → Recuperados y Mis publicaciones sí debe aparecer, con su foto y detalle.
4. Cuenta B: puede consultar el resultado en Recuperados, pero no marcar ni modificar el reporte de A. La conversación previa conserva historial y no permite enviar. La comprobación directa de RLS por API sigue pendiente dentro de la validación de seguridad.
5. Confirmar que otros reportes no cambian. Repetir con una publicación Encontré únicamente si el propietario realmente ya la recuperó; no usar esta acción por una mera entrega al personal.
6. Probar sin conexión/reintento y cambio simultáneo de revisión cuando sea posible. Comprobar ambos temas y letra grande en diálogo/listado/detalle.

Coincidencias y notificaciones se desarrollarán después de validar este incremento. Un sonido al detectar mensajes en primer plano es posible sin FCM; este cambio no añade sonidos ni push. El chat actual consulta periódicamente mientras está abierto. Para avisos con la app en segundo plano se evaluará FCM, sin introducir una ejecución continua en segundo plano como sustituto.
