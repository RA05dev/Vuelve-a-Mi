# Pruebas en dispositivo

## Integración real del Sprint 2

La clase `integration/Sprint2IntegrationTest.kt` contiene I01-I05: identidad/perfil,
publicación Perdí, publicación Encontré, lectura desde otra cuenta y reintento desde borrador.
Usa JUnit y los repositorios de producción, Firebase y Supabase reales, sin mocks.

Requiere teléfono Android autorizado por USB, Internet, servicios configurados y acceso
correo/contraseña habilitado en Firebase. No requiere iniciar sesión manualmente en la app.
Cada caso crea cuentas temporales con credenciales aleatorias en memoria y sesiones Firebase
con nombre propio. No utiliza la sesión predeterminada del usuario ni envía correos.

Los registros llevan prefijo `qa-s2-`. El cierre llama a la función de eliminación de cuenta
para limpiar únicamente las cuentas creadas por ese caso, sus publicaciones y fotografías.
El backend conserva sus marcadores internos de eliminación por diseño. Si la limpieza falla,
el caso falla y Logcat con etiqueta `QA-S2` indica el UID pendiente, sin claves ni tokens.
Los registros activos de prueba pueden verse brevemente en Inicio durante la ejecución.

La ejecución remota exige habilitación explícita. Sin el argumento, JUnit omite estos casos:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.aplicacionesmoviles.integration.Sprint2IntegrationTest \
  -Pandroid.testInstrumentationRunnerArguments.runRemoteIntegration=true
```

Para preparar el APK de pruebas sin operaciones remotas:

```bash
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
```

I05 prepara un borrador real sin fotografía como punto de interrupción controlado;
no simula físicamente una caída de red. S05 cubrirá esa situación desde la interfaz.
La limpieza de cuentas es infraestructura de esta suite, no un sexto caso de integración.
Los reportes aparecen en `app/build/reports/androidTests/connected/` y los resultados
estructurados en `app/build/outputs/androidTest-results/connected/`.

## CONFIGURACIONES ##
Si tienes este mensaje al ejecutar la  prueba de integracion `skipped`
Al ejecutar desde Android Studio faltó este argumento:
`runRemoteIntegration=true`

Para agregarlo realiza lo siguiente::
1. Abre Run → Edit Configurations.
2. Selecciona la configuración de Sprint2IntegrationTest.
3. Busca Instrumentation arguments y agrega el nombre runRemoteIntegration con valor true.
4. Ejecuta con el teléfono conectado y con Internet.
   Ese argumento habilita la creación y limpieza de datos temporales. Sin él, la suite se omite intencionalmente. BUILD SUCCESSFUL
## Otros tipos

- Unitarias: `app/src/test`, ejecutables sin teléfono con `:app:testDebugUnitTest`.
- Sistema: Espresso sobre interfaz XML; pendiente de implementar.
- Seguridad: solicitudes y permisos entre cuentas; pendiente de implementar.
- Aceptación: evaluación humana con fichas; no equivale a esta suite.

No guardar credenciales en código o reportes. No usar cuentas ajenas ni claves administrativas.
