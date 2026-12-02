package pe.sst.app.feature.workspace

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import pe.sst.app.domain.AccessPolicy

/** Editable contracts mirrored from sst-api serializers; computed fields never enter writes. */
enum class InputType { TEXT, LONG_TEXT, INTEGER, DECIMAL, BOOLEAN, DATE, DATETIME, LINES, PASSWORD, MULTI }
data class Field(
    val key: String,
    val label: String,
    val type: InputType = InputType.TEXT,
    val required: Boolean = false,
    val initial: String = "",
    val choices: List<Pair<String, String>> = emptyList(),
    val relation: String? = null,
    val nullable: Boolean = false,
    val min: Int? = null,
    val max: Int? = null,
    val help: String? = null,
    val decimals: Int = 6,
)

/**
 * A POST to `{detail}{name}/`. Fields can depend on the record (a work permit's own conditions)
 * and [body] turns the form into the request the server expects.
 */
data class ResourceAction(
    val name: String,
    val label: String,
    val visible: (JsonObject, AccessPolicy) -> Boolean,
    val fields: (JsonObject) -> List<Field> = { emptyList() },
    val confirm: String = "",
    val done: String = "Cambios guardados.",
    val body: (JsonObject, JsonObject) -> JsonObject = { _, form -> form },
)

/** A read-only GET to `{detail}{name}/`, shown on its own screen. */
data class ResourceView(val name: String, val label: String, val visible: (JsonObject, AccessPolicy) -> Boolean = { _, _ -> true })

data class Resource(
    val key: String,
    val title: String,
    val description: String,
    val path: String,
    val fields: List<Field>,
    val titleField: String = "name",
    val filters: List<Field> = emptyList(),
    val searchable: Boolean = false,
    val group: String = "",
    val summary: List<String> = listOf("description", "area_name", "risk_level", "due_date", "expires_at", "stock", "frequency"),
    /** Endpoints without PUT (inductions, document versions, users) are edited with PATCH. */
    val partialUpdate: Boolean = false,
    val editableWhen: (JsonObject) -> Boolean = { true },
    val actions: List<ResourceAction> = emptyList(),
    val views: List<ResourceView> = emptyList(),
    private val heading: ((JsonObject) -> String)? = null,
) {
    fun id(row: JsonObject): String = row.text(if (key == "experiments") "key" else "id")
    fun detail(id: String) = "$path${android.net.Uri.encode(id)}/"
    fun title(row: JsonObject): String = heading?.invoke(row)?.takeIf { it.isNotBlank() }
        ?: row.text(titleField).ifBlank { "$title #${row.text("id")}" }
}

fun choices(vararg values: String) = values.map { it to it.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase) }
private val kinds = listOf("ACTO" to "Acto inseguro", "CONDICION" to "Condición insegura")
private val severities = choices("BAJA", "MEDIA", "ALTA", "CRITICA")
val reportStatuses = choices("ABIERTO", "EN_PROCESO", "CERRADO", "DESCARTADO")
private val months = listOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto",
    "Septiembre", "Octubre", "Noviembre", "Diciembre").mapIndexed { index, name -> (index + 1).toString() to name }
private val accidentKinds = listOf("ACCIDENTE" to "Accidente de trabajo", "INCIDENTE_PELIGROSO" to "Incidente peligroso")
private val accidentSeverities = choices("LEVE", "INCAPACITANTE", "MORTAL")
private val controlKinds = listOf("ELIMINACION" to "Eliminación del peligro", "SUSTITUCION" to "Sustitución",
    "INGENIERIA" to "Control de ingeniería", "ADMINISTRATIVO" to "Control administrativo o señalización", "EPP" to "Equipo de protección personal")
private val measureStatuses = choices("PENDIENTE", "EN_PROCESO", "IMPLEMENTADA", "VERIFICADA")
private val drillKinds = listOf("SISMO" to "Sismo", "INCENDIO" to "Incendio", "DERRAME" to "Derrame de sustancias peligrosas",
    "PRIMEROS_AUXILIOS" to "Primeros auxilios", "EVACUACION" to "Evacuación general", "OTRO" to "Otro")
private val signKinds = listOf("PROHIBICION" to "Prohibición", "OBLIGACION" to "Obligación", "ADVERTENCIA" to "Advertencia",
    "EVACUACION" to "Evacuación y emergencia", "CONTRA_INCENDIO" to "Equipos contra incendio")
private val signStatuses = listOf("BUENO" to "En buen estado", "DETERIORADA" to "Deteriorada", "FALTANTE" to "Falta instalar")
private val documentKinds = listOf("POLITICA" to "Política de SST", "RISST" to "Reglamento Interno de SST",
    "PROCEDIMIENTO" to "Procedimiento", "PROGRAMA" to "Programa", "OTRO" to "Otro documento")
private val agentTypes = listOf("FISICO" to "Físico", "QUIMICO" to "Químico", "BIOLOGICO" to "Biológico",
    "ERGONOMICO" to "Disergonómico", "PSICOSOCIAL" to "Psicosocial")
private val workTypes = listOf("ALTURA" to "Trabajo en altura", "CALIENTE" to "Trabajo en caliente",
    "ESPACIO_CONFINADO" to "Espacio confinado", "ELECTRICO" to "Trabajo eléctrico", "EXCAVACION" to "Excavación", "IZAJE" to "Izaje de cargas")
