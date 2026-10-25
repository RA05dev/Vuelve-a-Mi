# Pruebas de sistema — Sprint 2

Los casos utilizan Espresso sobre la aplicación Android y los servicios reales de Firebase y Supabase. Se generan cuentas y publicaciones temporales, que se eliminan al terminar cada caso. La sesión previamente abierta se intenta restaurar al finalizar.

| Caso | Recorrido | Comprobación |
|---|---|---|
| S01 (Sprint 1) | Bienvenida → Ingresar → Inicio | Inicio muestra el nombre de la cuenta autenticada. |
| S02 | Perdí → completar formulario y foto → publicar → Inicio | Confirmación visible y tarjeta del reporte creado. |
| S03 | Encontré → completar formulario y foto → publicar → Inicio | Confirmación visible y tarjeta del reporte creado. |
| S04 | Todos, Perdidos, Encontrados y Cerca de mi estación | Inclusión y exclusión de reportes conocidos. Cerca incluye la estación elegida y sus vecinas. |
| S05 | Formulario completo → corte de Internet → error → reconexión → reintento | Mensaje de conexión, conservación del título y protocolo, confirmación posterior y un solo registro activo. |

## Configuraciones ##
Si tienes este mensaje al ejecutar la  prueba de sistema `skipped`
desde Android Studio faltó este argumento:
`runRemoteSystem=true`

En Android Studio:
1. Ve a Run → Edit Configurations…
2. Selecciona Sprint2SystemTest.
3. Busca Instrumentation arguments (puede aparecer dentro de Modify options).
4. Añade este argumento:

| Nombre         | Valor  |
|----------------|--------|
|runRemoteSystem | true   |

5. Pulsa Apply → OK y ejecuta esa configuración con el celular conectado y desbloqueado.
   Si la configuración es de tipo Gradle y no muestra ese campo, añade lo siguiente al campo de argumentos:
   -Pandroid.testInstrumentationRunnerArguments.runRemoteSystem=true
   -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
   El segundo parámetro evita que Gradle desinstale la aplicación al terminar.
## Ejecución

Conectar y autorizar el celular por USB, mantenerlo desbloqueado y no interactuar mientras corre la suite. Debe tener conexión inicial. S05 desactiva brevemente Wi-Fi y datos móviles y restaura sus valores al terminar. Si se interrumpe por la fuerza la instrumentación, comprobar manualmente la conectividad.

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.aplicacionesmoviles.system.Sprint2SystemTest \
  -Pandroid.testInstrumentationRunnerArguments.runRemoteSystem=true \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

En Android Studio seleccionar la clase y añadir `runRemoteSystem=true` a los argumentos del ejecutor de instrumentación de su configuración. Sin ese argumento los casos se omiten: «skipped» no equivale a aprobado.

## Alcance y evidencia

Espresso Intents entrega un JPEG de prueba al formulario en lugar de abrir la galería externa. La decodificación, vista previa y subida usan el código real. Esta suite no comprueba la interfaz ni los permisos de la galería del fabricante; esa selección puede verificarse manualmente como complemento.

Los datos del filtro se preparan mediante el repositorio real antes de interactuar con Inicio. Las comprobaciones de los filtros se hacen en la interfaz. Las capturas documentan pasos; el resultado de las aserciones se acredita con el reporte de pruebas.

Guardar para el informe:

1. Reporte HTML de la ejecución con los cinco casos y sus resultados; conservar la carpeta completa, no solo `index.html`.
2. Capturas S01 de Inicio autenticado; S02/S03 de confirmación y tarjeta publicada; S04 de filtros; S05 del error sin Internet y del reintento satisfactorio.
3. Fecha, modelo/versión Android, rama y commit de la versión probada. Si hay cambios sin commit, indicarlo.
4. Por caso: precondición, pasos, resultado esperado, resultado obtenido y nombre de evidencia. Registrar cualquier fallo sin cambiarlo a aprobado.

Gradle extrae las capturas a `app/build/outputs/connected_android_test_additional_output/debugAndroidTest/connected/<dispositivo>/evidencias-sistema/`. En ejecuciones directas sin `additionalTestOutputDir`, se guardan en `Android/data/com.example.aplicacionesmoviles/files/evidencias-sistema/` del celular. El parámetro `leaveApksInstalledAfterRun=true` conserva la app; sin él Gradle puede desinstalarla y borrar la sesión local. El reporte generado está en `app/build/reports/androidTests/connected/debug/`.

La aceptación se documenta por separado: un usuario o evaluador valida el criterio de negocio en su ficha. Estas pruebas de sistema verifican técnicamente los recorridos completos.
