# Base visual — rama mejora-temas-accesibilidad

Rama creada desde caf90bc (Sprint 5, Ayuda). Incluye los commits 403ed9d de Mensajería y caf90bc de Ayuda. Ambos ya publicados en origin/sprint-5-comunicacion-experiencia; la rama derivada también está publicada en ese punto de partida. Base visual validada por el usuario al cambiar entre claro y oscuro desde su teléfono. Se cierra la rama con el tag base-visual-claro-oscuro y se integra en Sprint 5.

## Recursos compartidos

- values/colors.xml: colores semánticos del modo claro, con roles para fondo, superficie, campos, texto, acción principal, borde, aviso/error e información. Colores constantes para cabecera sobre verde, texto sobre fotografía y etiquetas Perdido/Encontrado.
- values-night/colors.xml: variantes oscuras de los mismos roles. Las fotos y logos conservan su imagen; el mapa conserva la cartografía de Google.
- values/styles.xml: botones primarios, de texto, contorno, destructivos y de publicación; campos y chips. Selectores en res/color distinguen seleccionado, deshabilitado y normal.
- values/dimens.xml: jerarquía de tipografía en sp, tamaño táctil mínimo y medidas comunes. No se impone un tamaño único a títulos y contenido ni se reemplaza la escala del usuario.
- values/themes.xml: MaterialComponents.DayNight. Barras de sistema y diálogos siguen la paleta; Force Dark desactivado para no aplicar una segunda recoloración automática. Hasta implementar preferencias propias, el modo sigue el ajuste del sistema.

Los layouts y drawables de interfaz referencian la paleta en lugar de colores literales. Se conservan la navegación, IDs de controles, textos y acciones de Firebase/Supabase. El único enlace visual Kotlin añadido resuelve el color de las acciones marcadas con annotation en strings de acceso, conservando negrita y subrayado definidos en XML.

## Adaptación de tamaño

Botones, entradas y selectores con altura fija pasan a medir contenido y mantener una altura mínima. Los contenedores de contraseña se adaptan a sus campos y mantienen espacio para el ojo. La barra inferior puede crecer y los pies de acceso se separan del formulario según su altura real. Campos de texto comparten tipografía, fondo y relleno. Los iconos interactivos pequeños pasan al mínimo de 48dp.

Esto prepara la base para letra grande; no certifica ausencia de recortes en todas las escalas, teclados u orientaciones. No se añadió todavía selector propio de letra, modo o contraste ni se afirma compatibilidad completa con TalkBack. Una preferencia global de accesibilidad sigue siendo el siguiente incremento del Sprint 5.

## Comprobación manual pendiente

1. Con el tema claro del teléfono, comprobar Inicio, Buscar/lista/mapa, Reportes/detalle/editar, Perfil/editar, formularios de publicación, Mensajes/chat y Ayuda.
2. Cambiar el teléfono a oscuro y repetir; revisar campos, desplegables, alertas y diálogos de contraseña/eliminación/reporte/bloqueo.
3. Abrir acceso/registro/recuperación sin sesión: tarjeta legible, enlace de acción resaltado y ojo visible en ambos modos.
4. Aumentar letra en Ajustes del teléfono y comprobar títulos, filtros, navegación, botones y campos; revisar especialmente chat con teclado, pantallas pequeñas y orientación horizontal. Comunicar recortes antes de cerrar la rama.
5. Cambiar de tema con una pantalla abierta y comprobar que la sesión se conserva. Android recrea pantallas al cambiar de modo; los campos de contraseña intencionadamente no se guardan.

No se compiló, generó ni instaló APK ni se ejecutaron pruebas de app. La inspección de XML no sustituye las comprobaciones del teléfono. La integración de esta base no cierra el Sprint 5; las preferencias de accesibilidad continúan en esa rama.

Referencia técnica: https://developer.android.com/develop/ui/views/theming/darktheme
