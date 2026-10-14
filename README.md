# Vuelve a Mí

Aplicación Android para información y búsqueda de objetos perdidos en la Línea 1 de Lima. La recuperación se realiza en la estación; el chat previsto es informativo.

## Estado de esta base

Una pantalla de bienvenida funcional. Aún no incluye autenticación, perfiles, reportes, mapas ni conexiones a servicios. El desarrollo se incorporará por sprints.

Este repositorio comienza con una base mínima preparada a partir de la configuración del prototipo LineaUno. La reutilización posterior se documentará en commits reales; este historial no representa que el prototipo previo haya sido creado aquí.

## Preparación

JDK 17, Android SDK 34 y Build Tools 34.0.0. Gradle Wrapper 8.7, AGP 8.5.2 y Kotlin 1.9.24. Abrir esta carpeta en Android Studio, usar JDK 17 y configurar `sdk.dir` en `local.properties` a partir del ejemplo. Ejecutar `./gradlew assembleDebug lintDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`.

El identificador se conserva: `com.example.aplicacionesmoviles`. Instalar este APK sobre el prototipo con el mismo identificador puede sustituirlo; usar un emulador independiente para comprobar la base.

Firebase JSON y propiedades locales están ignorados. La base compila sin Firebase ni Supabase; se integrarán en Sprint 1. Nunca incluir credenciales administrativas en el cliente.

## Documentación

- [Arquitectura](docs/arquitectura.md)
- [Modelo de datos](docs/modelo-datos.md)
- [Cambios que requiere el informe](docs/actualizacion-informe.md)

`main` conserva hitos verificados. Cada sprint se desarrolla en su rama con varios commits pequeños y verificables. Publicar en GitHub es un paso separado.
