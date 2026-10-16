# Sprint 6 — Coincidencias por publicación

Consulta bajo demanda, sin tabla de coincidencias ni tareas en segundo plano. No cierra reportes, no verifica propiedad y no envía notificaciones.

## Criterios

Origen: publicación propia ACTIVA del usuario autenticado. Candidatos: ACTIVA de otro autor, tipo opuesto, misma categoría y cualquier estación de la línea. Se admite una diferencia absoluta de hasta 5 días entre fechas del suceso, inclusive, en ambos sentidos. Son fechas declaradas y pueden ser aproximadas; no se usa la fecha de creación ni una ventana relativa a hoy. La distancia de estaciones solo ordena y nunca excluye.

Orden determinista: primero hallazgos con fecha igual o posterior a la pérdida, después hallazgos anteriores; dentro de cada grupo, menor diferencia de orden de estaciones primero, relevancia de título de origen contra título/descripción del candidato mediante búsqueda de texto español, menor diferencia de días y creación/ID descendentes. El texto solo ordena: su falta de coincidencia no excluye candidatos. No hay reconocimiento de imágenes, porcentaje de certeza ni inteligencia artificial. Máximo 20 resultados y total de candidatos mostrado; Buscar sigue disponible para explorar otros criterios.

RPC coincidencias_publicacion(uuid), SECURITY INVOKER, permiso solo authenticated, RLS vigente e identidad válida, exige origen propio activo. No devuelve teléfono, correo ni UID del candidato. Devuelve únicamente datos de publicaciones ya visibles mediante RLS. Migraciones: 202610150013_coincidencias.sql (versión inicial) y 202610150014_coincidencias_linea_completa.sql (toda la línea y ventana de 5 días). Aplicadas en Supabase. La migración 202610150015_coincidencias_fechas_aproximadas.sql agrega tolerancia simétrica y prioridad cronológica.

## Accesos

Reportes → Mis publicaciones: botón Ver coincidencias solo en reportes activos. Abre el detalle y desplaza a la sección. El detalle propio activo muestra Posibles coincidencias y Actualizar coincidencias. Las tarjetas abren el detalle compartido del otro reporte; allí sigue disponible Consultar para el chat existente. Al volver, se recargan origen y sugerencias. Editar recarga criterios; retirar o recuperar oculta sugerencias. La consulta no modifica Buscar, Inicio ni mapa.

Controles y textos en view_coincidencias.xml, strings_coincidencias.xml y botón oculto por defecto en item_resultado_busqueda.xml. MatchesViewModel cancela consultas obsoletas y comprueba generación/cuenta antes de mostrar respuestas.

## Validación y cierre del incremento

El usuario confirmó el funcionamiento con dos cuentas después de ampliar a toda la línea y admitir fechas aproximadas ±5 días. Solicita commit del logro de coincidencias completadas. El agente no compiló ni generó/instaló APK, ni ejecutó pruebas funcionales. La lista siguiente conserva escenarios para validación integral; no se afirma que todos hayan sido ejecutados.

1. Crear con dos cuentas un Perdí y un Encontré activos, misma categoría y hallazgo hasta 5 días antes o después de la pérdida, inclusive. Abrir Mis publicaciones → Ver coincidencias: debe aparecer el reporte de la otra cuenta y permitir abrirlo/consultar.
2. Repetir desde Encontré: debe sugerir Perdí. Verificar estaciones separadas por tres paradas y extremos de la línea: deben estar incluidos. Probar diferencia de 0 y 5 días (incluidos), 6 días (excluido) y hallazgo anterior a la pérdida hasta 5 días (incluido con advertencia). Los hallazgos anteriores deben aparecer después de los cronológicamente coherentes.
3. Cambiar categoría, tipo, autor o fecha para excluir candidatos. Reportes propios, retirados, borradores y recuperados no son sugerencias.
4. Probar sin resultados, sin conexión, reintento, retorno desde candidato y edición del origen. Recuperar/retirar origen oculta la sección.
5. Verificar claro/oscuro, letra grande y acceso por lector. La validación directa de permisos por API queda pendiente de las pruebas integrales.

Las tarjetas de coincidencias con hallazgo anterior a pérdida muestran «Revisar fechas: el hallazgo figura antes de la pérdida». Texto y aviso en XML; nunca se modifica la fecha de un reporte.
