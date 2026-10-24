# Pruebas en dispositivo

Ubicar los casos Kotlin en java/com/example/aplicacionesmoviles/.

- Integración: componentes reales y servicios autorizados; sin simular la conexión evaluada.
- Sistema: Espresso sobre interfaces XML en teléfono físico conectado por USB.
- Seguridad: solicitudes autenticadas con cuentas de prueba y verificación de permisos remotos.

Este directorio todavía no contiene casos ejecutables. Su creación no acredita pruebas aprobadas.
No ejecutar casos remotos sin revisar entorno, cuentas y registros afectados.
No guardar tokens, contraseñas ni claves en los tests o reportes.

Preparar dependencias y ejecutar unitarias existentes:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebugAndroidTest
```

Cuando existan casos instrumentados y el teléfono esté autorizado:

```bash
./gradlew :app:connectedDebugAndroidTest
```

Los casos locales se mantienen en app/src/test. Las pruebas Deno existentes se conservan en supabase/functions.
