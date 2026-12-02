# Historias de usuario cubiertas por SST Mobile

Fuente: [informe, sección 3.2 — User Stories](../../personal-projects/sst-report/README.md#32-user-stories),
revisión `569f121`, consultada el 7 de octubre de 2026. El repositorio encontrado es
`~/Desktop/personal-projects/sst-report` (con **personal-projects**, en plural).

Esta revisión contrasta las historias con el código Android actual, incluidos los cambios
locales de permisos, validación y diseño. **Implementada en el cliente** significa que existe
el comportamiento en el código móvil; no implica que se hayan ejecutado todos los escenarios
contra el servidor ni que también esté cumplida la versión Web. No se modificó el informe original.

## Historias implementadas en el cliente

| Historia del informe | Qué implementa la app | Evidencia y alcance |
| --- | --- | --- |
| **US02 — Inicio de sesión** | Usuario y contraseña, error de credenciales e inicio adaptado al rol. | `LoginScreen`, `AuthRepository`, `HomeScreen`; autenticación final a cargo del API. |
| **US03 / US70 — Sesión persistente / renovación** | Conserva credenciales y renueva automáticamente el token ante un 401. | `TokenStore`, `AuthInterceptor`; renovar exige conexión. |
| **US07 — Reporte sin conexión** | Guarda primero en Room; muestra pendientes y programa el envío al recuperar conexión. | `ReportRepository`, `ReportSyncWorker`, `ResourceListScreen`; requiere una sesión con rol verificado previamente. |
| **US11 — Fecha real de ocurrencia** | Guarda `occurred_at` al capturar el reporte y conserva ese valor en los reintentos. | `NewReportViewModel`, `PendingReport`, `ReportRepository`; la fecha de recepción la registra el servidor. |
| **US14 / US50 — Bandeja y filtros** | Consulta hallazgos, aplica filtros de estado, tipo y área y muestra el total paginado. | `ResourceListScreen`, `ResourceCatalog`; el alcance por empresa depende del API. |
| **US17 — Separación de responsabilidades** | Impide al operario cerrar un hallazgo o editarlo por la vía genérica. | `AccessPolicy`, `ResourceDetailScreen`, `WorkspaceRepository`; cumple localmente el escenario explícito de operario intentando cerrar. |
| **US19 — Consulta de la matriz en campo** | Permite consultar matrices y entradas IPERC con peligros, riesgo y controles. | `ResourceCatalog`, `ResourceDetailScreen`, `RecordDetails`. |
| **US26 — Alerta de EPP vencido** | Destaca entregas fuera de plazo y muestra su vencimiento. | `ResourceListScreen`; usa `is_expired` calculado por el servidor. |
| **US28 — Ejecución con checklist** | Exige responder todos los puntos antes de enviar hallazgos y completar la inspección. | `CompleteInspectionScreen`; disponible para roles de gestión. Fecha y ejecutor se registran en el API. |
| **US35 / US61 — MTTR total y por severidad** | Consulta el periodo y presenta los valores del indicador. | `MetricsScreen`; cálculos a cargo del servidor. |
| **US36 — Cumplimiento de inspecciones** | Presenta el total y el detalle por área devuelto por el API. | `MetricsScreen`, `RemotePanel`. |
| **US39 — Variante usada en el reporte** | Conserva y envía `form_variant` con el reporte local. | `NewReportViewModel`, `PendingReport`, `ReportRepository`. |
| **US42 — Cierre de sesión** | Borra credenciales y vuelve al acceso; conserva pendientes asociados a su dueño. | `AuthRepository.logout`, `TokenStore.clear`, `SstApp`. |
| **US43 — Menú según mi rol** | El operario ve reportar, reportes, EPP y consultas; no ve programaciones, administración de catálogos, experimentos ni indicadores. | `AccessPolicy.showInHome`, `HomeScreen`; nueva prueba unitaria indicada abajo. |
| **US47 — Categorías según el tipo de hallazgo** | Filtra categorías por acto/condición y limpia la selección al cambiar de tipo. | `QuickReportForm`, `LongReportForm`, `NewReportViewModel`, `FormEditor`; también valida la correspondencia antes de guardar. |
| **US63 — Resumen de hallazgos** | Muestra el resumen por dimensiones recibido del servidor. | `MetricsScreen`, endpoint `metrics/reports-summary/`. |
| **US64 — Variante disponible sin conexión** | Usa la variante almacenada cuando no hay señal. | `AuthRepository.currentVariant`, `TokenStore`; si nunca se obtuvo una asignación, usa rápido por defecto. |

## Historias con cobertura parcial o dependiente de verificación adicional

| Historia | Lo que existe y lo que falta |
| --- | --- |
| **US01 — Registro de trabajador** | El cliente fuerza rol operario, pero solicita ID de empresa en lugar de RUC y no inicia sesión automáticamente. |
| **US06 — Reporte rápido** | Hay tres pasos y descripción opcional; falta una confirmación explícita de guardado antes de volver a la pantalla anterior. |
| **US08 — Sincronización sin duplicados** | El cliente reutiliza `client_uuid`; confirmar que el servidor devuelve el mismo registro requiere una prueba de integración. |
| **US09 — Evidencia fotográfica** | Permite adjuntar y mostrar una foto; falta ampliarla a pantalla completa. |
| **US10 — Geolocalización** | Captura coordenadas opcionales, pero falta mostrarlas en un mapa. |
| **US13 — Consulta de mis reportes** | Tiene listado y estados; que solo devuelva reportes propios depende del filtrado del backend. |
| **US15 / US18 — Asignación y bitácora** | Envía la asignación y muestra el historial recibido. La integridad del historial de destinatarios y eventos depende del API. |
| **US16 — Cierre con acción correctiva** | La acción Cerrar exige nota; la acción Cambiar estado aún puede seleccionar CERRADO sin exigirla. |
| **US22 — Origen de una entrada IPERC** | Muestra el ID del reporte de origen, pero no permite abrirlo directamente desde la entrada. |
| **US25 — Conformidad del trabajador** | Comprueba que la entrega pertenezca al usuario y marca conformidad; falta una fecha propia de confirmación. |
| **US29 — Inspecciones vencidas** | Muestra Fuera de plazo usando `is_overdue`; no garantiza un cambio automático de estado a VENCIDA. |
| **US38 — Asignación estable de variante** | Consulta y conserva la asignación; la estabilidad entre consultas depende del experimento en el backend. |
| **US48 — Estado de envío** | Muestra cantidad, pendientes y errores; falta conservar una fila local explícita de enviado con enlace al registro remoto. |
| **US65 — Identidad visual consistente** | Tema Material 3, tipografía y componentes compartidos; pendiente aceptación visual en todos los estados. |
| **US66 — Navegación siempre accesible** | El inicio tiene barra inferior fija y las pantallas tienen barra superior; falta navegación global entre módulos en todos los listados. |
| **US68 — Errores comprensibles** | Validaciones locales en español junto a los campos; algunos errores del servidor aún exponen claves sin traducir. |
| **US69 — Reintento ante fallo de red** | Varias pantallas ofrecen reintento; los catálogos del formulario de reporte todavía no tienen ese botón. |
| **US112 — Ubicación opcional y revocable** | Un reporte nuevo admite denegar ubicación; falta limpiar coordenadas anteriores al revocar el permiso y tomar otra foto. |

Las funciones especificadas exclusivamente para **Web** no se contabilizan como historias
cumplidas de esa plataforma por existir una operación similar en Android. No se encontraron
módulos móviles completos de comité/actas, accidentes, capacitaciones, mapas de riesgos,
documentos, monitoreo ocupacional, contratistas, notificaciones, suscripciones ni exportaciones.
TalkBack (**US127**) no se verificó y el modo explícito de alto contraste (**US128**) no existe.
La [trazabilidad previa](../docs/TRAZABILIDAD_US.md) conserva el desglose amplio y las
observaciones históricas del backend, que no se volvieron a auditar en esta tarea.

## Nueva prueba unitaria vinculada a US43

**Archivo:** [unit/US43RoleMenuTest.kt](unit/US43RoleMenuTest.kt).

Criterio del informe: dado un operario, el menú muestra únicamente reportar, mis reportes,
mis EPP y consultas, sin opciones de gestión.

La prueba usa el `ResourceCatalog` real y la misma política `showInHome` que consume
`HomeScreen`. Comprueba el conjunto exacto de módulos visibles, la disponibilidad de
Reportar un peligro y la ausencia de Indicadores del equipo. No simula una política
alternativa ni requiere Android, emulador o backend. Su alcance es la regla del menú;
no comprueba su renderizado ni el aislamiento de datos del servidor.

Desde cualquier carpeta, usando la variable `SST_GRADLE` ya configurada:

```sh
"$SST_GRADLE" -p /Users/diegomora/Desktop/sst-mobile \
  :app:testDebugUnitTest --tests 'pe.sst.app.requested.unit.US43RoleMenuTest'
```
