# Vuelve a Mí

Aplicación Android para publicar, buscar y consultar objetos perdidos o encontrados en las 26 estaciones de la Línea 1 de Lima. Prototipo académico desarrollado en Kotlin con interfaces XML, Firebase Authentication y Supabase.

La aplicación es informativa: la entrega y recuperación se realizan siguiendo las indicaciones del personal de la estación. El chat no sustituye ese procedimiento y marcar un reporte como recuperado es una **declaración de su autor**, no una certificación de Línea 1.

## Funcionalidades actuales

- Registro e inicio de sesión por correo y contraseña, verificación del correo, recuperación/cambio de contraseña y cierre de sesión.
- Perfil con nombre, teléfono y foto; edición y eliminación de cuenta.
- Inicio con publicaciones recientes, referencia de estación y filtros rápidos.
- Publicación de objetos perdidos/encontrados con descripción, categoría, estación, fecha y fotografía.
- Búsqueda por texto, categoría, estación, tipo y fecha desde; resultados en lista y mapa por estación.
- Reportes separados en **Todos los reportes** y **Mis publicaciones**, con filtros de estado y tipo. Las retiradas solo son visibles para su autor.
- Detalle, edición y retirada de publicaciones propias; recuperación declarada por autor.
- Posibles coincidencias entre reportes activos de diferentes usuarios, del tipo opuesto y misma categoría, en toda la línea y con fechas del suceso separadas hasta 5 días en cualquier sentido. Se priorizan fechas coherentes y se advierte si el hallazgo figura antes de la pérdida. Máximo 20 sugerencias por consulta; no confirma propiedad.
- Chat privado informativo vinculado al reporte, bloqueo y reporte de conversación; sonido local para mensajes nuevos mientras el chat está visible.
- Ayuda, temas claro/oscuro y preferencias de tamaño de texto.

**Pendientes:** acceso con Google, FCM/notificaciones fuera del chat, revisión automatizada de reportes de conversación, confirmación por personal de estación y pruebas integrales adicionales. El chat consulta novedades aproximadamente cada 8 segundos mientras está abierto; no tiene recepción push en segundo plano. El sonido requiere comprobación manual con dos dispositivos. No se declara una auditoría completa de accesibilidad o seguridad.

## Arquitectura y estructura

```text
Android (Activities + XML)
  → ViewModels / LiveData / coroutines
  → repositorios
  → Firebase Auth (identidad)
  → Supabase Data API / RPC / Storage (Firebase ID token)
  → PostgreSQL + políticas RLS

Supabase Edge Functions
  → Firebase Admin: autorización y eliminación de cuenta
```

| Directorio | Contenido |
|---|---|
| `app/src/main/java/com/example/aplicacionesmoviles/ui` | Pantallas, estado y presentación |
| `app/src/main/java/com/example/aplicacionesmoviles/data` | Repositorios, cliente HTTP y modelos |
| `app/src/main/res` | Layouts XML, textos, estilos, temas e imágenes |
| `supabase/migrations` | Esquema, catálogos, coordenadas, RLS y funciones SQL |
| `supabase/functions` | `firebase-access` y `delete-account` |
| `scripts` | Herramientas auxiliares administrativas/de desarrollo |

No hay un backend Spring Boot en esta versión. No se requieren Room, MockAPI, Retrofit, MySQL ni un servidor propio. El acceso a Supabase está implementado con `HttpURLConnection`; las contraseñas pertenecen exclusivamente a Firebase Auth.

## Software necesario

| Herramienta | Versión/requisito del proyecto |
|---|---|
| Android Studio | Versión compatible con Android Gradle Plugin 8.5.2; usar Gradle JDK 17 |
| JDK | 17 |
| Android SDK | Platform 34, Build Tools 34.0.0 y Platform Tools/ADB |
| Android de prueba | Android 7.0/API 24 o superior; teléfono o emulador con Google Play services para Maps |
| Gradle | Wrapper incluido, 8.7; no es necesario instalar Gradle globalmente |
| Git | Para clonar y trabajar con ramas |
| Supabase CLI | Para preparar/desplegar un backend propio; no es necesaria para ejecutar un backend ya configurado |
| Python 3 | Solo para scripts auxiliares y configuración del secreto administrativo |
| Internet | Descarga inicial de dependencias, autenticación, datos, imágenes y mapas |

El escritorio ejecuta Android Studio y un emulador; no existe una versión web o de escritorio de la app. No hace falta Docker para usar un proyecto Supabase alojado y aplicar SQL desde su panel.

### Librerías principales

Gradle descarga las dependencias automáticamente desde Google Maven y Maven Central.

