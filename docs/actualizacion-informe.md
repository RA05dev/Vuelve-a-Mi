# Ajustes pendientes del informe académico

El DOCX original no se ha modificado. Este documento registra la decisión técnica para actualizarlo posteriormente.

1. Sustituir Spring Boot/Azure MySQL y Controllers por Firebase Authentication + Supabase PostgreSQL/API/RLS, Storage y funciones de servidor donde sean necesarias.
2. Actualizar MER: USUARIOS pasa a perfiles con UID Firebase textual. Eliminar contraseñas de tablas propias. Conservar entidades del dominio y añadir relaciones de conversaciones, participantes e imágenes.
3. Unificar numeración con la matriz final HU01–HU10: HU07 mensajería, HU08 perfil, HU09 cierre/eliminación, HU10 notificaciones. Corregir RF08 duplicado.
4. Reformular HU07: consultar información del objeto y de la estación mediante mensajería interna; recuperación presencial según protocolo. No coordinar entregas entre particulares ni atribuir confirmaciones oficiales a usuarios.
5. Actualizar diagramas de componentes, secuencia de registro/login, despliegue, tecnologías, costos y hoja de ruta de cinco sprints.
6. Distinguir diseño propuesto de implementación validada. La base mínima no acredita que Firebase, Supabase o notificaciones ya funcionen.

El cambio conserva los objetivos de negocio del informe; modifica su implementación tecnológica y precisa el alcance de seguridad del chat.
