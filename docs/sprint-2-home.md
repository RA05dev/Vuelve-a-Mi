# Sprint 2 — Inicio y base de publicaciones

Se conserva activity_inicio.xml y la organización por secciones de strings.xml. Se reutiliza la tarjeta item_reporte_principal.xml de LineaUno como item_publicacion_inicio.xml, junto con su presentación de listas, búsqueda y filtros, adaptada a un modelo independiente de Room. No se copian contraseñas, MockAPI ni la base local anterior.

MainActivity mantiene un único AccountViewModel para autenticación, Inicio y Perfil. InicioActivity conserva una entrada compatible y delega en el mismo controlador. Se elimina el extra openProfile y los saltos entre Activities que perdían la navegación. Sesión válida → Inicio; Perfil → atrás → Inicio; editar → atrás → Perfil; salir de Inicio cierra la pantalla sin cerrar sesión. Cerrar sesión/eliminar cuenta devuelve a bienvenida.

Inicio: nombre y foto comparten el estado de perfil; icono de tren abre información y web oficial; notificaciones muestra estado vacío; búsqueda, selector de estaciones, accesos Todos/Perdidos/Encontrados/Cerca y preferencia local por UID preparados. Cerca significa la estación elegida, no proximidad GPS. Cambiar nombre/foto en Perfil se refleja al volver a Inicio.

Se copia la tarjeta y el modelo de presentación de reportes; HomeController.submitPublications es el punto de entrada pendiente para el repositorio remoto. No hay publicaciones de ejemplo ni consultas falsas a Supabase. Formularios Perdí/Encontré, carga real, pantalla Reportes y notificaciones FCM siguen pendientes. Sus controles informan de ese estado.

Catálogo de estaciones: https://www.lineauno.pe/estaciones/ y guía oficial https://www.lineauno.pe/wp-content/uploads/2024/08/guia_espanol.pdf . Se incluye San Juan, omitida en el catálogo antiguo.

A petición del usuario no se compila, no se crea ni instala APK y no se ejecuta la aplicación. Prueba manual: iniciar sesión → Inicio; Perfil → atrás → Inicio; modificar nombre/foto y volver; cerrar/reabrir con sesión; elegir/guardar estación y filtrar; abrir información y notificaciones. No se creó commit ni se publicó esta entrega.

## Información del tren y navegación sin menú lateral

El contenido de activity_servicio.xml del prototipo se adapta a res/layout/linea1.xml y se muestra en el flotante del icono del tren, conservando Cerrar y Web oficial. El icono lleva la etiqueta Información del tren. Se retiran el botón de menú, el panel lateral, su fondo oscuro y sus manejadores; el acceso principal queda en la barra inferior. Cerrar sesión sigue disponible en Perfil.

Se corrige el horario dominical antiguo de 6:00 a 5:30 según la guía oficial y se remiten los intervalos variables a la programación del operador. Fuentes: https://www.lineauno.pe/wp-content/uploads/2024/08/guia_espanol.pdf y https://www.lineauno.pe/horarios/ . No se ejecutan pruebas ni se genera APK en esta entrega.

## Orden y limpieza de Inicio

Cabecera → Perdí/Encontré → Buscar objeto → Estación → Filtros rápidos → Publicaciones. El título cambia a Resultados de búsqueda con texto, estación específica o tipo activo, y vuelve a Publicaciones recientes sin esos filtros. El estado vacío también distingue búsqueda sin coincidencias de una lista vacía. Se elimina el contenedor exterior sobrante, el icono/fondo del antiguo menú y los textos sin referencias asociados a él. El XML queda organizado por secciones. Se conserva submitPublications como punto de conexión del repositorio remoto pendiente. No se genera APK ni se ejecutan pruebas.