private val contractorDocKinds = listOf("SCTR" to "SCTR", "PLAN_SST" to "Plan de SST de la contratista", "IPERC" to "Matriz IPERC de la contratista",
    "EXAMENES" to "Exámenes médicos ocupacionales", "CAPACITACION" to "Constancia de inducción y capacitación", "OTRO" to "Otro")
// ADMIN is left out on purpose: administrator accounts are created from the web panel.
private val userRoles = listOf("OPERARIO" to "Operario", "SUPERVISOR" to "Supervisor de SST", "COMITE" to "Miembro del comité de SST")
private fun area(required: Boolean = false) = Field("area", "Área", InputType.INTEGER, required, relation = "areas", nullable = !required)
private fun person(key: String, label: String, required: Boolean = false) =
    Field(key, label, InputType.INTEGER, required, relation = "users", nullable = !required)
private fun related(key: String, label: String, relation: String, required: Boolean = false) =
    Field(key, label, InputType.INTEGER, required, relation = relation, nullable = !required)
private fun active() = Field("is_active", "Activo", InputType.BOOLEAN, initial = "true")
private fun status(options: List<Pair<String, String>>, initial: String = "") = Field("status", "Estado", initial = initial, choices = options)
private fun date(key: String, label: String, required: Boolean = false) = Field(key, label, InputType.DATE, required, nullable = !required)
private fun yes(key: String, label: String) = Field(key, label, choices = listOf("true" to label))
private fun manager(vararg statuses: String): (JsonObject, AccessPolicy) -> Boolean =
    { row, access -> access.isManager && (statuses.isEmpty() || row.text("status") in statuses) }
private fun fullName(row: JsonObject) = listOf(row.text("first_name"), row.text("last_name")).filter { it.isNotBlank() }
    .joinToString(" ").ifBlank { row.text("username") }

object Groups {
    const val FINDINGS = "Hallazgos y accidentes"
    const val RISKS = "Riesgos y agentes"
    const val EPP = "Equipos de protección"
    const val INSPECTIONS = "Inspecciones"
    const val TRAINING = "Capacitación y simulacros"
    const val DOCUMENTS = "Documentos y plan anual"
    const val COMMITTEE = "Comité de SST"
    const val CONTRACTORS = "Contratistas y permisos"
    const val SETTINGS = "Configuración"
    val ordered = listOf(FINDINGS, RISKS, EPP, INSPECTIONS, TRAINING, DOCUMENTS, COMMITTEE, CONTRACTORS, SETTINGS)
}

