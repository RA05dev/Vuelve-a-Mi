# Guía de pruebas de integración

Estas pruebas conectan los repositorios de la aplicación con Firebase y Supabase reales. Requieren un teléfono autorizado por USB, Internet y la configuración local del proyecto. No requieren iniciar sesión manualmente.

La carpeta hermana `qa` contiene únicamente soporte compartido para crear y limpiar datos temporales; no es otra clase de prueba y no se ejecuta directamente.

## Archivos y alcance

| Archivo | Casos | Alcance |
|---|---|---|
| `Sprint2IntegrationTest.kt` | I01-I05 | identidad, perfil, publicaciones con fotografía, lectura entre cuentas y reintento |
| `Sprint3IntegrationTest.kt` | I31-I32 | paginación sin duplicados y agrupación del mapa |
| `Sprint4IntegrationTest.kt` | I41-I42 | edición persistente y retirada lógica |
| `Sprint5IntegrationTest.kt` | I51-I52 | conversación, mensajes, historial y bloqueo |
| `Sprint6IntegrationTest.kt` | I61-I62 | recuperación y coincidencias |

## Argumento obligatorio y casos `skipped`

| Clase | Argumento de instrumentación |
|---|---|
| `Sprint2IntegrationTest` | `runRemoteIntegration=true` |
| `Sprint3IntegrationTest` a `Sprint6IntegrationTest` | `runRemoteQa=true` |

Si aparece `skipped`, el caso **no se ejecutó ni aprobó**. En Android Studio:

1. Abrir **Run → Edit Configurations**.
2. Seleccionar la configuración de la clase que se va a ejecutar.
3. Confirmar que sea **Android Instrumented Tests**.
4. En **Instrumentation arguments**, agregar el nombre y valor de la tabla.
5. Pulsar **Apply → OK** y volver a ejecutar con el teléfono conectado.

No ejecutar el paquete completo con un único argumento: Sprint 2 y Sprint 3-6 usan habilitaciones distintas. Ejecutar una clase por vez facilita las evidencias.

## Ejecución de Sprint 3-6 desde terminal

Sustituir el nombre de la clase en cada ejecución:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.runRemoteQa=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.aplicacionesmoviles.integration.Sprint3IntegrationTest
```

Cada clase de Sprint 3-6 debe terminar con **2 pruebas, 0 fallidas y 0 omitidas**. Las cuentas y datos temporales se eliminan al finalizar; una falla de limpieza también hace fallar el caso.

Reporte: `app/build/reports/androidTests/connected/debug/index.html`.

Resultados estructurados: `app/build/outputs/androidTest-results/connected/debug/`.
