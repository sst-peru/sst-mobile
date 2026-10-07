package pe.sst.app.feature.workspace

import com.google.gson.JsonElement
import com.google.gson.JsonObject

/** Editable contracts mirrored from sst-api serializers; computed fields never enter writes. */
enum class InputType { TEXT, LONG_TEXT, INTEGER, DECIMAL, BOOLEAN, DATE, DATETIME, LINES, PASSWORD }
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
)
data class Resource(
    val key: String,
    val title: String,
    val description: String,
    val path: String,
    val fields: List<Field>,
    val titleField: String = "name",
    val filters: List<Field> = emptyList(),
    val searchable: Boolean = false,
) {
    fun id(row: JsonObject): String = row.text(if (key == "experiments") "key" else "id")
    fun detail(id: String) = "$path${android.net.Uri.encode(id)}/"
    fun title(row: JsonObject): String = when (key) {
        "reports" -> "Reporte #${row.text("id")} · ${displayValue(row["kind"])}"
        "matrices" -> "Matriz IPERC · versión ${row.text("version")}"
        "deliveries" -> "${row.text("item_name")} · ${row.text("worker_name")}" 
        else -> row.text(titleField).ifBlank { "$title #${row.text("id")}" }
    }
}

fun choices(vararg values: String) = values.map { it to it.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase) }
private val kinds = listOf("ACTO" to "Acto inseguro", "CONDICION" to "Condición insegura")
private val severities = choices("BAJA", "MEDIA", "ALTA", "CRITICA")
val reportStatuses = choices("ABIERTO", "EN_PROCESO", "CERRADO", "DESCARTADO")
private fun area(required: Boolean = false) = Field("area", "Área", InputType.INTEGER, required, relation = "areas", nullable = !required)
private fun person(key: String, label: String) = Field(key, label, InputType.INTEGER, nullable = true, min = 1,
    help = "ID del usuario. Solicítalo al administrador; el servidor no ofrece un listado de usuarios.")