| Componente | Versión |
|---|---|
| Kotlin / Android Gradle Plugin | 1.9.24 / 8.5.2 |
| Google Services Gradle Plugin | 4.4.2 |
| Firebase BoM / Firebase Auth | 33.7.0 / versión administrada por BoM |
| Maps SDK (`play-services-maps`) | 19.0.0 |
| AppCompat / Material Components | 1.7.0 / 1.12.0 |
| ConstraintLayout / Activity | 2.1.4 / 1.8.0 |
| Lifecycle ViewModel y LiveData KTX | 2.8.0 |
| Coroutines Android y Play Services | 1.8.1 |
| Firebase Admin, solo Edge Functions | 13.5.0, importado mediante Deno/npm |
| JUnit, pruebas locales | 4.13.2 |

Las versiones efectivas están en `app/build.gradle.kts`, `gradle/libs.versions.toml` y los archivos `deno.json`/`deno.lock` de cada función.

## 1. Descargar el código

```bash
git clone https://github.com/RA05dev/Vuelve-a-Mi.git
cd Vuelve-a-Mi
git switch main
```

También puede descargarse el ZIP desde GitHub → Code → Download ZIP. Extraerlo antes de abrir la carpeta raíz en Android Studio. Usar `main` para el estado integrado; los tags permiten consultar hitos anteriores.

## 2. Elegir el entorno de servicios

Hay dos formas de preparar la app:

1. **Entorno existente autorizado:** solicitar al responsable los datos de configuración del cliente por un canal privado. No crear ni modificar tablas o funciones de ese entorno. Nunca se necesita entregar una cuenta de servicio al desarrollador que solo ejecutará la app.
2. **Entorno propio, recomendado para un clon independiente:** crear Firebase y Supabase, adaptar los identificadores fijados en el código y aplicar las migraciones a una base nueva, como se explica debajo.

**Clonar no proporciona credenciales ni crea el backend.** Sin configuración no funciona el recorrido completo de registro, perfiles, publicaciones y chat. Las URL e identificadores de proyecto presentes en el código histórico no otorgan acceso administrativo.

## 3. Configurar Firebase

1. Crear un proyecto Firebase y registrar una aplicación **Android** con el identificador exacto `com.example.aplicacionesmoviles`.
2. Descargar su archivo `google-services.json` y guardarlo en `app/google-services.json`. Está ignorado por Git.
3. En Authentication → proveedores de acceso, habilitar **Correo electrónico/contraseña**. Google Login no está implementado; no es necesario habilitarlo.
4. Revisar las plantillas de verificación de correo y recuperación de contraseña y sus dominios/URL de acción antes de probar los correos reales. Revisar también spam y límites de envío.
5. Para desplegar las funciones del backend propio, crear una cuenta de servicio Firebase Admin y guardar el JSON fuera del repositorio. Se cargará únicamente como secreto en Supabase.

