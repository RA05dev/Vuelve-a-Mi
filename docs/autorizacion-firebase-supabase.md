# Autorización Firebase–Supabase en el plan gratuito

## Decisión

Firebase permanece en Spark. Se propone ejecutar `firebase-access` en Supabase Edge Functions dentro de los límites del plan Free. No se activa facturación ni se despliegan Firebase Cloud Functions. Las cuotas no equivalen a capacidad ilimitada; controlar uso en los paneles y no actualizar planes automáticamente.

## Contrato Android

POST a `https://obqvmdvrxhgdijktvfqz.supabase.co/functions/v1/firebase-access` con `Authorization: Bearer <Firebase ID token>`. No enviar UID ni rol. No incluir este token en logs. La URL no implica que la función ya esté desplegada.

Tras registro o inicio de sesión: obtener token; llamar a la función; si responde 200, ejecutar `getIdToken(true)` y usar ese token renovado con Supabase. Llamar una vez al entrar y volver a intentarlo de forma limitada si responde 503; no llamar en cada consulta ni en bucles. 401 requiere recuperar sesión; 409 requiere revisar configuración administrativa. No anunciar perfil completo hasta que se persista en la base de datos.

## Seguridad implementada

SDK oficial firebase-admin fijado a 13.5.0 con dependencias bloqueadas. Verificación criptográfica de ID token para `vuelve-a-mi`, incluida revocación (`verifyIdToken(token, true)`). Consultar usuario actual, rechazar deshabilitados y derivar UID únicamente de la identidad verificada. Añadir exclusivamente `role: authenticated`; conservar otros claims y rechazar un rol diferente existente. No se modifican claims si ya tiene el rol.

`verify_jwt=false` solo en esta función: el control del gateway Supabase se sustituye por verificación Firebase dentro del handler, no por acceso anónimo. No modificar RLS para permitir anon. La función no usa la clave service_role ni consulta datos de perfiles.

Las actualizaciones de custom claims de Firebase sustituyen el conjunto completo. Este flujo debe ser el único escritor de claims de la aplicación durante el MVP; si aparece otro administrador/proceso que los modifica concurrentemente, coordinar esas escrituras antes de ampliar roles.

## Credencial

La cuenta de servicio se guarda como secret `FIREBASE_SERVICE_ACCOUNT_B64` en Supabase. Base64 es transporte, no cifrado. El JSON original permanece fuera del repositorio. No ponerlo en Android ni compartirlo por chat. El script `scripts/configurar-secreto-firebase.py` carga el secreto desde un archivo local usando un temporal privado que elimina al terminar; no imprime la credencial.

## Despliegue

1. Iniciar sesión con la CLI oficial: `supabase login`.
2. Ejecutar desde la raíz `python3 scripts/configurar-secreto-firebase.py --credential /ruta/privada/cuenta.json --cli /ruta/al/ejecutable/supabase`.
3. Ejecutar `supabase functions deploy firebase-access --project-ref obqvmdvrxhgdijktvfqz` desde la raíz. La configuración versionada contiene verify_jwt=false y la función verifica Firebase.
4. Comprobar que anónimo recibe 401 y GET recibe 405. Probar con dos cuentas de prueba: alta, token renovado, acceso a perfil propio y rechazo del ajeno. Revocar/deshabilitar una cuenta y verificar rechazo.
5. Aplicar la migración de perfiles solo tras revisar el estado remoto; probar sus políticas. Este trabajo aún no acredita integración completa.

## Evidencia local

13 pruebas del handler aprobadas, comprobación de tipos de index.ts aprobada. Inicio HTTP real local con SDK cargado: GET 405 y POST sin sesión 401. Las pruebas del handler usan un servicio simulado; no acreditan por sí solas verificación con tokens reales, compatibilidad del runtime desplegado ni políticas RLS remotas.

Actualización 15/10/2026: login, secreto y despliegue comprobados. El recorrido con tokens reales y perfiles pasó con dos cuentas temporales, eliminadas al finalizar. No se alteró la facturación. Ver recorrido-sprint-1.md.

## Fuentes

- https://supabase.com/docs/guides/auth/third-party/firebase-auth
- https://supabase.com/docs/guides/functions/secrets
- https://firebase.google.com/docs/auth/admin/verify-id-tokens
- https://firebase.google.com/docs/functions/get-started
- https://supabase.com/pricing
