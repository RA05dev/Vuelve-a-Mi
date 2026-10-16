# Sprint 5 — Preferencias de accesibilidad

Base visual integrada: commit ae2d33d, tag base-visual-claro-oscuro y merge 9d2971c hacia sprint-5-comunicacion-experiencia, publicados en GitHub. Preferencias validadas funcionalmente por el usuario. Se guarda el cierre del Sprint 5 como versión 0.5.0, con tags sprint-5-completo y v0.5.0.

## Pantalla y persistencia

Perfil → Accesibilidad abre activity_accesibilidad.xml: tema Según el sistema/Claro/Oscuro; tamaño del teléfono/Grande (+15 %)/Muy grande (+30 %); muestra del tamaño actualmente aplicado; Guardar, Restablecer y acceso a los ajustes de accesibilidad de Android. Textos en strings_accesibilidad.xml. No se añadió idioma, simulación de daltonismo ni interruptor de contraste sin implementación.

Los cambios se aplican al guardar, con confirmación visible después de recrear la pantalla. Elegir opciones y volver sin guardar no modifica preferencias. Restablecer pide confirmación y vuelve al tema/tamaño del sistema. SharedPreferences visual_preferences conserva los valores por dispositivo, incluso tras cerrar sesión; no cambia datos de cuenta ni requiere Supabase.

VuelveAMiApplication aplica el modo guardado al iniciar; AppCompatDelegate gestiona cambios de tema. BaseActivity, usada por todas las pantallas, crea recursos con fontScale igual al tamaño del sistema multiplicado por el aumento elegido. Se mantienen las dimensiones sp de cada título/cuerpo; no se recorren controles para imponerles un mismo tamaño ni se calculan píxeles con scaledDensity. No se reduce ni limita el tamaño previamente elegido por el usuario en Android.

Las pantallas debajo de preferencias detectan cambios de tamaño al volver y se recrean para cargar sus recursos actualizados. También se comprueba el tamaño del sistema al regresar desde Ajustes de Android para no conservar una escala anterior. Las preferencias no controlan el zoom de Google Maps ni recolorean fotografías. Las contraseñas no se guardan para recreación, conforme al comportamiento previo.

## Lectura de pantalla

Abrir accesibilidad de Android solo abre Settings.ACTION_ACCESSIBILITY_SETTINGS; no activa TalkBack ni pide permiso para controlar el teléfono. No se crea un servicio de accesibilidad ni un motor de voz propio. Se añaden encabezados y controles nativos en esta pantalla. No se afirma compatibilidad completa con TalkBack sin pruebas de los recorridos principales.

## Comprobaciones del usuario

1. Desde Perfil, elegir Claro y guardar; comprobar Perfil, Inicio, Buscar, Reportes, formularios, Mensajes y Ayuda. Repetir con Oscuro.
2. Elegir Según el sistema y comprobar que sigue el teléfono. Con Claro/Oscuro explícito, debe mantenerse la selección de la app aunque cambie el teléfono.
3. Guardar Grande y Muy grande; comprobar ejemplo, botones, navegación, campos y chat con teclado. Confirmar que al volver a otras pantallas también se actualiza la letra.
4. Cambiar opciones y volver sin guardar: no deben aplicarse. Guardar debe mostrar confirmación. Revisar que girar la pantalla conserva las opciones pendientes.
5. Cerrar y reabrir la app: preferencias conservadas. Restablecer: volver al sistema y conservar cuenta/sesión.
6. Abrir ajustes de Android, cambiar el tamaño del teléfono y regresar; revisar que se respeta también cuando la app tiene un aumento seleccionado.
7. Si el usuario desea, activar TalkBack manualmente en Android y recorrer acceso, publicación, búsqueda/lista, reporte/detalle, chat y Perfil; identificar etiquetas/foco que necesiten ajuste. No reemplaza una auditoría de accesibilidad.

No se compiló, generó ni instaló APK ni se ejecutaron pruebas por el agente. Escalas grandes combinadas con pantallas pequeñas/teclado requieren validación del usuario; se corregirán los recortes que aparezcan antes de cerrar Sprint 5.

Referencias técnicas: https://developer.android.com/develop/ui/views/theming/darktheme y https://developer.android.com/about/versions/14/features#non-linear-font-scaling.
