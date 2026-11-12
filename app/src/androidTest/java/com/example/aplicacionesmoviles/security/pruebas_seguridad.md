# Guía de pruebas de seguridad

Estas pruebas verifican autenticación, autorización, RLS, privacidad e integridad mediante Firebase Auth y solicitudes reales a Supabase. No usan credenciales administrativas ni certifican por sí solas el cumplimiento completo de OWASP.

La carpeta hermana `qa` contiene únicamente soporte compartido para cuentas y solicitudes temporales; no es otra clase de prueba y no se ejecuta directamente.

## Archivos y alcance

| Archivo | Casos | Control principal |
|---|---|---|
| `Sprint2SecurityTest.kt` | SEG01-SEG05 | perfil privado, anónimo, autoría, borrador/foto y activación |
| `Sprint3SecurityTest.kt` | SEG31-SEG32 | acceso anónimo y aislamiento de borradores por RLS |
| `Sprint4SecurityTest.kt` | SEG41-SEG42 | edición/retiro por propietario y ocultamiento de retiradas |
| `Sprint5SecurityTest.kt` | SEG51-SEG52 | privacidad de conversaciones y bloqueo de envío |
| `Sprint6SecurityTest.kt` | SEG61-SEG62 | recuperación por propietario y minimización de datos |

La correspondencia es temática con OWASP MASVS-AUTH y OWASP API Security (autenticación y autorización de objetos/propiedades).

## Argumento obligatorio y casos `skipped`

| Clase | Argumento de instrumentación |
|---|---|
| `Sprint2SecurityTest` | `runRemoteSecurity=true` |
| `Sprint3SecurityTest` a `Sprint6SecurityTest` | `runRemoteQa=true` |

Si aparece `skipped`, el control **no fue comprobado**. En Android Studio:

1. Abrir **Run → Edit Configurations**.
2. Seleccionar la configuración de la clase.
3. Confirmar el tipo **Android Instrumented Tests**.
4. En **Instrumentation arguments**, agregar el argumento de la tabla.
5. Pulsar **Apply → OK** y ejecutar con teléfono e Internet.

## Ejecución de Sprint 3-6 desde terminal

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.runRemoteQa=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.aplicacionesmoviles.security.Sprint3SecurityTest
```

Cambiar la clase en cada ejecución. Cada clase nueva debe mostrar **2 pruebas, 0 fallidas y 0 omitidas**.

## Resultado y evidencia

- Capturar el resumen y los nombres de los casos; no se requieren capturas de pantallas de la app.
- No compartir tokens, contraseñas, claves, correos temporales ni cuerpos HTTP completos.
- Un `200 []`, 401, 403 o 404 puede ser el comportamiento seguro esperado según el caso; las aserciones deciden el resultado.
- Un error de red, cuota o configuración se registra como bloqueo, no como control aprobado.
- Si falla la limpieza, conservar el UID indicado en Logcat para revisar únicamente los datos temporales.

Reporte: `app/build/reports/androidTests/connected/debug/index.html`.

Resultados estructurados: `app/build/outputs/androidTest-results/connected/debug/`.
