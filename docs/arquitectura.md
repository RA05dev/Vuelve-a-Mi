# Arquitectura acordada

Estado: arquitectura aplicada en la rama Sprint 1 para autenticación y perfiles. Otros módulos siguen como diseño objetivo.

Android Kotlin con vistas XML y un módulo app. Incorporación progresiva de MVVM: UI/Activities y ViewModels exponen estado; repositorios encapsulan los servicios. Las Activities no ejecutarán consultas ni persistirán contraseñas. Se crearán capas y archivos cuando tengan una responsabilidad real.

Firebase Authentication es la única fuente de identidad (correo/contraseña, sesión y recuperación). Supabase PostgreSQL almacena perfiles y datos del negocio. Storage almacena imágenes y Realtime apoyará el chat. Firebase Cloud Messaging distribuye avisos enviados desde código de servidor confiable. Google Maps se incorpora en Sprint 3.

La conexión Android–Supabase usa clave publicable e ID token Firebase vigente. Requiere configurar Firebase como proveedor externo en Supabase, emitir el claim `role: authenticated` desde servidor confiable y aplicar RLS por `auth.jwt()->>'sub'`. El UID Firebase se representa como texto, no como UUID de Supabase Auth. No se crea un segundo sistema de contraseñas en Supabase.

La clave publicable identifica el proyecto y no autoriza por sí sola los datos privados. No incluir service_role ni Firebase Admin en Android. Renovar tokens y reintentar creación de perfil de forma idempotente si Firebase completa el registro y la base de datos falla.

No se implementan Spring Boot ni Azure MySQL en la arquitectura elegida. Room podría incorporarse posteriormente como caché, nunca como autoridad de identidad.

## Sprints

1. HU01, HU02, HU08: autenticación y perfil.
2. HU03, HU04, HU09: publicaciones, imágenes y estados.
3. HU05, HU06: filtros y mapa de reportes por estación.
4. HU07: chat informativo, permisos por participante y recuperación en estación.
5. HU10: coincidencias, avisos e integración final.

Cada sprint requiere validación propia. Para el chat se prefieren mensajes estructurados; un chat libre no permite garantizar que nadie proponga una entrega directa.

## Referencias

- https://supabase.com/docs/guides/auth/third-party/firebase-auth
- https://developer.android.com/build/releases/agp-8-5-0-release-notes

## Autorización en Spark

La función `firebase-access` se implementa en Supabase Edge Functions para habilitar el rol desde una sesión Firebase verificada. Ver [contrato y despliegue](autorizacion-firebase-supabase.md). Función desplegada; autorización y perfiles verificados con cuentas de prueba reales.
