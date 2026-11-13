# Guía de pruebas de sistema

Estas pruebas usan Espresso para recorrer la interfaz real de la aplicación. Requieren teléfono autorizado por USB, desbloqueado, con Internet y sin interacción manual mientras se ejecutan.

La carpeta hermana `qa` contiene únicamente soporte compartido de sesiones, limpieza y capturas; no es otra clase de prueba y no se ejecuta directamente.

## Archivos y alcance

| Archivo | Casos | Recorrido principal |
|---|---|---|
| `Sprint2SystemTest.kt` | S01-S05 | ingreso, publicación, filtros y recuperación ante pérdida de Internet |
| `Sprint3SystemTest.kt` | S31-S32 | búsqueda con filtros, detalle, lista y mapa |
| `Sprint4SystemTest.kt` | S41-S42 | edición y retirada desde la interfaz |
| `Sprint5SystemTest.kt` | S51-S52 | envío de mensaje y accesibilidad |
| `Sprint6SystemTest.kt` | S61-S62 | recuperación y recorrido coincidencia-detalle-chat |

## Argumento obligatorio y casos `skipped`

| Clase | Argumento de instrumentación |
|---|---|
| `Sprint2SystemTest` | `runRemoteSystem=true` |
| `Sprint3SystemTest` a `Sprint6SystemTest` | `runRemoteQa=true` |

Si aparece `skipped`, el caso **no se ejecutó ni aprobó**. En Android Studio:

1. Abrir **Run → Edit Configurations**.
2. Seleccionar la configuración de la clase.
3. Confirmar el tipo **Android Instrumented Tests**.
4. En **Instrumentation arguments**, agregar el argumento de la tabla.
5. Pulsar **Apply → OK**, mantener el celular desbloqueado y ejecutar otra vez.

## Ejecución de Sprint 3-6 desde terminal

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.runRemoteQa=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.aplicacionesmoviles.system.Sprint3SystemTest \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

Cambiar `Sprint3SystemTest` por la clase correspondiente. Cada clase nueva debe terminar con **2 pruebas, 0 fallidas y 0 omitidas**.

## Evidencias

- Capturar el resumen de cada clase.
- Sprint 3-6 genera capturas en la carpeta `evidencias-qa-sprints-3-6` del resultado adicional de Android Test.
- Sprint 2 conserva sus capturas en `evidencias-sistema`.
- Registrar dispositivo, versión Android, rama, commit y resultado.

Reporte: `app/build/reports/androidTests/connected/debug/index.html`.

Capturas extraídas por Gradle: `app/build/outputs/connected_android_test_additional_output/debugAndroidTest/connected/`.

La ficha de aceptación es una evidencia humana diferente; no reemplaza el resultado técnico de Espresso.
