# Arquitectura acordada

Estado: autenticación/perfiles del Sprint 1 y base de publicaciones del Sprint 2 implementados. El usuario aprobó el cierre funcional del Sprint 2; las pruebas de permisos entre cuentas y fallos de red siguen pendientes.

Android Kotlin con vistas XML y un módulo app. Incorporación progresiva de MVVM: UI/Activities y ViewModels exponen estado; repositorios encapsulan los servicios. Las Activities no ejecutarán consultas ni persistirán contraseñas. Se crearán capas y archivos cuando tengan una responsabilidad real.

Firebase Authentication es la única fuente de identidad (correo/contraseña, sesión y recuperación). Supabase PostgreSQL almacena perfiles y datos del negocio. Storage almacena imágenes y Realtime apoyará el chat. Firebase Cloud Messaging distribuye avisos enviados desde código de servidor confiable. Google Maps se incorpora en Sprint 3.

La conexión Android–Supabase usa clave publicable e ID token Firebase vigente. Requiere configurar Firebase como proveedor externo en Supabase, emitir el claim `role: authenticated` desde servidor confiable y aplicar RLS por `auth.jwt()->>'sub'`. El UID Firebase se representa como texto, no como UUID de Supabase Auth. No se crea un segundo sistema de contraseñas en Supabase.

La clave publicable identifica el proyecto y no autoriza por sí sola los datos privados. No incluir service_role ni Firebase Admin en Android. Renovar tokens y reintentar creación de perfil de forma idempotente si Firebase completa el registro y la base de datos falla.

No se implementan Spring Boot ni Azure MySQL en la arquitectura elegida. Room podría incorporarse posteriormente como caché, nunca como autoridad de identidad.

## Sprints

1. Usuarios y perfil: correo/contraseña, recuperación, perfil, foto y eliminación de cuenta. Login con Google sigue pendiente explícito.
2. Inicio y publicación: Perdí/Encontré, fotografías privadas, Supabase, publicaciones recientes y filtros rápidos; borrador/activa.
3. Búsqueda avanzada: sección Buscar, categoría, estación, tipo, fecha desde, resultados, limpiar filtros y lista/mapa.
4. Reportes y gestión: todos/perdidos/encontrados, Mis publicaciones, editar y retirar publicaciones propias. Reutilizar el mapa del Sprint 3 si corresponde.
5. Comunicación y experiencia: mensajería informativa, Ayuda, accesibilidad y consistencia visual. Drawer eliminado como trabajo adelantado.
6. Recuperación e integración: coincidencias, FCM, marcar Recuperado, listado Recuperados y pruebas integrales.

Se conservan los identificadores HU01–HU10 del informe; cambiar la distribución de sprints no renumera las historias. Ver planificacion-sprints.md.

Cada sprint requiere validación propia. Para el chat se prefieren mensajes estructurados; un chat libre no permite garantizar que nadie proponga una entrega directa.

## Referencias

- https://supabase.com/docs/guides/auth/third-party/firebase-auth
- https://developer.android.com/build/releases/agp-8-5-0-release-notes

## Autorización en Spark

La función `firebase-access` se implementa en Supabase Edge Functions para habilitar el rol desde una sesión Firebase verificada. Ver [contrato y despliegue](autorizacion-firebase-supabase.md). Función desplegada; autorización y perfiles verificados con cuentas de prueba reales.

## Publicaciones del Sprint 2

Los formularios Perdí/Encontré comparten XML, PublicarActivity y PublicationFormViewModel. PublicationRepository organiza el flujo borrador → foto privada → activación, con UUID estable para reintentar. SupabaseClient encapsula el transporte autenticado. PublicationsViewModel alimenta Inicio y limita las descargas de miniaturas. No se copia Room ni MockAPI del proyecto original. Ver publicaciones-sprint-2.md para contrato, RLS y configuración aplicada.
