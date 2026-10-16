# Sprint 5 — Ayuda y protocolos

Ayuda accesible desde Perfil → Ayuda y protocolos. Reutiliza el acordeón de LineaUno: AyudaAdapter y tarjetas item_ayuda_grupo.xml/item_ayuda_hijo.xml. activity_ayuda.xml conserva el estilo oscuro con retorno a Perfil; header_ayuda.xml reúne introducción y enlace web en la parte desplazable para dejar espacio a las respuestas. Las secciones desplegadas se conservan al recrear la pantalla.

Todo el contenido está en values/strings_ayuda.xml y sus arrays de títulos/cuerpos. Kotlin solo enlaza recursos, navegación, adaptador y expansión. Se usa MaterialCardView existente sin nuevas dependencias, permisos ni cambios de servidor. La ayuda funciona sin conexión; el enlace web requiere navegador e internet.

Contenido: cómo funciona, Perdí, Encontré, recuperación presencial, seguridad/privacidad, búsqueda/estaciones/mapa, edición/retirada, mensajería, cuenta/problemas frecuentes e información operativa del operador.

Se corrigieron las referencias antiguas a foto opcional, coincidencias automáticas y recuperación ya disponible. Se eliminaron el teléfono de ejemplo 01-123-4567, el horario sin fuente 08:00–20:00, la lista sin confirmar de estaciones receptoras y afirmaciones de inventario/custodia oficial. El enlace utiliza la web de estaciones ya configurada en el proyecto; no se afirma verificar horarios o disponibilidad. El contenido distingue orientación de la app del procedimiento que indique el personal de Línea 1.

El chat se describe como informativo con texto libre, bloqueo por conversación y reporte para revisión manual, sin promesa de atención inmediata. No garantiza evitar propuestas de entrega directa y no se presenta como canal oficial del operador.

## Comprobaciones manuales

1. Perfil → Ayuda y protocolos; desplegar y cerrar cada sección.
2. Comprobar texto y desplazamiento, también con letra grande y al girar pantalla.
3. Abrir Web de Línea 1 y regresar; Atrás o Volver a Perfil deben conservar la sesión y regresar al Perfil.
4. Sin conexión, comprobar que el contenido local sigue disponible; el sitio externo no se almacena en la app.

Validación funcional confirmada por el usuario; commit caf90bc. El agente no compiló, generó APK ni ejecutó pruebas. La accesibilidad del Sprint 5 continúa como siguiente incremento.
