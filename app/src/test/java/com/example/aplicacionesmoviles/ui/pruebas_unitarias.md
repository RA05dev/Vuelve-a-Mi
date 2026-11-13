# Guía de pruebas unitarias

Estas pruebas validan reglas locales y no usan Firebase, Supabase, Internet ni un teléfono.

## Archivos y alcance

| Archivo | Casos | Alcance |
|---|---|---|
| `Sprint2UnitCasesTest.kt` | U01-U05 | correo, título, descripción, fotografía y protocolo |
| `Sprint3UnitTest.kt` | U31-U32 | combinación y limpieza de filtros de búsqueda |
| `Sprint4UnitTest.kt` | U41-U42 | filtros de reportes y validación de edición |
| `Sprint5UnitTest.kt` | U51-U52 | contenido del mensaje y bloqueo de conversación |
| `Sprint6UnitTest.kt` | U61-U62 | ventana temporal y autorización para recuperar |

`AccountValidationTest.kt` mantiene dos verificaciones adicionales de registro.

## Ejecución

Desde Android Studio, abrir la clase deseada y pulsar el icono verde de la clase. Desde la raíz del proyecto:

```bash
./gradlew :app:testDebugUnitTest
```

Para ejecutar únicamente los ocho casos nuevos:

```bash
./gradlew :app:testDebugUnitTest \
  --tests 'com.example.aplicacionesmoviles.ui.Sprint3UnitTest' \
  --tests 'com.example.aplicacionesmoviles.ui.Sprint4UnitTest' \
  --tests 'com.example.aplicacionesmoviles.ui.Sprint5UnitTest' \
  --tests 'com.example.aplicacionesmoviles.ui.Sprint6UnitTest'
```

El reporte se genera en `app/build/reports/tests/testDebugUnitTest/index.html`. Estas pruebas no necesitan argumentos de instrumentación; si Android Studio solicita un dispositivo, se creó una configuración incorrecta: debe ser **JUnit**, no **Android Instrumented Tests**.