object ResourceCatalog {
    val all = listOf(
        Resource("reports", "Reportes", "Hallazgos, responsables y acciones correctivas", "reports/", listOf(
            Field("kind", "Tipo", required = true, initial = "CONDICION", choices = kinds),
            area(), Field("category", "Categoría", InputType.INTEGER, relation = "categories", nullable = true),
            Field("description", "Descripción", InputType.LONG_TEXT),
            Field("severity", "Severidad", initial = "MEDIA", choices = severities),
            Field("occurred_at", "Fecha del hallazgo", InputType.DATETIME),
            Field("latitude", "Latitud", InputType.DECIMAL, nullable = true),
            Field("longitude", "Longitud", InputType.DECIMAL, nullable = true),
        ), filters = listOf(status(reportStatuses), Field("kind", "Tipo", choices = kinds), Field("severity", "Severidad", choices = severities), area()),
            searchable = true, group = Groups.FINDINGS,
            heading = { "Reporte #${it.text("id")} · ${displayValue(it["kind"])}" },
            actions = listOf(
                ResourceAction("assign", "Asignar", manager(), { listOf(person("assigned_to", "Responsable", true), Field("note", "Comentario", InputType.LONG_TEXT)) }),
                ResourceAction("close", "Cerrar", manager(), { listOf(Field("closure_note", "Acción correctiva aplicada", InputType.LONG_TEXT, true)) }),
                ResourceAction("change-status", "Cambiar estado", manager(), { listOf(Field("status", "Estado", required = true, choices = reportStatuses), Field("note", "Comentario", InputType.LONG_TEXT)) }),
            )),
        Resource("accidents", "Accidentes e incidentes", "Registro, investigación y aviso al MTPE", "accidents/", listOf(
            Field("kind", "Tipo", required = true, initial = "ACCIDENTE", choices = accidentKinds),
            Field("severity", "Gravedad", initial = "LEVE", choices = accidentSeverities),
            Field("occurred_at", "Fecha y hora del hecho", InputType.DATETIME, true),
            area(), Field("place", "Lugar exacto", max = 200),
            Field("description", "Descripción del hecho", InputType.LONG_TEXT, true),
            Field("injury_description", "Lesión o daño", InputType.LONG_TEXT),
            Field("immediate_actions", "Acciones inmediatas", InputType.LONG_TEXT),
            person("injured_person", "Trabajador accidentado"),
            Field("injured_name", "Nombre del accidentado", max = 150, help = "Si no tiene cuenta en el sistema."),
            Field("injured_dni", "DNI del accidentado", max = 8),
            Field("lost_days", "Días perdidos", InputType.INTEGER, initial = "0", min = 0),
            related("origin_report", "Hallazgo previo relacionado", "reports"),
        ), filters = listOf(Field("kind", "Tipo", choices = accidentKinds), Field("severity", "Gravedad", choices = accidentSeverities),
            status(choices("REGISTRADO", "EN_INVESTIGACION", "CERRADO")), area()),
            searchable = true, group = Groups.FINDINGS, summary = listOf("place", "area_name", "occurred_at", "injured_label"),
            heading = { "N° ${it.text("number")} · ${it.text("kind_display").ifBlank { displayValue(it["kind"]) }}" },
            actions = listOf(
                ResourceAction("investigate", "Registrar investigación", { row, access -> access.isManager && row["investigation"].isMissing() }, {
                    listOf(Field("method", "Metodología", initial = "CINCO_POR_QUE", choices = listOf("ARBOL_DE_CAUSAS" to "Árbol de causas",
                        "CINCO_POR_QUE" to "Cinco por qué", "ISHIKAWA" to "Diagrama de Ishikawa", "OTRA" to "Otra")),
                        Field("immediate_causes", "Causas inmediatas", InputType.LONG_TEXT),
                        Field("basic_causes", "Causas básicas", InputType.LONG_TEXT),
                        Field("management_causes", "Causas de gestión", InputType.LONG_TEXT),
                        Field("root_cause", "Causa raíz", InputType.LONG_TEXT, true),
                        Field("conclusions", "Conclusiones", InputType.LONG_TEXT),
                        Field("participants", "Participantes", max = 255),
                        Field("performed_at", "Fecha de la investigación", InputType.DATETIME, help = "Vacío para usar la fecha actual."))
                }, done = "Investigación registrada."),
                ResourceAction("notify-mtpe", "Registrar aviso al MTPE", { row, access ->
                    access.isManager && row.text("requires_immediate_notice") == "true" && row["mtpe_notified_at"].isMissing()
                }, { listOf(Field("notified_at", "Fecha del aviso", InputType.DATETIME, help = "Vacío para usar la fecha actual."),
                    Field("notice_code", "Cargo o constancia", max = 80)) }, done = "Aviso al MTPE registrado."),
                ResourceAction("close", "Cerrar expediente", { row, access ->
                    access.isManager && row.text("status") != "CERRADO" && !row["investigation"].isMissing()
                }, confirm = "Se cerrará el expediente. Requiere la investigación y todas las medidas correctivas verificadas.", done = "Expediente cerrado."),
            )),
        Resource("measures", "Medidas correctivas", "Acciones de los accidentes, plazos y verificación", "corrective-measures/", listOf(
            related("accident", "Accidente", "accidents", true),
            Field("description", "Medida", InputType.LONG_TEXT, true),
            Field("control_kind", "Nivel de control", initial = "ADMINISTRATIVO", choices = controlKinds),
            person("responsible", "Responsable", true),
            Field("due_date", "Plazo", InputType.DATE, true),
            status(measureStatuses, "PENDIENTE"),
        ), "description", filters = listOf(status(measureStatuses), Field("control_kind", "Nivel de control", choices = controlKinds),
            related("accident", "Accidente", "accidents")), group = Groups.FINDINGS, summary = listOf("due_date", "responsible_name"),
            actions = listOf(
                ResourceAction("complete", "Marcar como implementada", { row, access ->
                    access.canCompleteMeasure(row.text("responsible").toIntOrNull()) && row.text("status") in setOf("PENDIENTE", "EN_PROCESO")
                }, confirm = "Confirma que la medida ya se implementó. Luego la verificará otra persona.", done = "Medida marcada como implementada."),
                ResourceAction("verify", "Verificar", { row, access ->
                    access.isManager && row.text("status") == "IMPLEMENTADA" && row.text("responsible") != access.userId?.toString()
                }, confirm = "Confirma que comprobaste la medida en campo.", done = "Medida verificada."),
            )),
        Resource("diseases", "Enfermedades ocupacionales", "Diagnósticos, agentes causales y descanso médico", "occupational-diseases/", listOf(
            person("worker", "Trabajador"), Field("worker_name", "Nombre del trabajador", max = 150, help = "Si no tiene cuenta en el sistema."),
            area(), Field("job_position", "Puesto de trabajo", max = 120),
            Field("diagnosis", "Diagnóstico", required = true, max = 200), Field("cie10_code", "Código CIE-10", max = 10),
            Field("causal_agent", "Agente causal", max = 150),
            Field("exposure_months", "Meses de exposición", InputType.INTEGER, nullable = true, min = 0),
            Field("diagnosed_on", "Fecha del diagnóstico", InputType.DATE, true),
            status(choices("SOSPECHA", "CONFIRMADA", "DESCARTADA"), "SOSPECHA"),
            Field("rest_days", "Días de descanso médico", InputType.INTEGER, initial = "0", min = 0),
            Field("notes", "Observaciones", InputType.LONG_TEXT),
        ), "diagnosis", filters = listOf(status(choices("SOSPECHA", "CONFIRMADA", "DESCARTADA")), area()),
            searchable = true, group = Groups.FINDINGS, summary = listOf("worker_label", "diagnosed_on", "area_name")),

        Resource("matrices", "Matrices IPERC", "Versiones y evaluación de riesgos", "iperc/matrices/", listOf(
            status(choices("BORRADOR", "VIGENTE", "HISTORICA"), "BORRADOR"),
            date("valid_from", "Vigente desde"), person("approved_by", "Aprobado por"),
        ), filters = listOf(status(choices("BORRADOR", "VIGENTE", "HISTORICA"))), group = Groups.RISKS,
            heading = { "Matriz IPERC · versión ${it.text("version")}" }),
        Resource("entries", "Entradas IPERC", "Peligros, riesgo y medidas de control", "iperc/entries/", listOf(
            related("matrix", "Matriz", "matrices", true), area(true),
            Field("job_position", "Puesto o tarea", required = true), Field("hazard", "Peligro", required = true),
            Field("risk", "Riesgo", required = true),
            Field("probability", "Probabilidad", InputType.INTEGER, initial = "2", choices = listOf("1" to "Baja", "2" to "Media", "3" to "Alta")),
            Field("consequence", "Consecuencia", InputType.INTEGER, initial = "2", choices = listOf("1" to "Ligeramente dañino", "2" to "Dañino", "3" to "Extremadamente dañino")),
            Field("existing_controls", "Controles existentes", InputType.LONG_TEXT), Field("proposed_controls", "Controles propuestos", InputType.LONG_TEXT),
            person("responsible", "Responsable"), related("source_report", "Reporte de origen", "reports"),
        ), "hazard", filters = listOf(related("matrix", "Matriz", "matrices"), area()), searchable = true, group = Groups.RISKS),
        Resource("programs", "Monitoreo de agentes", "Programa de monitoreos periódicos por área", "agents/programs/", listOf(
            area(true), Field("agent_type", "Tipo de agente", required = true, choices = agentTypes),
            Field("agent", "Agente", required = true, max = 120, help = "Ej.: ruido, sílice, iluminación."),
            Field("frequency", "Frecuencia", required = true, initial = "TRIMESTRAL", choices = choices("MENSUAL", "TRIMESTRAL", "SEMESTRAL", "ANUAL")),
            Field("next_due", "Próximo monitoreo", InputType.DATE, true), person("responsible", "Responsable"), active(),
        ), "agent", filters = listOf(area(), Field("agent_type", "Tipo de agente", choices = agentTypes), yes("overdue", "Solo vencidos")),
            group = Groups.RISKS, summary = listOf("agent_type_display", "area_name", "next_due", "frequency")),
        Resource("measurements", "Mediciones de agentes", "Resultados frente al límite permisible", "agents/measurements/", listOf(
            related("program", "Programa de monitoreo", "programs"), area(true),
            Field("agent_type", "Tipo de agente", required = true, choices = agentTypes), Field("agent", "Agente", required = true, max = 120),
            Field("measured_value", "Valor medido", InputType.DECIMAL, true, decimals = 4),
            Field("permissible_limit", "Límite permisible", InputType.DECIMAL, true, decimals = 4),
            Field("unit", "Unidad", required = true, max = 30), Field("measured_on", "Fecha de medición", InputType.DATE),
            Field("method", "Método o equipo", max = 200), Field("notes", "Observaciones", InputType.LONG_TEXT),
        ), filters = listOf(area(), Field("agent_type", "Tipo de agente", choices = agentTypes), yes("exceeds", "Superan el límite")),
            group = Groups.RISKS, summary = listOf("area_name", "measured_on", "suggestion"),
            heading = { "${it.text("agent")} · ${it.text("measured_value")} ${it.text("unit")}" },
            actions = listOf(ResourceAction("generate-iperc", "Registrar en la matriz IPERC", { row, access ->
                access.isManager && row.text("exceeds_limit") == "true" && row["iperc_entry"].isMissing()
            }, confirm = "Se creará una entrada IPERC con el riesgo de exposición sobre el límite.", done = "Entrada IPERC creada."))),
        Resource("risk-maps", "Mapas de riesgos", "Planos publicados por área", "risk-maps/", emptyList(), "title",
            filters = listOf(area(), yes("current", "Solo vigentes")), group = Groups.RISKS, summary = listOf("area_name", "published_at")),
        Resource("signs", "Señalización", "Inventario de señales por área", "signs/", listOf(
            area(true), Field("kind", "Tipo", required = true, choices = signKinds), Field("description", "Señal", required = true, max = 200),
            Field("location", "Ubicación", max = 200), status(signStatuses, "FALTANTE"),
            date("last_checked_on", "Última revisión"), Field("notes", "Observaciones", max = 255),
        ), "description", filters = listOf(area(), Field("kind", "Tipo", choices = signKinds), status(signStatuses)),
            group = Groups.RISKS, summary = listOf("kind_display", "area_name", "location")),

        Resource("items", "Artículos EPP", "Equipos de protección y existencias", "epp/items/", listOf(
            Field("name", "Nombre", required = true), Field("description", "Descripción", InputType.LONG_TEXT),
            Field("lifespan_days", "Vida útil en días", InputType.INTEGER, initial = "180", min = 0),
            Field("stock", "Stock", InputType.INTEGER, initial = "0", min = 0), active(),
        ), group = Groups.EPP),
        Resource("deliveries", "Entregas EPP", "Entregas, vencimientos y conformidad", "epp/deliveries/", listOf(
            related("item", "Artículo", "items", true),
            person("worker", "Trabajador", true),
            Field("quantity", "Cantidad", InputType.INTEGER, initial = "1", min = 1),
            Field("delivered_at", "Fecha de entrega", InputType.DATETIME),
            Field("acknowledged", "Conformidad del trabajador", InputType.BOOLEAN, initial = "false"),
            Field("notes", "Observaciones", InputType.LONG_TEXT),
        ), filters = listOf(related("item", "Artículo", "items"), Field("acknowledged", "Conformidad", choices = listOf("true" to "Conforme", "false" to "Por confirmar"))),
            group = Groups.EPP, heading = { "${it.text("item_name")} · ${it.text("worker_name")}" }),

        Resource("schedules", "Programaciones", "Frecuencias y listas de inspección", "inspections/schedules/", listOf(
            Field("title", "Título", required = true), area(true),
            Field("checklist", "Puntos de inspección", InputType.LINES, help = "Escribe un punto por línea."),
            Field("frequency", "Frecuencia", required = true, initial = "MENSUAL", choices = choices("SEMANAL", "QUINCENAL", "MENSUAL", "TRIMESTRAL")),
            person("responsible", "Responsable"), active(),
        ), "title", filters = listOf(area(), Field("frequency", "Frecuencia", choices = choices("SEMANAL", "QUINCENAL", "MENSUAL", "TRIMESTRAL"))),
            group = Groups.INSPECTIONS,
            actions = listOf(ResourceAction("generate-next", "Generar siguiente inspección", manager(),
                confirm = "Se creará una nueva inspección según la frecuencia de esta programación.",
                done = "Siguiente inspección generada. Puedes verla en Inspecciones."))),
        Resource("inspections", "Inspecciones", "Inspecciones pendientes y realizadas", "inspections/", listOf(
            related("schedule", "Programación", "schedules", true),
            Field("due_date", "Fecha programada", InputType.DATE, true),
            status(choices("PENDIENTE", "REALIZADA", "VENCIDA"), "PENDIENTE"),
            Field("performed_at", "Fecha de realización", InputType.DATETIME, nullable = true),
            Field("findings", "Hallazgos", InputType.LONG_TEXT),
        ), "title", filters = listOf(status(choices("PENDIENTE", "REALIZADA", "VENCIDA")), related("schedule", "Programación", "schedules")),
            group = Groups.INSPECTIONS,
            actions = listOf(ResourceAction("generate-report", "Generar hallazgo", manager("REALIZADA"), {
                listOf(Field("item", "Punto observado", max = 200), Field("description", "Observación", InputType.LONG_TEXT, true),
                    Field("severity", "Severidad", required = true, initial = "MEDIA", choices = severities))
            }, done = "Hallazgo creado. Puedes darle seguimiento en Reportes."))),

        Resource("trainings", "Capacitaciones", "Programa anual, asistencia y vigencia", "training/sessions/", listOf(
            Field("topic", "Tema", required = true, max = 200), Field("planned_date", "Fecha prevista", InputType.DATE, true),
            person("responsible", "Responsable"), Field("trainer", "Capacitador", max = 150),
            Field("audience", "Público objetivo", required = true, max = 200), area(),
            Field("duration_hours", "Duración (horas)", InputType.DECIMAL, initial = "1", decimals = 1),
            Field("validity_months", "Vigencia (meses)", InputType.INTEGER, initial = "12", min = 1),
        ), "topic", filters = listOf(status(choices("PROGRAMADA", "REALIZADA", "CANCELADA")), area()),
            group = Groups.TRAINING, summary = listOf("planned_date", "audience", "held_on", "expires_on"),
            actions = listOf(
                ResourceAction("attendance", "Registrar asistencia", { row, access -> access.isManager && row.text("status") != "CANCELADA" }, {
                    listOf(Field("workers", "Asistentes", InputType.MULTI, true, relation = "users"),
                        date("held_on", "Fecha de realización").copy(help = "Vacío para usar la fecha actual."))
                }, done = "Asistencia registrada."),
                ResourceAction("cancel", "Cancelar capacitación", manager("PROGRAMADA"), confirm = "La capacitación quedará cancelada.", done = "Capacitación cancelada."),
            ), views = listOf(ResourceView("attendance", "Ver asistentes"))),
        Resource("inductions", "Inducciones", "Inducción del personal nuevo", "training/inductions/", listOf(
            person("worker", "Trabajador", true), Field("completed_on", "Fecha", InputType.DATE),
            Field("topics", "Temas tratados", InputType.LONG_TEXT, help = "Peligros del puesto, uso de EPP, rutas de evacuación, RISST."),
        ), "worker_name", group = Groups.TRAINING, summary = listOf("completed_on", "given_by_name"), partialUpdate = true),
        Resource("drills", "Simulacros", "Simulacros de emergencia y tiempos de evacuación", "training/drills/", listOf(
            Field("kind", "Tipo", required = true, choices = drillKinds), Field("held_on", "Fecha", InputType.DATE, true), area(),
            Field("participants", "Participantes", InputType.INTEGER, true, min = 0),
            Field("evacuation_seconds", "Tiempo de evacuación (s)", InputType.INTEGER, nullable = true, min = 0),
            Field("observations", "Observaciones", InputType.LONG_TEXT),
        ), "kind_display", filters = listOf(Field("kind", "Tipo", choices = drillKinds), area()),
            group = Groups.TRAINING, summary = listOf("held_on", "area_name", "participants")),

        Resource("documents", "Documentos del SGSST", "Política, RISST y procedimientos vigentes", "documents/", listOf(
            Field("kind", "Tipo", required = true, choices = documentKinds), Field("title", "Título", required = true, max = 200),
            Field("code", "Código", max = 40), Field("requires_receipt", "Exige constancia de recepción", InputType.BOOLEAN, initial = "false"),
        ), "title", filters = listOf(Field("kind", "Tipo", choices = documentKinds)), group = Groups.DOCUMENTS, summary = listOf("kind_display", "code"),
            actions = listOf(ResourceAction("acknowledge", "Confirmar que lo recibí", { row, access ->
                access.isKnown && row["received_by_me"]?.let { it.isJsonPrimitive && !it.asBoolean } == true
            }, confirm = "Dejarás constancia de que recibiste la versión vigente de este documento.", done = "Constancia registrada.")),
            views = listOf(ResourceView("receipts", "Ver constancias de recepción") { _, access -> access.isManager })),
        Resource("versions", "Versiones de documentos", "Borradores, publicación e historial", "document-versions/", listOf(
            related("document", "Documento", "documents", true),
            Field("content", "Contenido", InputType.LONG_TEXT), Field("approved_by", "Aprobado por", max = 150, help = "Cargo y nombre de quien firma."),
            date("approved_on", "Fecha de aprobación"), Field("change_summary", "Cambios respecto a la anterior", max = 255),
        ), filters = listOf(related("document", "Documento", "documents"), status(choices("BORRADOR", "VIGENTE", "HISTORICA"))),
            group = Groups.DOCUMENTS, summary = listOf("change_summary", "valid_from", "valid_until"), partialUpdate = true,
            editableWhen = { it.text("status") == "BORRADOR" }, heading = { "Versión ${it.text("number")}" },
            actions = listOf(ResourceAction("publish", "Publicar", manager("BORRADOR"),
                confirm = "La versión pasará a vigente y la anterior quedará como histórica.", done = "Versión publicada."))),
        Resource("plans", "Plan anual de SST", "Objetivos del año y su avance", "sst-plans/", listOf(
            Field("year", "Año", InputType.INTEGER, true, min = 2000), Field("objectives", "Objetivos", InputType.LONG_TEXT, true),
            date("approved_on", "Aprobado el"),
        ), group = Groups.DOCUMENTS, summary = listOf("approved_on"), heading = { "Plan anual ${it.text("year")}" },
            views = listOf(ResourceView("progress", "Ver avance"))),
        Resource("activities", "Actividades del plan", "Actividades programadas por mes", "sst-plan-activities/", listOf(
            related("plan", "Plan anual", "plans", true), Field("objective", "Objetivo al que aporta", max = 200),
            Field("description", "Actividad", required = true, max = 255), person("responsible", "Responsable"),
            Field("planned_month", "Mes programado", InputType.INTEGER, true, choices = months),
            status(choices("PENDIENTE", "EJECUTADA", "REPROGRAMADA"), "PENDIENTE"),
            date("executed_on", "Ejecutada el"), Field("evidence", "Evidencia", max = 255),
        ), "description", filters = listOf(related("plan", "Plan anual", "plans"), status(choices("PENDIENTE", "EJECUTADA", "REPROGRAMADA")),
            Field("planned_month", "Mes", choices = months)), group = Groups.DOCUMENTS, summary = listOf("responsible_name", "executed_on")),

        Resource("committees", "Comité de SST", "Periodo, integrantes y quórum", "committee/", listOf(
            Field("period_start", "Inicio del periodo", InputType.DATE, true), Field("period_end", "Fin del periodo", InputType.DATE, true),
        ), group = Groups.COMMITTEE, summary = listOf("member_count", "quorum_required"),
            heading = { "Comité ${it.text("period_start")} al ${it.text("period_end")}" }),
        Resource("members", "Integrantes del comité", "Cargos y representación", "committee/members/", listOf(
            related("committee", "Comité", "committees", true), person("user", "Integrante", true),
            Field("role", "Cargo", required = true, choices = listOf("PRESIDENTE" to "Presidente", "SECRETARIO" to "Secretario",
                "TITULAR" to "Miembro titular", "SUPLENTE" to "Miembro suplente", "SUPERVISOR" to "Supervisor de SST")),
            Field("represents", "Representa a", required = true, choices = listOf("EMPLEADOR" to "Representante del empleador", "TRABAJADORES" to "Representante de los trabajadores")),
            active(),
        ), "user_name", filters = listOf(Field("represents", "Representa a", choices = listOf("EMPLEADOR" to "Empleador", "TRABAJADORES" to "Trabajadores"))),
            group = Groups.COMMITTEE, summary = listOf("role", "represents")),
        Resource("meetings", "Actas de reunión", "Reuniones ordinarias y extraordinarias", "committee/meetings/", listOf(
            Field("date", "Fecha de la reunión", InputType.DATE, true), Field("place", "Lugar", max = 200),
            Field("is_extraordinary", "Extraordinaria", InputType.BOOLEAN, initial = "false"),
            Field("agenda", "Agenda", InputType.LONG_TEXT), Field("minutes", "Desarrollo del acta", InputType.LONG_TEXT),
            Field("attendees", "Asistentes", InputType.MULTI, relation = "members"),
        ), filters = listOf(Field("is_extraordinary", "Tipo", choices = listOf("false" to "Ordinaria", "true" to "Extraordinaria"))),
            searchable = true, group = Groups.COMMITTEE, summary = listOf("date", "place", "attendee_count"),
            heading = { "Acta N° ${it.text("number")}" }),
        Resource("agreements", "Acuerdos del comité", "Responsables, plazos y cumplimiento", "committee/agreements/", listOf(
            related("meeting", "Acta", "meetings", true), Field("description", "Acuerdo", InputType.LONG_TEXT, true),
            person("responsible", "Responsable"), date("due_date", "Plazo"),
            status(choices("PENDIENTE", "EN_PROCESO", "CUMPLIDO", "NO_CUMPLIDO"), "PENDIENTE"),
            related("related_report", "Reporte relacionado", "reports"), related("related_iperc_entry", "Entrada IPERC relacionada", "entries"),
        ), "description", filters = listOf(status(choices("PENDIENTE", "EN_PROCESO", "CUMPLIDO", "NO_CUMPLIDO")), related("meeting", "Acta", "meetings")),
            group = Groups.COMMITTEE, summary = listOf("responsible_name", "due_date")),
        Resource("elections", "Elecciones del comité", "Convocatoria y representantes elegidos", "committee/elections/", listOf(
            Field("convened_on", "Fecha de convocatoria", InputType.DATE, true), Field("held_on", "Fecha de la elección", InputType.DATE, true),
            Field("period_start", "Inicio del mandato", InputType.DATE, true), Field("period_end", "Fin del mandato", InputType.DATE, true),
            Field("minutes", "Acta de la elección", InputType.LONG_TEXT),
        ), group = Groups.COMMITTEE, summary = listOf("total_votes"), heading = { "Elección del ${it.text("held_on")}" }),
        Resource("candidates", "Candidatos", "Votos y resultado por candidato", "committee/candidates/", listOf(
            related("election", "Elección", "elections", true), person("user", "Trabajador"),
            Field("full_name", "Nombre del candidato", required = true, max = 150),
            Field("votes", "Votos", InputType.INTEGER, initial = "0", min = 0),
            Field("is_elected", "Elegido", InputType.BOOLEAN, initial = "false"), Field("is_alternate", "Suplente", InputType.BOOLEAN, initial = "false"),
        ), "full_name", filters = listOf(related("election", "Elección", "elections"), Field("is_elected", "Resultado", choices = listOf("true" to "Elegidos", "false" to "No elegidos"))),
            group = Groups.COMMITTEE, summary = listOf("votes")),

        Resource("contractors", "Contratistas", "Empresas contratistas, contrato y documentos", "contractors/", listOf(
            Field("name", "Razón social", required = true, max = 200), Field("ruc", "RUC", required = true, max = 11),
            Field("activity", "Actividad", required = true, max = 200),
            Field("contract_start", "Inicio del contrato", InputType.DATE, true), Field("contract_end", "Fin del contrato", InputType.DATE, true),
            Field("sst_contact_name", "Responsable de SST", required = true, max = 150),
            Field("sst_contact_email", "Correo del responsable"), Field("sst_contact_phone", "Teléfono del responsable", max = 20), active(),
        ), searchable = true, group = Groups.CONTRACTORS, summary = listOf("activity", "contract_end", "worker_count")),
        Resource("contractor-docs", "Documentos de contratistas", "SCTR, planes y constancias con vigencia", "contractors/documents/", listOf(
            related("contractor", "Contratista", "contractors", true), Field("kind", "Tipo", required = true, choices = contractorDocKinds),
            Field("description", "Descripción", max = 200), date("issued_on", "Emitido el"), date("expires_on", "Vence el"),
        ), "kind_display", filters = listOf(related("contractor", "Contratista", "contractors"), Field("kind", "Tipo", choices = contractorDocKinds)),
            group = Groups.CONTRACTORS, summary = listOf("description", "expires_on")),
        Resource("permits", "Permisos de trabajo", "Trabajos de alto riesgo: solicitud y autorización", "work-permits/", listOf(
            area(true), Field("work_type", "Tipo de trabajo", required = true, choices = workTypes),
            Field("description", "Descripción del trabajo", InputType.LONG_TEXT, true),
            Field("valid_from", "Vigente desde", InputType.DATETIME, true), Field("valid_until", "Vigente hasta", InputType.DATETIME, true),
            Field("executor_name", "Responsable de la ejecución", required = true, max = 150),
            related("contractor", "Contratista", "contractors"),
            Field("workers", "Trabajadores autorizados", InputType.MULTI, relation = "users"),
        ), filters = listOf(status(choices("SOLICITADO", "AUTORIZADO", "CERRADO", "ANULADO")), Field("work_type", "Tipo", choices = workTypes), area()),
            group = Groups.CONTRACTORS, summary = listOf("area_name", "executor_name", "valid_until"),
            editableWhen = { it.text("status") == "SOLICITADO" },
            heading = { "Permiso N° ${it.text("number")} · ${it.text("work_type_display")}" },
            actions = listOf(
                ResourceAction("authorize", "Autorizar", manager("SOLICITADO"), { row ->
                    row.strings("required_conditions").map { Field(it, it, InputType.BOOLEAN, initial = (row.getAsJsonObject("checklist")?.get(it)?.asBooleanOrNull() ?: false).toString()) }
                }, confirm = "Marca cada condición verificada en campo. Sin todas, el permiso no se autoriza.", done = "Permiso autorizado.",
                    body = { _, form -> JsonObject().apply { add("checklist", form) } }),
                ResourceAction("close", "Cerrar permiso", manager("AUTORIZADO"), confirm = "El trabajo terminó y el permiso deja de estar vigente.", done = "Permiso cerrado."),
                ResourceAction("cancel", "Anular", manager("SOLICITADO", "AUTORIZADO"), confirm = "El permiso quedará anulado.", done = "Permiso anulado."),
            )),

        Resource("areas", "Áreas", "Áreas y frentes de trabajo", "auth/areas/", listOf(
            Field("name", "Nombre", required = true), Field("description", "Descripción", InputType.LONG_TEXT), active(),
        ), group = Groups.SETTINGS),
        Resource("categories", "Categorías", "Clasificación de actos y condiciones", "categories/", listOf(
            Field("name", "Nombre", required = true), Field("kind", "Tipo", required = true, initial = "CONDICION", choices = kinds),
            Field("icon", "Icono"), active(),
        ), group = Groups.SETTINGS),
        Resource("users", "Usuarios", "Cuentas de la empresa y sus roles", "auth/users/", listOf(
            Field("username", "Usuario", required = true), Field("email", "Correo electrónico"),
            Field("first_name", "Nombres"), Field("last_name", "Apellidos"),
            Field("password", "Contraseña", InputType.PASSWORD, help = "Obligatoria al crear. Déjala vacía para conservar la actual."),
            Field("dni", "DNI", max = 8), Field("phone", "Teléfono", max = 20), area(),
            Field("role", "Rol", required = true, initial = "OPERARIO", choices = userRoles),
            related("contractor", "Contratista", "contractors"),
        ), filters = listOf(Field("role", "Rol", choices = userRoles + ("ADMIN" to "Administrador")), area()),
            searchable = true, group = Groups.SETTINGS, summary = listOf("role", "area_name", "contractor_name"), partialUpdate = true,
            heading = ::fullName),
        Resource("experiments", "Experimentos", "Variantes del formulario y resultados", "experiments/", listOf(
            Field("key", "Clave", required = true, help = "Letras, números, guiones o guiones bajos."),
            Field("name", "Nombre", required = true), Field("description", "Hipótesis", InputType.LONG_TEXT),
            Field("variants", "Variantes", InputType.LINES, true, "rapido\nlargo", help = "Una variante por línea."), active(),
            Field("started_at", "Inicio", InputType.DATETIME, nullable = true),
            Field("ended_at", "Fin", InputType.DATETIME, nullable = true),
        ), group = Groups.SETTINGS),
        Resource("audit", "Auditoría", "Quién creó, modificó, exportó o consultó datos", "audit-log/", emptyList(),
            filters = listOf(Field("action", "Acción", choices = listOf("CREAR" to "Creó", "MODIFICAR" to "Modificó", "ELIMINAR" to "Eliminó",
                "EXPORTAR" to "Exportó", "CONSULTAR" to "Consultó datos sensibles"))),
            searchable = true, group = Groups.SETTINGS, summary = listOf("user_label", "created_at", "resource"),
            heading = { "${it.text("action_display")} · ${it.text("object_repr")}" }),
    )
    fun get(key: String) = all.first { it.key == key }
}

