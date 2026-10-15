# Sprint 3 — Buscar avanzado

Cierre funcional aprobado por el usuario tras probar la búsqueda y el mapa en su celular, incluidos los ajustes visuales de filtros y leyenda. Versión 0.3.0. El agente no compiló, generó ni instaló APK ni ejecutó pruebas automatizadas.

## Pantalla y navegación

activity_busqueda_avanzada.xml adapta el diseño original: texto, panel de filtros desplegable, categoría, estación, Todos/Perdido/Encontrado, fecha desde inclusiva, Buscar, Limpiar filtros, contador, resultados y Lista/Mapa. Incluye estados de carga, error, reintento y sin resultados. Los controles y tarjetas están definidos en XML, con textos search_* en strings.xml. view_bottom_navigation.xml se comparte con Inicio.

Buscar en la barra inferior abre BusquedaAvanzadaActivity; Inicio y Atrás regresan al Home. Perfil regresa al controlador de cuenta y abre Perfil. Reportes conserva su aviso del Sprint 4.

La entrada inicial muestra publicaciones activas de toda la línea. Los filtros se combinan con AND; el texto busca una subcadena literal sin distinguir mayúsculas en título y descripción (no corrige acentos ni errores ortográficos). Fecha desde se refiere a fecha_suceso, no a fecha de publicación. Cambiar filtros muestra un aviso; Buscar o la tecla de búsqueda del teclado aplica los cambios. La X del texto vuelve a consultar conservando los otros filtros; Limpiar filtros restablece todos y consulta. Los filtros rápidos y estación de referencia del Home son independientes.

## Datos y permisos

SearchViewModel conserva filtros y vista ante recreación, cancela consultas anteriores y evita aplicar respuestas de otra sesión. SearchRepository consulta Supabase usando el JWT Firebase existente. PublicationThumbnails reutiliza la lógica de miniaturas de Inicio, con caché en memoria por cuenta y descargas limitadas.

Migraciones 202610150005_busqueda.sql y 202610150006_coordenadas_estaciones.sql aplicadas al proyecto Supabase configurado. La primera crea filtrar_publicaciones, buscar_publicaciones y buscar_publicaciones_mapa, con SECURITY INVOKER y ejecución para authenticated; mantienen las políticas RLS existentes. Solo devuelven publicaciones ACTIVA. Lista: 30 por página, cursor created_at/id, orden reciente y Cargar más. El mapa agrupa todos los resultados por estación independientemente de las páginas cargadas. La búsqueda no se limita a las últimas 100 publicaciones del Home.

El catálogo tiene las 26 estaciones con latitud, longitud y enlace fuente_coordenadas. Fuente: nodos ferroviarios de OpenStreetMap recuperados el 15/10/2026 mediante Overpass. © OpenStreetMap contributors, licencia ODbL: https://www.openstreetmap.org/copyright. Son puntos de referencia de estaciones; no indican la ubicación exacta del objeto. El catálogo se puede corregir conservando su fuente.

## Google Maps

Se agregó Maps SDK for Android 19.0.0, misma versión que el proyecto original y compatible con la base SDK 34. La clave autorizada del proyecto original está en MAPS_API_KEY de local.properties (ignorado por Git); manifest usa un placeholder. local.properties.example deja el campo vacío. La clave de una app Android se incorpora al APK: su protección depende de restricciones en Google Cloud.

El propietario debe comprobar que la clave permite Maps SDK for Android y la aplicación com.example.aplicacionesmoviles con la huella SHA-1 del certificado con el que se instala. Si cambias de equipo o firma, deberá autorizar esa huella. No se modificó Google Cloud ni se activó facturación; disponer de una clave local no confirma que esté autorizada para este APK. Si el mapa aparece gris, revisar esos permisos y el estado del proyecto Maps.

El MapView se inicializa al seleccionar Mapa y recibe su ciclo de vida. No se pide GPS ni se usan Places, Geocoding o Routes: las coordenadas se leen del catálogo. Marcadores: rojo perdido, verde encontrado y azul ambos. Pulsar el marcador y su ventana permite ver el resumen y abrir la lista filtrada por esa estación. Si no hay resultados se encuadra la estación seleccionada o la línea completa. La lista sigue disponible si Maps no carga.

## Recorrido de comprobación manual

1. Sin texto y con Todos: comparar resultados de varias estaciones con las publicaciones activas.
2. Buscar por título y descripción; combinar categoría, estación, tipo y fecha; comprobar sin resultados, X y Limpiar filtros.
3. Alternar Lista/Mapa y abrir las publicaciones de un marcador. Los totales por estación deben corresponder al filtro aplicado.
4. Con más de 30 coincidencias, Cargar más sin duplicados; el mapa debe incluir todas las estaciones con coincidencias desde la primera página.
5. Girar pantalla, regresar al Inicio y entrar a Perfil; comprobar sesión y navegación.
6. Probar sin conexión y Reintentar; comprobar fotos y autorización de Maps en el teléfono.

El usuario confirmó el funcionamiento del incremento. Este recorrido documenta las comprobaciones disponibles; no implica que cada caso específico (por ejemplo, más de 30 resultados o fallos de red) se haya ejecutado. Se cierra con los tags sprint-3-completo y v0.3.0.
