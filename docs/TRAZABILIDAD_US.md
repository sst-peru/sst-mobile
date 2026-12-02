# Funcionalidades Android frente a las historias de usuario

Revisión del 7 de octubre de 2026. Fuente: [catálogo de US, sección 3.2](../../sst-report/README.md#32-user-stories), revisión `6e55ce6`. Código revisado: sst-mobile `811746c` más el selector de imágenes de esta sesión; sst-api `1b5e02e`.

> Actualización: la revisión del código móvil posterior a los cambios de permisos y UI
> se encuentra en [test/USER_STORIES.md](../test/USER_STORIES.md). Allí se actualiza, entre otras,
> la US43 (ahora implementada en el menú local y cubierta por una prueba unitaria).
> Las observaciones siguientes conservan el estado de la revisión previa indicada arriba.

## Cómo interpretar el resultado

- **Implementada:** existe una correspondencia concreta en el código con el comportamiento descrito. No significa aceptación formal ni verificación completa de Android y Web.
- **Parcial:** hay funcionalidad relacionada, pero falta al menos un criterio explícito.
- **No implementada:** falta el comportamiento principal solicitado.
- **Sin US directa:** no se encontró una historia que describa esa capacidad con suficiente precisión.

El informe exige, de forma transversal, escenarios positivos y de error reproducibles, aislamiento de empresa y evidencia vinculada a la versión. Esta revisión no certifica ese conjunto para todas las historias. En particular, las restricciones del backend descritas al final impiden declarar completo el control de permisos. No se revisó la implementación del cliente web. Una función Android parecida a una US marcada **Web** se presenta como equivalencia funcional, sin dar por cumplida esa US en su plataforma original.

## Acceso, cuentas y navegación

| Funcionalidad actual | US que corresponde | Resultado y diferencia concreta |
|---|---|---|
| Crear cuenta | **US01**, Registro de trabajador | **Parcial.** Pide ID de empresa, no RUC; después exige iniciar sesión, no deja al usuario autenticado. La interfaz omite el rol, pero el registro público del backend acepta `role` y no impone operario. |
| Iniciar sesión | **US02**, Inicio de sesión | **Parcial.** Autentica con usuario/contraseña y muestra un error genérico al fallar. Todos llegan al mismo inicio, sin pantalla inicial adaptada al rol. |
| Guardar sesión y renovar tokens | **US03** y **US70** | **Implementada.** DataStore conserva la sesión y el interceptor renueva y reintenta tras 401; una caída temporal de red no borra la sesión. Renovar el token requiere conectividad: la captura local puede continuar con la sesión guardada. Las dos US describen esencialmente la misma capacidad, no dos desarrollos distintos. |
| Cerrar sesión | **US42**, Cierre de sesión | **Implementada.** Descarta las credenciales locales y vuelve al acceso; conserva los reportes locales asociados a su propietario. No equivale a revocación remota de tokens. |
| Inicio y menú según rol | **US43**, Menú según mi rol | **No implementada.** El inicio lista todos los módulos para todos los roles. Ocultar tres botones del detalle de reportes no cumple la restricción del menú. |
| Consultar/editar mi perfil y comprobar la sesión | **Sin US directa** | No equivale a administrar usuarios, cambiar roles, consultar capacitaciones ni cerrar sesiones remotas. |
| Crear usuarios como supervisor o cambiarles el rol | **US04 / US41** | **No implementada en Android.** No existe pantalla de administración de usuarios ni endpoint de listado de usuarios en este backend. Ambas US están especificadas para Web. Las cuentas demo creadas por consola no implementan estas historias. |

Evidencia: [login](../app/src/main/java/pe/sst/app/feature/auth/LoginScreen.kt), [inicio, registro y perfil](../app/src/main/java/pe/sst/app/feature/workspace/SpecialScreens.kt), [sesión](../app/src/main/java/pe/sst/app/data/local/TokenStore.kt), [renovación](../app/src/main/java/pe/sst/app/data/remote/AuthInterceptor.kt), [registro del backend](../../sst-api/apps/accounts/serializers.py).

## Captura y consulta de reportes

| Funcionalidad actual | US que corresponde | Resultado y diferencia concreta |
|---|---|---|
| Asistente de tipo → categoría → foto/severidad | **US06**, Reporte rápido | **Parcial.** Existen los tres pasos y se acepta descripción vacía. Al guardar vuelve a la pantalla anterior; falta una confirmación explícita de guardado como pide el escenario. |
| Guardado local y envío al volver la red | **US07**, Reporte sin conexión | **Implementada.** Room guarda antes de enviar y WorkManager procesa la cola con conectividad. Requiere haber iniciado sesión. Los errores de validación quedan visibles para revisión. |
| Reintentar sin duplicar reportes | **US08**, Sincronización sin duplicados | **Implementada para el reintento normal.** El cliente conserva `client_uuid` y el servidor devuelve el registro existente. Hay una deficiencia de aislamiento en la consulta por UUID del backend que impide certificar la historia transversalmente. |
| Ver foto en el detalle | **US09**, Evidencia fotográfica | **Parcial.** La foto se visualiza, pero no se puede ampliar a pantalla completa. |
| Capturar coordenadas después de tomar una foto | **US10**, Geolocalización | **Parcial.** Solicita permiso y guarda la última ubicación disponible; admite enviar sin ella. El detalle no ofrece un mapa. Una ubicación reciente tampoco está garantizada por `lastLocation`. |
| Conservar fecha al sincronizar más tarde | **US11**, Fecha real de ocurrencia | **Implementada para el escenario de fechas.** Al guardar localmente registra `occurred_at`; el servidor conserva además `created_at`. El MTTR actual usa `created_at`, por lo que no mide la demora previa a la sincronización. |
| Operario consulta sus reportes y estados | **US13**, Consulta de mis reportes | **Implementada.** El listado del servidor filtra por reportante para operarios; gestión ve la empresa. |
| Categorías filtradas por acto/condición | **US47**, Categorías según tipo | **Implementada en los formularios de creación.** El rápido y el largo filtran por tipo; al cambiarlo se limpia la categoría elegida. El editor genérico posterior no aplica ese filtro dependiente. |
| Cantidad y listado de reportes pendientes | **US48**, Estado de envío | **Parcial.** Muestra el total pendiente y el error por reporte. Los locales subidos se ocultan y no conservan una fila con estado explícito «enviado» ni vínculo al registro remoto; la lista remota se actualiza por separado. |
| Negar/revocar ubicación | **US112**, Ubicación opcional | **Parcial.** Negar el permiso en un reporte nuevo permite enviarlo sin coordenadas. Si ya se habían capturado coordenadas y se toma otra foto tras revocar el permiso, el callback no las limpia. No se ha verificado todo el escenario de revocación. |
| Elegir una imagen existente y verla antes de enviar | **Sin US Android adicional directa** | Facilita adjuntar evidencia a US06/US09. US44–US46 están marcadas Web y exigen detalles adicionales: nombre/peso, ampliación o quitar la imagen. Agregar un selector no completa esas historias. La imagen se copia al almacenamiento privado para mantenerla disponible durante la sincronización. |
| Formulario largo | **US38 / US39**, como variante del experimento | Es la variante alternativa del mismo reporte. No constituye por sí sola una US independiente. |
| Editar/eliminar un reporte; administrar categorías | **Sin US directa** | El catálogo no contiene una US específica que acepte estas operaciones genéricas. Editar o borrar tampoco equivale a cerrar ni descartar un hallazgo. |

Evidencia: [asistente](../app/src/main/java/pe/sst/app/feature/reports/QuickReportForm.kt), [formulario largo](../app/src/main/java/pe/sst/app/feature/reports/LongReportForm.kt), [estado y guardado](../app/src/main/java/pe/sst/app/feature/reports/NewReportViewModel.kt), [foto y ubicación](../app/src/main/java/pe/sst/app/feature/reports/PhotoPicker.kt), [cola y subida](../app/src/main/java/pe/sst/app/data/repository/ReportRepository.kt), [listado/detalle](../app/src/main/java/pe/sst/app/feature/workspace/ResourceScreens.kt).

## Gestión de hallazgos

| Funcionalidad actual | US que corresponde | Resultado y diferencia concreta |
|---|---|---|
| Bandeja por empresa y filtros de estado/tipo/área | **US14 / US50** | **Implementada.** El servidor filtra y devuelve el total; la interfaz muestra el resultado paginado. Son historias relacionadas de una misma bandeja. |
| Asignar responsable | **US15** | **Parcial.** Admite ID de responsable; un abierto pasa a en proceso. Registra autor y fecha, pero la bitácora no guarda estructuradamente a quién se asignó: el responsable actual puede consultarse, no el historial completo de destinatarios. |
| Cerrar con acción correctiva | **US16** | **Implementada en la acción «Cerrar», con restricción incompleta.** Esa acción exige texto, guarda fecha, calcula resolución y registra la acción. «Cambiar estado» o la edición genérica permiten cerrar sin esa nota; no hay garantía global de cierre documentado. |
| Restringir el cierre al personal de gestión | **US17** | **Parcial.** La acción de cierre rechaza al operario y se oculta su botón. La edición general del backend permite modificar `status` sin la misma restricción; tampoco impide que un gestor cierre su propio reporte. |
| Historial en el detalle | **US18** | **Parcial.** Muestra asignaciones, cambios de estado y cierres con autor/fecha. No registra la creación como evento ni todas las ediciones y eliminaciones; la asignación no conserva el destinatario en cada evento. |
| Descartar mediante «Cambiar estado» | **US49**, marcada **Web** | **Equivalencia funcional en Android.** Cambia a descartado, deja bitácora y deja de contarse abierto. No acredita la implementación Web. |

Evidencia: [acciones Android](../app/src/main/java/pe/sst/app/feature/workspace/ResourceScreens.kt), [acciones y alcance del backend](../../sst-api/apps/reports/views.py), [campos editables](../../sst-api/apps/reports/serializers.py), [registro de acciones](../../sst-api/apps/reports/models.py).

## IPERC, EPP e inspecciones

| Funcionalidad actual | US que corresponde | Resultado y diferencia concreta |
|---|---|---|
| Consultar peligros, riesgo y controles de una matriz | **US19** | **Implementada.** El detalle de la matriz incluye sus entradas y el de cada entrada muestra riesgo/controles. |
| Relacionar una entrada con un reporte de origen | **US22** | **Parcial.** Se guarda y muestra el ID, pero no existe enlace para abrir el reporte desde ese detalle. |
| Confirmar recepción de EPP | **US25** | **Parcial.** Guarda `acknowledged=true`; falta fecha propia de conformidad. La fecha de entrega no reemplaza ese dato. |
| Identificar EPP vencido | **US26** | **Implementada.** El backend calcula `is_expired` y el listado destaca «Fuera de plazo»; el detalle muestra el vencimiento. |
| Completar inspección con checklist | **US28** | **Implementada para el recorrido de la app.** Exige responder los puntos, admite hallazgos y guarda estado realizada, fecha y ejecutor. El backend por sí solo no valida la integridad del checklist. |
| Identificar inspecciones atrasadas | **US29** | **Parcial.** `is_overdue` produce la advertencia «Fuera de plazo». No cambia automáticamente `status` a `VENCIDA`; el filtro por ese estado puede omitir inspecciones pendientes atrasadas. |

Las siguientes capacidades coinciden con funcionalidades de historias cuya plataforma original es **Web**. Se implementaron también en el móvil, pero eso no permite contarlas como aceptación de la versión Web:

| Capacidad Android adicional | US Web equivalente | Alcance real |
|---|---|---|
| Crear/editar áreas | **US05** | Registra nombre y descripción; quedan disponibles en selectores. |
| Crear/editar peligros IPERC | **US20** | Calcula probabilidad × consecuencia y nivel de riesgo. |
| Crear matriz con versión siguiente | **US21** | El backend asigna máximo + 1 por empresa y conserva las anteriores. |
| Consultar entradas por matriz | **US52** | **Parcial:** filtro por matriz y acceso al estado de la matriz; falta la vista conjunta con aviso de versión histórica que describe la US. |
| Cambiar estado de matriz a vigente | **US53** | **Parcial:** no pasa automáticamente la anterior a histórica, no garantiza una única vigente y no bloquea editar históricas. |
| Eliminar entrada IPERC | **US54** | **Parcial:** puede eliminarla, pero no existe un mecanismo de copia/versionado de entradas que garantice la conservación histórica del peligro. |
| Crear artículos EPP | **US23** | Admite nombre y vida útil y los ofrece para entregas. |
| Registrar entregas | **US24** | El backend calcula el vencimiento a partir de la vida útil. |
| Consultar stock y vida útil | **US55** | **Parcial:** existen ambos campos, pero no muestra la cantidad acumulada de entregas por artículo. Registrar entregas tampoco descuenta stock automáticamente. |
| Crear programaciones de inspección | **US27** | Área, frecuencia y checklist; pueden generar ocurrencias. |
| Generar siguiente inspección | **US56** | Calcula la fecha desde la última ocurrencia o desde hoy, según frecuencia. |
| Indicadores de inspección por área | **US57** | **Parcial:** muestra programadas y realizadas por área; falta el porcentaje por cada área. El porcentaje global sí existe. |

Evidencia: [catálogo de campos](../app/src/main/java/pe/sst/app/feature/workspace/ResourceCatalog.kt), [detalle recursivo](../app/src/main/java/pe/sst/app/feature/workspace/Components.kt), [checklist Android](../app/src/main/java/pe/sst/app/feature/workspace/SpecialScreens.kt), [IPERC](../../sst-api/apps/iperc/models.py), [versiones](../../sst-api/apps/iperc/views.py), [entregas](../../sst-api/apps/epp/models.py), [inspecciones](../../sst-api/apps/inspections/views.py).

## Indicadores, experimento y calidad de uso

| Funcionalidad actual | US que corresponde | Resultado y diferencia concreta |
|---|---|---|
| MTTR total y por severidad, con periodo | **US35 / US61** | **Implementada.** Muestra promedio de recepción en servidor a cierre y cantidad de cerrados. No mide desde `occurred_at`. |
| Cumplimiento de inspecciones total y detalle por área | **US36** | **Implementada para su criterio explícito.** Devuelve total y detalle por área. El porcentaje es realizadas/programadas; no representa exclusivamente inspecciones realizadas a tiempo. |
| Resumen por estado, tipo, severidad, área y críticos abiertos | **US63** | **Implementada.** Los paneles muestran esos valores del backend. |
| Asignación persistida de formulario | **US38** | **Implementada.** Se persiste una asignación por experimento/usuario. |
| Guardar variante usada en cada reporte | **US39** | **Implementada.** Se conserva `form_variant` desde la cola hasta el servidor. |
| Usar la variante guardada sin conexión | **US64** | **Implementada cuando ya se obtuvo y guardó la asignación.** Si nunca se pudo consultar, la app usa rápido por defecto, sin conocer una eventual asignación remota diferente. |
| Ver resultados comparativos del experimento | **US40**, marcada **Web** | **Equivalencia parcial en Android.** Hay usuarios, reportes, promedio y diferencia. El backend cuenta asignaciones de todas las empresas, pero filtra reportes por empresa; puede distorsionar promedios. No se acredita aceptación de la US. |
| Tema Material compartido | **US65** | **Implementada en estructura.** Tema y componentes comunes; falta revisión visual exhaustiva de todos los estados para aceptación formal. |
| Menú permanente durante desplazamiento | **US66** | **No implementada.** Hay barra superior y regreso; no hay menú permanente para cambiar entre secciones. |
| Mensajes de error y validaciones | **US68** | **Parcial.** Traduce errores comunes y desglosa campos, pero algunos nombres del servidor aparecen como claves inglesas, sin etiqueta localizada. |
| Reintentar una consulta fallida | **US69** | **Parcial.** Inicio, listas, detalles y paneles ofrecen reintento. El fallo de catálogos en nuevo reporte solo muestra el error; no ofrece reintento allí. |
| Accesibilidad con lector de pantalla | **US127** | **No verificada.** Hay etiquetas y descripciones en controles, pero no se probó el recorrido completo con TalkBack. No basta usar Compose para aceptar esta US. |
| Modo de alto contraste | **US128** | **No implementada.** El modo oscuro del sistema no es el modo de alto contraste solicitado. |
| Crear/editar/eliminar experimentos y comprobar sesión | **Sin US directa adicional** | Apoyan capacidades existentes, pero no se inventa una US de administración ni se equipara comprobar token con verificar identidad. |

Evidencia: [indicadores y resultados Android](../app/src/main/java/pe/sst/app/feature/workspace/SpecialScreens.kt), [errores](../app/src/main/java/pe/sst/app/data/remote/ApiErrors.kt), [tema](../app/src/main/java/pe/sst/app/ui/theme/Theme.kt), [métricas del backend](../../sst-api/apps/reports/views.py), [experimentos](../../sst-api/apps/experiments/views.py).

## Historias sin una funcionalidad equivalente en esta app

- **US12, US44–US46, US51, US67:** recorridos específicos de Web; no se acreditan con pantallas Android. La ampliación de foto o enlace al mapa tampoco existen en este móvil.
- **US30–US34, US58–US60, US121–US122:** comité, miembros, actas, quórum, acuerdos, convocatoria y elecciones. Tener un rol `COMITE` no implementa la gestión del comité.
- **US37, US62, US123–US124:** exportación de evidencia/tablero y comparación de periodos. Mostrar indicadores o cambiar el periodo no equivale a exportar ni comparar automáticamente.
- **US71–US78:** accidentes, incidentes, investigación y enfermedades. Un reporte de acto/condición insegura no implementa esos registros especializados.
- **US79–US84:** capacitación, inducción y simulacros. Editar el perfil no implementa «mis capacitaciones».
- **US85–US88:** mapas de riesgos, señalización y QR. GPS y catálogo de áreas no equivalen a estas historias.
- **US89–US92:** política, reglamento, plan anual y documentos versionados. Versionar IPERC no implementa un gestor de documentos.
- **US93–US95:** monitoreo de agentes ocupacionales. Programar inspecciones no implementa mediciones ni límites permisibles.
- **US96–US99:** contratistas y permisos de trabajo. Asociar usuarios a empresas no implementa una relación contratista–empresa principal.
- **US100–US105:** notificaciones y preferencias. WorkManager sincroniza reportes; no es un servicio de avisos al usuario.
- **US106–US110:** alta/configuración de empresa, suscripción, exportación completa y continuidad del servicio. La empresa demo creada por consola no acredita estas historias.
- **US111, US113–US116:** consentimiento informado, auditoría de accesos, cierre remoto, retención y anonimato. La bitácora del reporte y el cierre local de sesión no cumplen esas capacidades.
- **US117–US120:** dictado, firma manuscrita EPP, fotos por ítem de inspección y generar un hallazgo vinculado a una inspección. La foto de un reporte y el booleano de conformidad no cumplen esos criterios.
- **US125–US126:** aviso dentro del panel del experimento e intervalo de confianza. Nombrar una empresa «DEMO» y mostrar promedios no implementa esos dos criterios.

## Limitaciones transversales observadas

1. El registro público acepta `role`; no fuerza operario ni verifica pertenencia a una empresa por invitación/aprobación.
2. La edición general de reportes admite `status`, `assigned_to` y `closure_note` sin pasar por los controles y bitácoras de las acciones de gestión.
3. Varias escrituras de recursos relacionados aceptan IDs sin validar explícitamente que pertenezcan a la empresa del usuario. Los filtros de listado no garantizan el aislamiento de todas las escrituras.
4. La recuperación por `client_uuid` en creación de reportes no restringe empresa/reportante antes de devolver un existente.
5. Los experimentos son globales y sus resultados mezclan denominadores de usuarios con reportes filtrados por empresa.

Estos hallazgos se documentan para evitar declarar US plenamente aceptadas a partir de la mera presencia de pantallas. Esta tarea no cambió las reglas de negocio ni los permisos del backend.

## Evidencia de la sesión

- Se crearon y autenticaron dos cuentas demo de la misma empresa con roles operario/supervisor.
- Compilación `:app:assembleDebug` y análisis `:app:lintDebug`: correctos.
- Suite existente `apps/reports/tests/test_reports.py`: **8 pruebas correctas**. Cubre creación mínima, reintento sin duplicados, consulta propia, rechazo de la acción de cierre a operario, cierre/MTTR, asignación, variante estable y conservación de fecha. No cubre todas las vías alternativas de edición ni las 128 US.
- Se añadió una imagen sintética de ejemplo al emulador y un selector para adjuntarla desde el formulario. Véase [uso de la demo](demo/README.md).