val profileFields = listOf(
    Field("username", "Usuario", required = true), Field("email", "Correo electrónico"),
    Field("first_name", "Nombres"), Field("last_name", "Apellidos"),
    Field("dni", "DNI", max = 8), Field("phone", "Teléfono", max = 20), area(),
)
val registrationFields = profileFields.filter { it.key != "area" } + listOf(
    Field("password", "Contraseña", InputType.PASSWORD, true),
    Field("password_confirm", "Repite la contraseña", InputType.PASSWORD, true),
    Field("company_ruc", "RUC de tu empresa", required = true, max = 11, help = "Pídeselo a tu supervisor. 11 dígitos."),
)
val companyRegistrationFields = listOf(
    Field("name", "Razón social", required = true, max = 200), Field("ruc", "RUC", required = true, max = 11),
    Field("address", "Dirección", max = 255), Field("worker_count", "Número de trabajadores", InputType.INTEGER, true, min = 1),
    Field("username", "Usuario administrador", required = true), Field("email", "Correo electrónico"),
    Field("first_name", "Nombres", required = true), Field("last_name", "Apellidos", required = true),
    Field("dni", "DNI", max = 8), Field("phone", "Teléfono", max = 20),
    Field("password", "Contraseña", InputType.PASSWORD, true),
    Field("password_confirm", "Repite la contraseña", InputType.PASSWORD, true),
)
val companyFields = listOf(
    Field("name", "Razón social", required = true, max = 200), Field("address", "Dirección", max = 255),
    Field("worker_count", "Número de trabajadores", InputType.INTEGER, true, min = 1),
    Field("daily_summary_hour", "Hora del resumen diario", InputType.INTEGER, min = 0, max = 23),
    Field("evidence_retention_days", "Días de retención de fotos", InputType.INTEGER, min = 0),
)

fun JsonObject.text(key: String): String = get(key)?.takeUnless { it.isJsonNull }?.let {
    if (it.isJsonPrimitive) it.asString else it.toString()
}.orEmpty()
fun JsonObject.strings(key: String): List<String> = getAsJsonArray(key)?.filter { it.isJsonPrimitive }?.map { it.asString }.orEmpty()
private fun JsonElement?.isMissing() = this == null || isJsonNull
private fun JsonElement.asBooleanOrNull() = takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean
fun displayValue(value: JsonElement?): String = when {
    value == null || value.isJsonNull -> "Sin registrar"
    value.isJsonPrimitive && value.asJsonPrimitive.isBoolean -> if (value.asBoolean) "Sí" else "No"
    value.isJsonPrimitive -> value.asString.let { raw ->
        when {
            raw.isBlank() -> "Sin registrar"
            raw.matches(Regex("[A-Z][A-Z_]+")) -> raw.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
            else -> raw
        }
    }
    else -> value.toString()
}