Se usa Firebase Auth; no se necesita Firestore, Firebase Storage ni Firebase Cloud Functions. La arquitectura no requiere activar Blaze para desplegar estas funciones, que se alojan en Supabase. Ver [configuración oficial de Firebase Android](https://firebase.google.com/docs/android/setup).

### Si el ID Firebase es diferente de `vuelve-a-mi`

El código actual valida explícitamente el ID `vuelve-a-mi`. No basta con reemplazar el JSON Android. **Antes de aplicar migraciones o desplegar funciones en tu entorno**, adaptar:

- `PROJECT_ID` en `supabase/functions/firebase-access/index.ts` y `supabase/functions/delete-account/index.ts`.
- Las comparaciones `iss` y `aud` en las migraciones SQL, incluidas las políticas de perfiles, avatares y `publicaciones_identidad_valida()`.
- El ID Firebase y el `PROJECT_REF` de Supabase en `scripts/configurar-secreto-firebase.py` si se usará ese script.
- Otros scripts de pruebas remotas antes de ejecutarlos: contienen referencias al entorno de desarrollo original y no son parte del inicio normal.

Localiza las referencias con:

```bash
rg -n 'vuelve-a-mi|obqvmdvrxhgdijktvfqz' supabase scripts
```

`rg` es opcional; puede usarse la búsqueda global del editor. El ID de proyecto no es una contraseña, pero las verificaciones deben coincidir con tu proyecto para no rechazar las sesiones. No eliminar estas validaciones para hacer funcionar otro entorno. En un entorno existente, no editar migraciones ya aplicadas: cualquier cambio requiere una migración posterior revisada.

## 4. Configurar Supabase y la base de datos

1. Crear un proyecto Supabase alojado, guardar su contraseña de base de datos de forma privada y obtener su **Project URL**, **Project Reference** y **publishable key**.
2. En Authentication → Third-party Auth, agregar Firebase con el ID del proyecto del paso anterior. No se usa Supabase Auth para registrar usuarios ni se duplican sus contraseñas. Ver [integración Firebase–Supabase](https://supabase.com/docs/guides/auth/third-party/firebase-auth).
3. Sobre una **base nueva**, ejecutar una vez cada archivo de `supabase/migrations` en orden ascendente por nombre, desde `202610140001_perfiles.sql` hasta `202610150016_reportes_ambito_estado_tipo.sql`. Puede hacerse con el SQL Editor del panel, copiando cada archivo completo y verificando su resultado antes de continuar.
4. No ejecutar otra vez estas migraciones en el proyecto original ni en una base que ya las contiene. Varias crean objetos y no son idempotentes. En el entorno original se aplicaron mediante consultas administrativas: no asumir que su historial está reconciliado con `supabase db push`. Para adoptar ese flujo hay que reconciliar primero el historial de migraciones; no ejecutar `db push` o `db reset` a ciegas.
5. Comprobar que RLS esté habilitado y conservar los permisos definidos en SQL. No abrir acceso anónimo para solucionar fallos de autenticación.

### Datos y almacenamiento creados por las migraciones

| Objeto | Uso |
|---|---|
| `perfiles` | UID Firebase, nombre, teléfono y metadatos; perfil privado |
| `account_deletions` | Bloqueo interno de cuentas en proceso de eliminación |
| `categorias` | Catálogo inicial de categorías |
| `estaciones` | 26 estaciones, orden y coordenadas de referencia |
| `publicaciones` | Autor, tipo, título, descripción, categoría, estación, fecha, foto y estado |
| `conversaciones` / `mensajes` | Comunicación privada entre autor y consultante |
| `bloqueos_conversacion` / `reportes_conversacion` | Bloqueos y reportes privados; revisión administrativa manual |
| `plantillas_mensaje` | Compatibilidad histórica; no se muestran respuestas rápidas en la UI actual |

Las migraciones también crean RPC, triggers, índices y políticas. Deben conservarse completas, no solo copiar las tablas. No se incluyen usuarios ni publicaciones personales de demostración.

Buckets **privados**, creados mediante SQL:

- `avatars`: JPEG, máximo 1 MiB; ruta propia `FirebaseUID/avatar.jpg`.
- `publicaciones`: JPEG, máximo 5 MiB; ruta `FirebaseUID/UUID-publicacion/foto.jpg`.

El cliente prepara las imágenes antes de subirlas. No convertir los buckets en públicos. Las coordenadas son referencias de estaciones, no GPS del objeto ni del teléfono; su fuente queda en la migración de coordenadas y la atribución de la pantalla.

Estados: `BORRADOR → ACTIVA → RETIRADA` o `RECUPERADA`. Las acciones corresponden al autor; no se permite reabrir desde la app. Entregar un hallazgo al personal no basta para declarar que el dueño ya lo recuperó. No hay cierre automático de otra publicación relacionada.

## 5. Preparar y desplegar las Edge Functions

Necesario una vez para un backend propio; no repetir si se usa un entorno existente autorizado.

```bash
supabase login
supabase link --project-ref TU_PROJECT_REF
```

Las funciones necesitan el secreto **`FIREBASE_SERVICE_ACCOUNT_B64`**, que contiene el JSON administrativo codificado en Base64. Base64 no cifra: tratarlo igual que la clave privada original.

Después de adaptar las constantes del script a **tus** proyectos, cargarlo sin imprimir la credencial:

```bash
python3 scripts/configurar-secreto-firebase.py \
  --credential /ruta/privada/cuenta-servicio.json \
  --cli /ruta/al/ejecutable/supabase
```

El script usa un temporal privado y lo elimina. No ejecutar con el `PROJECT_REF` original si se pretende configurar un clon independiente. Otra opción es guardar el valor directamente en Secrets del panel, sin incluirlo en archivos versionados, chats o capturas.

Desplegar desde la raíz del repositorio:

```bash
supabase functions deploy firebase-access --project-ref TU_PROJECT_REF
supabase functions deploy delete-account --project-ref TU_PROJECT_REF
```

- `firebase-access` verifica el Firebase ID token y asigna el claim `role: authenticated`. Android renueva después el token y lo utiliza para acceder a Supabase.
- `delete-account` exige autenticación reciente, bloquea la cuenta, limpia publicaciones/fotos/perfil y elimina la identidad Firebase. Usa `SUPABASE_URL` y `SUPABASE_SERVICE_ROLE_KEY` únicamente en el entorno del servidor; verificar su disponibilidad en el proyecto alojado.
- `supabase/config.toml` define `verify_jwt=false` para ambas funciones porque ellas verifican el token Firebase con Admin SDK. Esto **no** significa que sean endpoints sin autenticación. No retirar esa verificación del handler.

No desplegar Firebase Cloud Functions para este flujo. Ver [despliegue de Edge Functions](https://supabase.com/docs/guides/functions/deploy).

## 6. Configurar Google Maps

1. En un proyecto de Google Cloud autorizado, habilitar **Maps SDK for Android**.
2. Crear una clave restringida a aplicaciones Android: paquete `com.example.aplicacionesmoviles` y SHA-1 del certificado usado para firmar tu app. Cada desarrollador suele tener un certificado debug diferente.
3. Restringir la clave al Maps SDK for Android. No reutilizar una clave de servidor sin restricciones.
4. Obtener el SHA-1 local, cuando las configuraciones previas estén completas, con:

```bash
./gradlew signingReport
```

5. Guardar la clave únicamente en `MAPS_API_KEY` de `local.properties`.

Comprobar en Google Cloud los requisitos de facturación, cuotas y precios vigentes antes de habilitar Maps; no se promete consumo ilimitado ni que toda configuración esté libre de facturación. La clave restringida puede ser de un proyecto autorizado ya existente. Ver [configuración oficial de Maps SDK](https://developers.google.com/maps/documentation/android-sdk/get-api-key).

Sin clave, la pantalla avisa que Maps no está configurado y se puede usar la búsqueda en lista. No se solicitan permisos de ubicación GPS. No se necesita Places API, Geocoding API ni Directions API para el mapa actual de estaciones.

## 7. Configuración local de Android

Copiar el ejemplo de la raíz:

```bash
cp local.properties.example local.properties
```

Completar **en tu equipo**:

```properties
sdk.dir=/ruta/a/tu/Android/Sdk
SUPABASE_URL=https://TU_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=REEMPLAZAR_LOCALMENTE
MAPS_API_KEY=REEMPLAZAR_LOCALMENTE
```

No copiar literalmente estos marcadores. `sdk.dir` debe apuntar al SDK local; en Windows usar el formato que genere Android Studio. `MAPS_API_KEY` puede quedar vacío para probar solo lista. Firebase y Supabase válidos son necesarios para los flujos autenticados.

En Android Studio:

1. Open → seleccionar la raíz `Vuelve-a-Mi`.
2. Configurar **Gradle JDK 17** e instalar los componentes SDK indicados.
3. Confirmar `app/google-services.json` y `local.properties` antes de sincronizar: Gradle lee este último al configurar el proyecto.
4. Ejecutar **Sync Project with Gradle Files** con conexión a Internet y modo Offline desactivado en la primera descarga.
5. Elegir el módulo `app` y un dispositivo de prueba.

## 8. Ejecutar y probar

### En emulador desde la PC

Crear un dispositivo virtual API 24 o superior, preferiblemente API 34 con imagen **Google Play**. Iniciarlo y pulsar Run en Android Studio. La PC necesita recursos suficientes para el emulador; también puede usarse un teléfono físico.

### En teléfono Android

Habilitar opciones de desarrollador y depuración USB, conectar con un cable de datos y aceptar la autorización del equipo. Seleccionar el teléfono y pulsar Run. Tras instalar, puede desconectarse y usarse normalmente con Internet; no depende de mantener Android Studio abierto.

Alternativa por terminal en Linux/macOS, una vez configurado el entorno:

```bash
chmod +x gradlew
./gradlew assembleDebug
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

En Windows usar `gradlew.bat assembleDebug`. El APK debug queda en `app/build/outputs/apk/debug/app-debug.apk`; no se publica en este repositorio. Para distribución formal se necesita una compilación release firmada, fuera del alcance de estos pasos. Otra app con el mismo identificador puede ser sustituida si comparte firma; una firma distinta impide actualizarla. Desinstalar borra los datos locales.

### Recorrido funcional sugerido

1. Registrar una cuenta de prueba, verificar correo y comprobar su fila de perfil en Supabase.
2. Cerrar sesión, iniciar sesión y probar recuperación/cambio de contraseña, edición y foto del perfil.
3. Publicar un Perdí y un Encontré con fotografía; revisar persistencia y visibilidad desde una segunda cuenta.
4. Probar búsqueda en lista/mapa, filtros, limpieza y retorno desde detalle.
5. En Reportes, alternar comunidad/propias, estados y tipo; verificar que retiradas ajenas no aparezcan.
6. Probar coincidencias con dos cuentas, misma categoría, tipos opuestos, estaciones distantes y fechas separadas hasta 5 días. Una diferencia de 6 días queda fuera.
7. Abrir el chat desde un reporte ajeno, enviar/responder y probar bloqueo. Para el sonido mantener abierto el chat receptor en **otro dispositivo**; al alternar cuentas en un solo teléfono no hay recepción audible simultánea.
8. En una cuenta desechable, probar retirada, declaración de recuperación y eliminación de cuenta. No realizar esas pruebas con datos que se quieran conservar.
9. Comprobar temas claro/oscuro, tamaño de texto, teclado y navegación.

Estos pasos son una guía, no evidencias de que todos los escenarios se hayan probado. Hay pruebas JUnit locales y pruebas Deno de handlers con servicios simulados; no sustituyen integración real, revisión de RLS ni pruebas en dispositivos. Si se ejecutan pruebas locales Android, el comando es `./gradlew testDebugUnitTest`; para análisis Android, `./gradlew lintDebug`.

## Problemas frecuentes

| Problema | Qué revisar |
|---|---|
| `MapView`/`LatLng` no encontrado en editor | Sincronización Gradle, conexión, modo Offline e importación de `play-services-maps`; no cambiar la clase XML para ocultarlo |
| Falta `google-services.json` o cliente Firebase incorrecto | Ubicación en `app/` y paquete exacto registrado en Firebase |
| Falla el registro o no aparece perfil | Proveedor correo/contraseña, Edge Functions, secreto Admin, claim renovado, integración externa y RLS |
| Supabase devuelve 401/403 | Sesión válida, ID Firebase coherente en proveedor/functions/SQL y publishable key del mismo proyecto; no habilitar acceso anónimo |
| RPC o columna inexistente | Aplicación de todas las migraciones en orden al backend correcto |
| Mapa vacío o no autorizado | API habilitada, clave/restricciones, paquete, SHA-1 debug, servicios Google, red y requisitos de Google Cloud |
| No llega el correo | Dirección registrada, spam, plantilla/acción de Firebase y límites de envío; el mensaje de recuperación es genérico para no revelar cuentas |
| No hay coincidencias | Ambos activos, autores diferentes, tipo opuesto, categoría igual y fechas del suceso dentro de ±5 días; pulsar Actualizar coincidencias |
| No suena el chat | Chat receptor visible, carga inicial finalizada, mensaje ajeno nuevo y sonido de notificaciones habilitado; no hay FCM |

## Credenciales y publicación del repositorio

- `local.properties`, `app/google-services.json`, `.env`, claves de firma y archivos Firebase Admin están excluidos por `.gitignore`.
- Nunca poner en Android o Git la clave privada Firebase, claves `service_role`/secret de Supabase, contraseñas de base de datos ni tokens de acceso personales.
- Las claves de cliente Firebase/Maps y la publishable key se usan en el dispositivo y no equivalen a credenciales administrativas; aun así, este repositorio no publica sus valores reales. La seguridad de los datos depende de Auth, RLS y restricciones de API, no de ocultar un APK.
- Antes de publicar cambios, revisar `git status` y `git diff --cached`. No usar capturas ni logs que muestren credenciales. Si se publica un secreto, retirarlo del archivo no basta: revocarlo/rotarlo y evaluar el historial.
- Revisión del 16/10/2026: se examinaron los archivos versionados y 405 blobs del historial alcanzable mediante patrones de API keys, JWT, tokens y claves privadas; no se encontraron coincidencias ni rutas de configuración privada versionadas. Es una revisión acotada, no garantía absoluta ni auditoría del panel de servicios, forks o archivos no alcanzables.
- `README.md` es la documentación pública de instalación. `docs/` se conserva localmente y deja de versionarse; sus versiones publicadas anteriormente permanecen en el historial de Git. Los SQL, funciones y archivos técnicos necesarios para reconstruir el backend sí forman parte del repositorio.

## Desarrollo e historial

La aplicación conserva el identificador `com.example.aplicacionesmoviles`. La base mínima se preparó a partir del prototipo anterior LineaUno y evolucionó por sprints; el historial de este repositorio no representa la creación desde cero de aquel prototipo.

Trabajar en ramas derivadas de `main`, registrar avances comprobables e integrar mediante merge. Los tags conservan los hitos de los sprints. La versión Android actual es **0.6.0**; los ajustes posteriores se identifican también mediante commits/tags de Git.

No es necesario desplegar el código Android en otra plataforma para probarlo: se instala en el teléfono/emulador y se conecta a Firebase, Supabase y Maps configurados. GitHub almacena el código y el historial, no ejecuta la app.
