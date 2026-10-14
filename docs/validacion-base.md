# Validación de base — 14 de octubre de 2026

- `assembleDebug lintDebug`: BUILD SUCCESSFUL, 46 tareas, 5 min 28 s.
- Lint: 0 errores, 12 advertencias (algunas duplicadas): SDK objetivo y dependencias anteriores a las últimas versiones, reglas de extracción de datos Android 12 y ausencia de icono definitivo. No se ocultaron advertencias. Revisar reglas de backup antes de persistir datos de sesión y añadir icono en el trabajo de interfaz.
- APK generado con applicationId com.example.aplicacionesmoviles, versión 0.1.0, minSdk 24 y targetSdk 34.
- No probado en ejecución: no hay emulador configurado; el dispositivo conectado contiene el prototipo con el mismo identificador. No se instaló encima de él.
- Configuración: Gradle 8.7, JDK 17, AGP 8.5.2, Kotlin 1.9.24. Se descargaron dependencias; el intento offline previo no tenía todos los metadatos necesarios.
- El entorno restringió la escritura de métricas Android y del daemon Kotlin; Kotlin completó la compilación con su mecanismo alternativo. No son errores del código fuente.
- JSON Firebase, propiedades locales y build están ignorados por Git.
- 117 archivos de LineaUno coinciden con la referencia previa. El respaldo de la preparación completa conserva sus dos commits originales fuera de este historial.

Esta validación acredita compilación y análisis estático de la base mínima, no autenticación ni integración con servicios remotos. No hay tests funcionales todavía.
