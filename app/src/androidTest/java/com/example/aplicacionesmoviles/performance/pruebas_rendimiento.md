# Pruebas de rendimiento móvil para SQA

Cinco casos ejecutables sobre los repositorios Android de Vuelve a Mí. La medición empieza justo antes de invocar la operación y termina cuando el repositorio procesa la respuesta. Se usa un teléfono, con dos calentamientos y diez muestras por caso. Todos los tiempos se expresan en milisegundos.

## Preparación y ejecución

1. Configurar Firebase y Supabase de QA en `app/google-services.json` y `local.properties`. Habilitar la depuración USB y conectar un solo dispositivo. Registrar la red activa.
2. Desde la raíz del proyecto, ejecutar estos comandos:

   ```bash
   git switch pruebas-rendimiento-movil
   adb devices -l
   ./gradlew connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.runRemoteQa=true \
     -Pandroid.testInstrumentationRunnerArguments.package=com.example.aplicacionesmoviles.performance
   ```

3. Confirmar que Gradle ejecutó cinco pruebas y consultar el XML y los archivos Logcat por caso en `app/build/outputs/androidTest-results/connected/debug/`. Las mediciones usan la etiqueta `PERF_SEARCH`. Registrar únicamente la evidencia filtrada y evitar copiar identificadores de cuentas, credenciales o tokens.

Las pruebas crean cuentas y datos temporales. La infraestructura de QA elimina las cuentas al cierre y reporta si falla la limpieza. Preparar los datos, autenticar la cuenta y limpiar quedan fuera de las muestras. Para PERF-02 se prepara de antemano un JPEG sintético de 40 × 40 píxeles. La medición incluye su transferencia y la confirmación de la publicación. Las comparaciones futuras deben conservar el dispositivo, la red, los datos y el tamaño de la foto.

## Casos y resultados

### PERF-01 · Búsqueda general y mapa

Ejecutar en paralelo la consulta de la primera página y la de agrupaciones por estación, con filtros vacíos. Registrar el tiempo total hasta recibir ambas respuestas y los conteos de publicaciones y estaciones.

Muestras 1 a 10 (ms): 268, 235, 286, 241, 248, 241, 253, 238, 307, 238.

Las diez respuestas conservaron 10 publicaciones y 8 estaciones.

### PERF-02 · Publicar un objeto perdido

Cargar los catálogos y preparar la categoría, estación, fecha y JPEG (imagen de prueba de 40 × 40 píxeles) antes de cronometrar. Para cada calentamiento y muestra, generar un identificador nuevo e invocar el repositorio de publicación. La operación termina cuando el repositorio confirma que el reporte quedó activo tras guardar y subir la foto.

Muestras 1 a 10 (ms): 1651, 1865, 1843, 1797, 1841, 2661, 1848, 2262, 2042, 2446.

### PERF-03 · Buscar una publicación por texto

Crear un reporte temporal con un título único. Consultar la primera página usando ese título como filtro. Tras cada consulta, comprobar que la respuesta contiene el reporte esperado.

Muestras 1 a 10 (ms): 251, 204, 245, 460, 283, 251, 235, 211, 243, 411.

### PERF-04 · Consultar el detalle de un reporte

Crear y activar un reporte temporal. Consultar el detalle por su identificador y comprobar que se devuelve el reporte esperado con estado `ACTIVA`.

Muestras 1 a 10 (ms): 235, 246, 486, 232, 246, 235, 227, 492, 231, 245.

### PERF-05 · Cargar «Mis reportes»

Crear y activar un reporte con la cuenta QA. Consultar la primera página de reportes propios activos, con todos los tipos, y comprobar que aparece el reporte temporal.

Muestras 1 a 10 (ms): 232, 222, 222, 446, 265, 238, 231, 221, 477, 337.

## Resumen para el informe final

Corrida del **5 de diciembre de 2026, 03:59–04:01 (America/Lima)**, en un Samsung SM-A032M con Android 13 (API 33), Wi-Fi y Vuelve a Mí 0.7.0 (debug). Se ejecutó desde la rama `pruebas-rendimiento-movil` sobre el commit base `3086268`, con la suite de rendimiento añadida localmente.

Gradle finalizó con `BUILD SUCCESSFUL` en 2 min 22 s. El XML confirmó **5 pruebas ejecutadas, 0 fallos, 0 errores y 0 omitidas**. Logcat registró **50 muestras válidas**.

| Caso | Promedio (ms) | Mediana (ms) | Mínimo (ms) | P95 y máximo (ms) |
|---|---:|---:|---:|---:|
| PERF-01 · Búsqueda general y mapa | 255,5 | 244,5 | 235 | 307 |
| PERF-02 · Publicar un objeto perdido | 2025,6 | 1856,5 | 1651 | 2661 |
| PERF-03 · Buscar por texto | 279,4 | 248 | 204 | 460 |
| PERF-04 · Consultar detalle | 287,5 | 240 | 227 | 492 |
| PERF-05 · Cargar «Mis reportes» | 289,1 | 235 | 221 | 477 |

Para el informe SQA, las medianas de las consultas quedaron entre **235 y 248 ms**. Publicar un objeto perdido registró una mediana de **1.856,5 ms**, incluida la transferencia del JPEG de prueba y la confirmación de que el reporte estaba activo.

La mediana representa el tiempo central observado. Con diez muestras, el P95 por el método de rango más próximo coincide con el máximo. Las cifras constituyen una línea base para estas operaciones y condiciones. La suite valida que cada operación se completó y no aplica un umbral de latencia. El alcance cubre las operaciones remotas desde un dispositivo. El renderizado, la captura de fotos y las pruebas de carga requieren mediciones específicas.
