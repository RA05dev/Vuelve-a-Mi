# Reportes: separación entre comunidad y gestión personal

Rama mejoras-generales, posterior a v0.6.0. Textos agrupados en la sección Reportes de strings.xml. Interfaz XML con tres selecciones independientes: ámbito, estado y tipo.

- Todos los reportes: publicaciones de la comunidad (incluye propias), estado ACTIVA o RECUPERADA.
- Mis publicaciones: solo del autor autenticado, estado ACTIVA, RETIRADA o RECUPERADA.
- Tipo en ambos ámbitos: TODOS, PERDIDO o ENCONTRADO. Al cambiar ámbito se abre ACTIVA y se conserva tipo. Primera entrada: COMUNIDAD / ACTIVA / TODOS. Selecciones conservadas en SavedStateHandle al recrear pantalla.

Recuperados de comunidad son públicos para usuarios autenticados; retiradas solo en ámbito propio. RPC listar_reportes_filtrados con SECURITY INVOKER y RLS existente, filtros aplicados antes de total/paginación, página de 30 y cursor created_at/id. No modifica permisos ni registros existentes. Mantiene listar_reportes para clientes anteriores. Migración 202610150016_reportes_ambito_estado_tipo.sql aplicada en Supabase.

Ver coincidencias solo en tarjetas propias activas dentro de Mis publicaciones; edición, retirada y recuperación permanecen en detalle. Sin cambios al menú inferior.

Validación manual pendiente del usuario: alternar ámbitos y estados; comprobar que las retiradas ajenas no aparecen, recuperadas propias no incluyen otras cuentas, combinar tipos, actualizar/cargar más, volver del detalle y girar pantalla. Verificar tema claro/oscuro y letra grande. El agente no compiló ni generó APK ni ejecutó pruebas funcionales.
