# Seguridad — Sprint 2

Estado: DISEÑADAS E IMPLEMENTADAS, NO EJECUTADAS. La compilación no acredita aprobación.

Clase: `com.example.aplicacionesmoviles.security.Sprint2SecurityTest`.
Herramientas: JUnit 4, AndroidJUnitRunner, Firebase Auth y solicitudes HTTP reales a Supabase. No se necesitan dependencias nuevas, Espresso, MobSF ni SonarQube.

## Alcance y diseño

Pruebas de autenticación, autorización e integridad de datos del Sprint 2, con un caso del Sprint 1. Se evalúa la versión integrada actual, no el cierre histórico del sprint. La rama de Git no crea un entorno remoto separado.

| Caso | Preparación y acción | Criterio de aprobación | Correspondencia temática |
|---|---|---|---|
| SEG01 — Perfil privado (Sprint 1) | Cuentas A/B. B consulta y actualiza su perfil como control. A intenta leer y cambiar el nombre de B. B vuelve a consultar. | A no ve filas ni actualiza el perfil. Todos los campos de B permanecen iguales al control. | MASVS-AUTH-1; API1:2023 |
| SEG02 — Acceso anónimo | A crea publicación activa con JPEG y comprueba ambas rutas con sesión. Se repiten sin Authorization, conservando solo la clave publicable. | No se obtienen filas protegidas ni la fotografía sin sesión. | MASVS-AUTH-1; API2:2023 |
| SEG03 — Suplantación de autor | A crea un borrador propio válido como control y luego intenta crear otro con autor_uid de B. A y B consultan el UUID. | Rechazo 401/403 y ausencia del nuevo registro para A y B, conforme a la política actual que rechaza la operación. | MASVS-AUTH-1; API1:2023 y API3:2023 |
| SEG04 — Borrador y foto ajenos | B crea borrador con JPEG y verifica lectura, edición y sobrescritura propias. A intenta leer/editar el borrador y leer/sobrescribir la foto con otro JPEG válido. | Se deniegan las cuatro acciones; todos los campos y los bytes de la imagen siguen iguales al consultarlos como B. | MASVS-AUTH-1; API1:2023 |
| SEG05 — Activación sin foto | A crea borrador sin imagen y solicita ACTIVA directamente por API. Después sube la foto y repite el mismo cambio como control positivo. | Primer cambio rechazado por el trigger de fotografía (HTTP 400, P0001 y mensaje correspondiente), borrador intacto; segundo cambio permitido con foto. | API3:2023, correspondencia temática con integridad de propiedades |

RLS puede devolver `200 []` al ocultar filas o no actualizar ninguna. Eso se admite cuando corresponde y se contrasta con la lectura del propietario. Storage puede ocultar objetos con 404 o un error 400 que contiene statusCode 404/403/401. Un timeout, error 5xx o respuesta inesperada no cuenta como control aprobado. Una diferencia respecto del contrato esperado requiere investigar; un fallo del test por sí solo no prueba una vulnerabilidad.

Cada prueba registra aserciones y eventos sanitizados con etiqueta `QA-SEG`. No se imprimen tokens, claves, contraseñas ni cuerpos HTTP completos. SEG04 compara bytes completos; no depende solo de que la URL siga existiendo. No se utilizan credenciales administrativas ni se cambian las políticas del servidor.

## Preparación

1. Abrir la rama `pruebas-sprint-2` y conservar una copia de los reportes anteriores: Gradle reutiliza la carpeta del reporte conectado.
2. Conectar el celular por USB, autorizar depuración y disponer de Internet. Se ejecutan solicitudes desde Android; no se abre ni se opera la interfaz de la app.
3. Mantener la configuración Firebase/Supabase existente. No pegar claves en esta guía ni en capturas.
4. Confirmar que se permite crear y eliminar cuentas y publicaciones ficticias en ese entorno. La ejecución usa cuentas aisladas de FirebaseApp con prefijo `qa-seg-`; no utiliza la sesión personal. SEG01/03/04 crean A y B, SEG02/05 solo A: ocho cuentas en total para la suite completa.
5. Reservar unos minutos y no interrumpir la ejecución durante la limpieza.