private fun active() = Field("is_active", "Activo", InputType.BOOLEAN, initial = "true")
private fun status(options: List<Pair<String, String>>, initial: String = "") = Field("status", "Estado", initial = initial, choices = options)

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
        ), filters = listOf(status(reportStatuses), Field("kind", "Tipo", choices = kinds), Field("severity", "Severidad", choices = severities), area()), searchable = true),
        Resource("matrices", "Matrices IPERC", "Versiones y evaluación de riesgos", "iperc/matrices/", listOf(
            status(choices("BORRADOR", "VIGENTE", "HISTORICA"), "BORRADOR"),
            Field("valid_from", "Vigente desde", InputType.DATE, nullable = true), person("approved_by", "Aprobado por"),
        ), filters = listOf(status(choices("BORRADOR", "VIGENTE", "HISTORICA")))),
        Resource("entries", "Entradas IPERC", "Peligros, riesgo y medidas de control", "iperc/entries/", listOf(
            Field("matrix", "Matriz", InputType.INTEGER, true, relation = "matrices"), area(true),
            Field("job_position", "Puesto o tarea", required = true), Field("hazard", "Peligro", required = true),
            Field("risk", "Riesgo", required = true),
            Field("probability", "Probabilidad", InputType.INTEGER, initial = "2", choices = listOf("1" to "Baja", "2" to "Media", "3" to "Alta")),
            Field("consequence", "Consecuencia", InputType.INTEGER, initial = "2", choices = listOf("1" to "Ligeramente dañino", "2" to "Dañino", "3" to "Extremadamente dañino")),
            Field("existing_controls", "Controles existentes", InputType.LONG_TEXT), Field("proposed_controls", "Controles propuestos", InputType.LONG_TEXT),
            person("responsible", "Responsable"), Field("source_report", "Reporte de origen", InputType.INTEGER, relation = "reports", nullable = true),
        ), "hazard", filters = listOf(Field("matrix", "Matriz", InputType.INTEGER, relation = "matrices"), area()), searchable = true),
        Resource("items", "Artículos EPP", "Equipos de protección y existencias", "epp/items/", listOf(
            Field("name", "Nombre", required = true), Field("description", "Descripción", InputType.LONG_TEXT),
            Field("lifespan_days", "Vida útil en días", InputType.INTEGER, initial = "180", min = 0),
            Field("stock", "Stock", InputType.INTEGER, initial = "0", min = 0), active(),
        )),
        Resource("deliveries", "Entregas EPP", "Entregas, vencimientos y conformidad", "epp/deliveries/", listOf(
            Field("item", "Artículo", InputType.INTEGER, true, relation = "items"),
            person("worker", "Trabajador").copy(required = true, nullable = false),
            Field("quantity", "Cantidad", InputType.INTEGER, initial = "1", min = 1),
            Field("delivered_at", "Fecha de entrega", InputType.DATETIME),
            Field("acknowledged", "Conformidad del trabajador", InputType.BOOLEAN, initial = "false"),
            Field("notes", "Observaciones", InputType.LONG_TEXT),
        ), filters = listOf(Field("item", "Artículo", InputType.INTEGER, relation = "items"), Field("acknowledged", "Conformidad", choices = listOf("true" to "Conforme", "false" to "Por confirmar")))),
        Resource("schedules", "Programaciones", "Frecuencias y listas de inspección", "inspections/schedules/", listOf(
            Field("title", "Título", required = true), area(true),
            Field("checklist", "Puntos de inspección", InputType.LINES, help = "Escribe un punto por línea."),
            Field("frequency", "Frecuencia", required = true, initial = "MENSUAL", choices = choices("SEMANAL", "QUINCENAL", "MENSUAL", "TRIMESTRAL")),
            person("responsible", "Responsable"), active(),
        ), "title", filters = listOf(area(), Field("frequency", "Frecuencia", choices = choices("SEMANAL", "QUINCENAL", "MENSUAL", "TRIMESTRAL")))),
        Resource("inspections", "Inspecciones", "Inspecciones pendientes y realizadas", "inspections/", listOf(
            Field("schedule", "Programación", InputType.INTEGER, true, relation = "schedules"),
            Field("due_date", "Fecha programada", InputType.DATE, true),
            status(choices("PENDIENTE", "REALIZADA", "VENCIDA"), "PENDIENTE"),
            Field("performed_at", "Fecha de realización", InputType.DATETIME, nullable = true),
            Field("findings", "Hallazgos", InputType.LONG_TEXT),
        ), "title", filters = listOf(status(choices("PENDIENTE", "REALIZADA", "VENCIDA")), Field("schedule", "Programación", InputType.INTEGER, relation = "schedules"))),
        Resource("areas", "Áreas", "Áreas y frentes de trabajo", "auth/areas/", listOf(
            Field("name", "Nombre", required = true), Field("description", "Descripción", InputType.LONG_TEXT), active(),
        )),
        Resource("categories", "Categorías", "Clasificación de actos y condiciones", "categories/", listOf(
            Field("name", "Nombre", required = true), Field("kind", "Tipo", required = true, initial = "CONDICION", choices = kinds),
            Field("icon", "Icono"), active(),
        )),
        Resource("experiments", "Experimentos", "Variantes del formulario y resultados", "experiments/", listOf(
            Field("key", "Clave", required = true, help = "Letras, números, guiones o guiones bajos."),
            Field("name", "Nombre", required = true), Field("description", "Hipótesis", InputType.LONG_TEXT),
            Field("variants", "Variantes", InputType.LINES, true, "rapido\nlargo", help = "Una variante por línea."), active(),
            Field("started_at", "Inicio", InputType.DATETIME, nullable = true),
            Field("ended_at", "Fin", InputType.DATETIME, nullable = true),
        )),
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
    Field("company", "ID de empresa", InputType.INTEGER, true, min = 1, help = "Solicita el ID de tu empresa al administrador."),
)

fun JsonObject.text(key: String): String = get(key)?.takeUnless { it.isJsonNull }?.let {
    if (it.isJsonPrimitive) it.asString else it.toString()
}.orEmpty()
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