## Ejecutar desde terminal (recomendado)

Desde la raíz del proyecto:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.aplicacionesmoviles.security.Sprint2SecurityTest \
  -Pandroid.testInstrumentationRunnerArguments.runRemoteSecurity=true \
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

El último argumento conserva los APK instalados; sin él Gradle puede desinstalar la aplicación y borrar su sesión local.

## Ejecutar desde Android Studio

Seleccionar `Sprint2SecurityTest` → Run → Edit Configurations. Si la configuración es **Android Instrumented Tests**, añadir en Instrumentation arguments:

| Nombre | Valor |
|---|---|
| runRemoteSecurity | true |

Si es una configuración **Gradle**, utilizar la tarea y los tres argumentos del comando anterior, incluida la selección de la clase. Usar el argumento de seguridad, no `runRemoteSystem` ni `runRemoteIntegration`.

**Sin `runRemoteSecurity=true` se mostrarán cinco casos SKIPPED. No están aprobados: no se ejecutaron.**

## Resultado y limpieza

La rutina After intenta eliminar solo las cuentas de cada caso mediante la función existente de eliminación de cuenta, que limpia sus datos asociados. También se ejecuta si una aserción falla. Si la limpieza falla, el test falla e informa el UID temporal, sin contraseña. Conservar ese identificador para revisar el entorno; no borrar registros ajenos ni repetir indefinidamente. Una interrupción forzada o pérdida de conexión puede dejar datos pendientes. No interpretar la finalización del cliente como una auditoría administrativa independiente de eliminación.

- Reporte: `app/build/reports/androidTests/connected/debug/index.html`.
- XML y registros del ejecutor: `app/build/outputs/androidTest-results/connected/debug/`.
- Guardar la carpeta HTML completa y el XML en una carpeta de evidencias distinta de sistema/integración antes de ejecutar otra suite.
- Capturar el resumen (5 pruebas, fallos y omitidas) y el listado de SEG01–SEG05. No necesitas capturas de pantallas de la aplicación para estos casos HTTP.
- Para detalle, filtrar Logcat por `QA-SEG`; no compartir Logcat completo sin revisar si contiene información sensible de otros componentes.
- Registrar fecha, dispositivo, Android, APK/commit, entorno, resultado obtenido, evidencia e incidencia. Mantener el fallo inicial si después se corrige y repite.

| Caso | Estado inicial | Resultado obtenido | Evidencia / incidencia |
|---|---|---|---|
| SEG01 | NO EJECUTADO | | |
| SEG02 | NO EJECUTADO | | |
| SEG03 | NO EJECUTADO | | |
| SEG04 | NO EJECUTADO | | |
| SEG05 | NO EJECUTADO | | |

Si aparece un fallo de red, cuotas de Firebase o configuración, registrar bloqueo/incidencia de ejecución; no declarar que se comprobó el control de seguridad. Para marcar APROBADO deben pasar las aserciones y la limpieza. Estos cinco casos no certifican cumplimiento OWASP ni sustituyen una auditoría completa.

## Referencias del plan

- [OWASP MASVS, autenticación y autorización](https://mas.owasp.org/MASVS/07-MASVS-AUTH/)
- [OWASP API1:2023 — autorización de objetos](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/)
- [OWASP API2:2023 — autenticación](https://owasp.org/API-Security/editions/2023/en/0xa2-broken-authentication/)
- [OWASP API3:2023 — autorización de propiedades](https://owasp.org/API-Security/editions/2023/en/0xa3-broken-object-property-level-authorization/)

La correspondencia es temática, según el plan de 25 casos; no afirma haber ejecutado pruebas oficiales MASTG completas.
