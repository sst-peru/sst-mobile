@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package pe.sst.app.feature.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.gson.*
import pe.sst.app.BuildConfig
import pe.sst.app.data.remote.userMessage
import pe.sst.app.data.repository.WorkspaceRepository
import pe.sst.app.domain.AccessPolicy
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Page(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, bottomBar: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = bottomBar, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background), title = { Text(title, maxLines = 2, style = MaterialTheme.typography.titleLarge) }, navigationIcon = {
            onBack?.let { IconButton(onClick = it) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } }
        }, actions = actions)
    }, content = content)
}

@Composable
fun ErrorNotice(message: String?, retry: (() -> Unit)? = null) {
    if (message == null) return
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
            retry?.let { TextButton(onClick = it) { Text("Reintentar") } }
        }
    }
}

@Composable
fun Loading() { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }

@Composable
fun Selection(label: String, value: String, options: List<Pair<String, String>>, enabled: Boolean = true, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == value }?.second ?: value,
            onValueChange = {}, label = { Text(label) }, readOnly = true, enabled = enabled,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { onChange(key); expanded = false }) }
        }
    }
}

/** Relations the role cannot list (an operator and the user directory) are skipped, and their fields hidden. */
fun multiValues(raw: String) = raw.split(',').map(String::trim).filter { it.toIntOrNull() != null }.distinct()

@Composable
fun MultiSelection(label: String, value: String, options: List<Pair<String, String>>, enabled: Boolean, help: String?, onChange: (String) -> Unit) {
    val selected = multiValues(value).toSet()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label · ${selected.size} seleccionado(s)", style = MaterialTheme.typography.titleSmall)
        help?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        OutlinedCard(Modifier.fillMaxWidth()) {
            if (options.isEmpty()) Text("No hay registros para elegir.", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                options.forEach { (id, text) ->
                    Row(Modifier.fillMaxWidth().toggleable(id in selected, enabled = enabled, role = Role.Checkbox) { checked ->
                        onChange((if (checked) selected + id else selected - id).joinToString(","))
                    }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = id in selected, enabled = enabled, onCheckedChange = null)
                        Text(text, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

suspend fun loadRelations(repository: WorkspaceRepository, fields: List<Field>, access: AccessPolicy): Map<String, List<JsonObject>> = coroutineScope {
    fields.mapNotNull { it.relation }.distinct().filter { access.canRead(it) }.associateWith { key ->
        async { repository.all(ResourceCatalog.get(key).path) }
    }.mapValues { it.value.await() }
}

private fun initialValue(field: Field, initial: JsonObject?): String {
    val value = initial?.get(field.key)?.takeUnless { it.isJsonNull } ?: return if (initial == null) field.initial else ""
    if (field.type == InputType.MULTI && value.isJsonArray) return value.asJsonArray.filter { it.isJsonPrimitive }.joinToString(",") { it.asString }
    return if (field.type == InputType.LINES && value.isJsonArray) {
        value.asJsonArray.joinToString("\n") { item ->
            if (item.isJsonPrimitive) item.asString else item.asJsonObject.text("label").ifBlank { item.asJsonObject.text("text") }
        }
    } else if (value.isJsonPrimitive) value.asString else ""
}

@Composable
fun FormEditor(
    fields: List<Field>, initial: JsonObject?, relations: Map<String, List<JsonObject>>,
    busy: Boolean, submitLabel: String = "Guardar", onSubmit: (JsonObject) -> Unit,
) {
    val access = LocalAccess.current
    @Suppress("NAME_SHADOWING")
    val fields = remember(fields, access) { fields.filter { it.relation == null || access.canRead(it.relation) } }
    var encoded by rememberSaveable(initial?.toString()) {
        mutableStateOf(JsonObject().apply { fields.forEach { addProperty(it.key, initialValue(it, initial)) } }.toString())
    }
    val values = remember(encoded) { JsonParser.parseString(encoded).asJsonObject }
    var validation by remember { mutableStateOf<String?>(null) }
    var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    fun change(key: String, value: String) {
        encoded = values.deepCopy().apply {
            addProperty(key, value)
            if (key == "kind" && has("category")) addProperty("category", "")
        }.toString()
        validation = null
        fieldErrors = fieldErrors - key
    }
    fields.forEach { field ->
        val value = values.text(field.key)
        val label = field.label + if (field.required) " *" else ""
        val options = field.relation?.let { relation ->
            val resource = ResourceCatalog.get(relation)
            relations[relation].orEmpty().filter { row ->
                relation != "categories" || values.text("kind").isBlank() || row.text("kind") == values.text("kind")
            }.map { resource.id(it) to resource.title(it) }
        } ?: field.choices
        when {
            // The whole row toggles: a bare checkbox is a small target for gloved hands.
            field.type == InputType.BOOLEAN -> Row(Modifier.fillMaxWidth().toggleable(value == "true", enabled = !busy, role = Role.Checkbox) {
                change(field.key, it.toString())
            }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = value == "true", onCheckedChange = null, enabled = !busy)
                Text(label)
            }
            field.type == InputType.MULTI -> MultiSelection(label, value, options, !busy, field.help) { change(field.key, it) }
            field.relation != null || options.isNotEmpty() -> Selection(label, value,
                (if (!field.required) listOf("" to "Sin seleccionar") else emptyList()) + options, !busy) { change(field.key, it) }
            else -> OutlinedTextField(
                value = value, onValueChange = { change(field.key, it) }, label = { Text(label) }, enabled = !busy,
                isError = field.key in fieldErrors,
                modifier = Modifier.fillMaxWidth(), minLines = if (field.type in listOf(InputType.LONG_TEXT, InputType.LINES)) 3 else 1,
                singleLine = field.type !in listOf(InputType.LONG_TEXT, InputType.LINES),
                visualTransformation = if (field.type == InputType.PASSWORD) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = when (field.type) {
                    InputType.INTEGER -> KeyboardType.Number
                    InputType.DECIMAL -> KeyboardType.Decimal
                    InputType.PASSWORD -> KeyboardType.Password
                    else -> KeyboardType.Text
                }),
                supportingText = {
                    val hint = fieldErrors[field.key] ?: field.help ?: when (field.type) {
                        InputType.DATE -> "AAAA-MM-DD"
                        InputType.DATETIME -> "AAAA-MM-DDTHH:MM:SS-05:00"
                        else -> null
                    }
                    hint?.let { Text(it) }
                },
            )
        }
        if (field.key in fieldErrors && (field.relation != null || options.isNotEmpty() || field.type in listOf(InputType.BOOLEAN, InputType.MULTI))) {
            Text(fieldErrors.getValue(field.key), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
    ErrorNotice(validation)
    Button(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = submit@{
        fieldErrors = validateFields(fields, values, relations)
        if (fieldErrors.isNotEmpty()) {
            validation = "Revisa los campos marcados antes de continuar."
            return@submit
        }
        try {
            val body = JsonObject()
            fields.forEach { field ->
                val raw = values.text(field.key).let { if (field.type == InputType.PASSWORD) it else it.trim() }
                require(!field.required || raw.isNotBlank()) { "Completa ${field.label.lowercase()}." }
                if (field.key == "key") require(raw.matches(Regex("[a-zA-Z0-9_-]+"))) { "La clave solo admite letras, números, guiones y guiones bajos." }
                if (raw.isBlank() && field.type == InputType.PASSWORD) {
                    // An optional password left blank keeps the current one.
                } else if (raw.isBlank() && field.nullable) body.add(field.key, JsonNull.INSTANCE)
                else if (raw.isBlank() && field.type in listOf(InputType.DATE, InputType.DATETIME, InputType.INTEGER, InputType.DECIMAL)) {
                    // Leave optional server defaults intact on creation.
                } else when (field.type) {
                    InputType.INTEGER -> {
                        val number = raw.toIntOrNull() ?: error("${field.label}: ingresa un número entero.")
                        require(field.min == null || number >= field.min) { "${field.label}: mínimo ${field.min}." }
                        body.addProperty(field.key, number)
                    }
                    InputType.DECIMAL -> {
                        val number = raw.toBigDecimalOrNull() ?: error("${field.label}: ingresa un número válido.")
                        if (field.key == "latitude") require(number.toDouble() in -90.0..90.0) { "Latitud fuera de rango." }
                        if (field.key == "longitude") require(number.toDouble() in -180.0..180.0) { "Longitud fuera de rango." }
                        body.addProperty(field.key, number.setScale(field.decimals, java.math.RoundingMode.HALF_UP))
                    }
                    InputType.MULTI -> body.add(field.key, JsonArray().apply { multiValues(raw).forEach { add(it.toInt()) } })
                    InputType.BOOLEAN -> body.addProperty(field.key, raw == "true")
                    InputType.DATE -> { LocalDate.parse(raw); body.addProperty(field.key, raw) }
                    InputType.DATETIME -> { OffsetDateTime.parse(raw); body.addProperty(field.key, raw) }
                    InputType.LINES -> {
                        // Preserve structured checklists from other clients when unchanged.
                        if (initial?.get(field.key)?.isJsonArray == true && raw == initialValue(field, initial).trim()) body.add(field.key, initial[field.key])
                        else body.add(field.key, JsonArray().apply { raw.lines().map(String::trim).filter(String::isNotEmpty).forEach { add(it) } })
                    }
                    else -> {
                        require(field.max == null || raw.length <= field.max) { "${field.label}: máximo ${field.max} caracteres." }
                        body.addProperty(field.key, raw)
                    }
                }
            }
            if (body.has("password_confirm")) require(body.text("password") == body.text("password_confirm")) { "Las contraseñas no coinciden." }
            onSubmit(body)
        } catch (error: Exception) { validation = error.userMessage() }
    }) { Text(if (busy) "Guardando…" else submitLabel) }
}

private val labels = mapOf(
    "id" to "Identificador", "client_uuid" to "Referencia del dispositivo", "name" to "Nombre", "title" to "Título",
    "kind" to "Tipo", "status" to "Estado", "severity" to "Severidad", "description" to "Descripción",
    "area" to "Área (ID)", "area_name" to "Área", "category" to "Categoría (ID)", "category_name" to "Categoría",
    "reported_by" to "Reportado por (ID)", "reported_by_name" to "Reportado por", "assigned_to" to "Responsable (ID)", "assigned_to_name" to "Responsable",
    "closure_note" to "Acción correctiva", "occurred_at" to "Fecha del hallazgo", "created_at" to "Registrado el", "closed_at" to "Cerrado el",
    "updated_at" to "Actualizado el", "resolution_hours" to "Horas de resolución", "actions" to "Historial", "author_name" to "Autor", "note" to "Comentario", "new_status" to "Estado resultante",
    "photo" to "Evidencia", "latitude" to "Latitud", "longitude" to "Longitud", "form_variant" to "Variante del formulario", "synced_offline" to "Sincronizado desde el dispositivo",
    "version" to "Versión", "entry_count" to "Entradas", "entries" to "Evaluación de riesgos", "risk_score" to "Puntaje de riesgo", "risk_level" to "Nivel de riesgo",
    "item_name" to "Artículo", "worker_name" to "Trabajador", "delivered_by" to "Entregado por (ID)", "expires_at" to "Vence el", "is_expired" to "Vencido",
    "is_overdue" to "Fuera de plazo", "results" to "Resultados", "performed_by" to "Realizada por (ID)", "checklist" to "Lista de verificación",
    "company_name" to "Empresa", "company" to "Empresa (ID)", "role" to "Rol", "username" to "Usuario", "email" to "Correo", "first_name" to "Nombres", "last_name" to "Apellidos", "dni" to "DNI", "phone" to "Teléfono",
    "window_days" to "Periodo (días)", "closed_reports" to "Reportes cerrados", "open_reports" to "Reportes abiertos", "mttr_hours" to "Tiempo medio de resolución (h)",
    "by_severity" to "Por severidad", "by_status" to "Por estado", "by_kind" to "Por tipo", "by_area" to "Por área", "total" to "Total", "closed" to "Cerrados",
    "overdue_critical" to "Críticos abiertos", "scheduled" to "Programadas", "performed" to "Realizadas", "pending" to "Pendientes", "overdue" to "Fuera de plazo", "compliance_rate_pct" to "Cumplimiento (%)",
    "experiment" to "Experimento", "experiment_key" to "Experimento", "variant" to "Variante", "assigned_at" to "Asignada el", "users" to "Usuarios", "reports" to "Reportes",
    "reports_per_user" to "Reportes por usuario", "reports_with_photo" to "Reportes con foto", "daily" to "Reportes por día", "day" to "Día", "lift_pct_first_vs_second" to "Variación entre grupos (%)",
    "label" to "Punto", "text" to "Punto", "ok" to "Conforme",
    "number" to "Número", "is_anonymous" to "Reporte anónimo", "source_inspection_label" to "Inspección de origen",
    "contractor_name" to "Contratista", "photo_purged_at" to "Foto eliminada el", "generated_reports" to "Hallazgos generados (ID)",
    "injured_label" to "Accidentado", "requires_immediate_notice" to "Requiere aviso en 24 h", "notice_deadline" to "Plazo del aviso",
    "notice_hours_left" to "Horas restantes para el aviso", "notice_overdue" to "Aviso fuera de plazo", "notified_late" to "Avisado fuera de plazo",
    "mtpe_notified_at" to "Avisado al MTPE el", "mtpe_notice_code" to "Constancia del aviso", "investigation" to "Investigación",
    "measures" to "Medidas correctivas", "overdue" to "Vencida", "completed_at" to "Implementada el", "verified_by" to "Verificada por (ID)",
    "verified_at" to "Verificada el", "worker_label" to "Trabajador", "attendance_count" to "Asistentes", "expires_on" to "Vence el",
    "held_on" to "Realizada el", "registered_at" to "Registrado el", "markers" to "Riesgos señalados", "x" to "Posición horizontal (%)",
    "y" to "Posición vertical (%)", "published_at" to "Publicado el", "is_current" to "Vigente",
    "current_version" to "Versión vigente", "received_by_me" to "Recibido por mí", "receipt_count" to "Constancias",
    "file" to "Archivo", "valid_from" to "Vigente desde", "valid_until" to "Vigente hasta", "content" to "Contenido",
    "activities" to "Actividades", "members" to "Integrantes", "member_count" to "Integrantes", "quorum_required" to "Quórum requerido",
    "is_paritario" to "Paritario", "is_supervisor_mode" to "Modo supervisor", "agreements" to "Acuerdos", "attendee_count" to "Asistentes",
    "quorum_reached" to "Hubo quórum", "candidates" to "Candidatos", "elected" to "Elegidos", "total_votes" to "Votos emitidos",
    "minutes_file" to "Acta firmada", "documents" to "Documentos", "observations" to "Observaciones", "is_observed" to "Observada",
    "worker_count" to "Trabajadores", "required_conditions" to "Condiciones exigidas", "pending_conditions" to "Condiciones pendientes",
    "authorized_at" to "Autorizado el", "requested_by" to "Solicitado por (ID)", "exceeds_limit" to "Supera el límite",
    "suggestion" to "Sugerencia", "iperc_entry" to "Entrada IPERC (ID)", "recorded_by" to "Registrado por (ID)",
    "user_label" to "Usuario", "object_repr" to "Registro", "object_id" to "Registro (ID)", "changes" to "Cambios", "ip" to "Dirección IP",
    "resource" to "Módulo", "has_accepted_privacy_policy" to "Aceptó la política de privacidad", "location_sharing" to "Comparte ubicación",
    "company_is_demo" to "Empresa de demostración", "requires_committee" to "Requiere comité", "worker_accounts" to "Cuentas de trabajador",
    "worker_slots_available" to "Cupos disponibles", "ruc" to "RUC", "address" to "Dirección", "year" to "Año",
    "minimum_required" to "Mínimo exigido", "meets_minimum" to "Cumple el mínimo", "planned" to "Programadas", "held" to "Realizadas",
    "last_training_on" to "Última capacitación", "expired_on" to "Venció el", "reason" to "Motivo", "joined_on" to "Ingresó el",
    "induction_on" to "Inducción", "trainings" to "Capacitaciones", "session" to "Capacitación (ID)", "topic" to "Tema", "is_valid" to "Vigente",
    "received" to "Recibieron", "received_at" to "Recibido el", "cutoff_month" to "Mes de corte", "programmed_to_date" to "Programadas a la fecha",
    "executed" to "Ejecutadas", "progress_pct" to "Avance a la fecha (%)", "annual_progress_pct" to "Avance anual (%)",
    "expected" to "Señales previstas", "installed" to "Instaladas", "accidents" to "Accidentes", "minor" to "Leves",
    "disabling" to "Incapacitantes", "fatal" to "Mortales", "lost_days" to "Días perdidos", "hours_worked" to "Horas-hombre trabajadas",
    "hours_worked_estimated" to "Horas-hombre estimadas", "frequency_index" to "Índice de frecuencia", "severity_index" to "Índice de gravedad",
    "accident_rate_index" to "Índice de accidentabilidad", "overdue_notices" to "Avisos vencidos", "diseases" to "Enfermedades",
    "has_committee" to "Tiene comité", "meetings_total" to "Reuniones", "meetings_with_quorum" to "Reuniones con quórum",
    "agreements_total" to "Acuerdos", "agreements_done" to "Acuerdos cumplidos", "agreements_pending" to "Acuerdos pendientes",
    "agreements_compliance_pct" to "Cumplimiento de acuerdos (%)", "current" to "Periodo actual", "previous" to "Periodo anterior",
    "variation" to "Variación", "delta" to "Diferencia", "delta_pct" to "Diferencia (%)", "trend" to "Tendencia",
    "overdue_monitoring" to "Monitoreos vencidos", "on_time" to "A tiempo",
).let { explicit -> ResourceCatalog.all.flatMap { it.fields }.associate { it.key to it.label } + explicit }

fun labelFor(key: String): String = labels[key] ?: when {
    key.endsWith("_display") -> labelFor(key.removeSuffix("_display"))
    key.endsWith("_name") && labels.containsKey(key.removeSuffix("_name")) -> labelFor(key.removeSuffix("_name")).removeSuffix(" (ID)")
    else -> key.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
}
private fun formatted(value: JsonElement?): String {
    val raw = displayValue(value)
    if (raw.matches(Regex("\\d{4}-\\d{2}-\\d{2}T.*"))) return runCatching {
        OffsetDateTime.parse(raw).atZoneSameInstant(java.time.ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale("es", "PE")))
    }.getOrDefault(raw)
    return raw
}

private val badged = setOf("status", "severity", "kind")
private fun mediaUrl(path: String) = java.net.URI(BuildConfig.API_BASE_URL).resolve(path).toString()

@Composable
fun RecordDetails(record: JsonObject) {
    val uriHandler = LocalUriHandler.current
    record.entrySet().forEach { (key, value) ->
        if (key in setOf("client_uuid", "form_variant", "synced_offline") ||
            (key != "name" && record.has("${key}_name")) ||
            // Badged codes keep their badge; any other code is shown through its *_display text.
            (record.has("${key}_display") && key !in badged) || key.removeSuffix("_display").let { it != key && it in badged && record.has(it) } ||
            ((value.isJsonNull || (value.isJsonPrimitive && value.asString.isBlank())) && key != "description")) return@forEach
        val media = value.isJsonPrimitive && value.asJsonPrimitive.isString && '/' in value.asString
        if (key in setOf("photo", "plan") && media) {
            AsyncImage(model = mediaUrl(value.asString), contentDescription = labelFor(key), modifier = Modifier.fillMaxWidth().height(240.dp))
        } else if (key in setOf("file", "minutes_file") && media) {
            OutlinedButton(onClick = { runCatching { uriHandler.openUri(mediaUrl(value.asString)) } }) { Text("Abrir ${labelFor(key).lowercase()}") }
        } else if (value.isJsonObject) {
            Text(labelFor(key), style = MaterialTheme.typography.titleMedium)
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { RecordDetails(value.asJsonObject) }
        } else if (value.isJsonArray) {
            Text(labelFor(key), style = MaterialTheme.typography.titleMedium)
            if (value.asJsonArray.size() == 0) Text("Sin registros", style = MaterialTheme.typography.bodyMedium)
            value.asJsonArray.forEach { child ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (child.isJsonObject) RecordDetails(child.asJsonObject) else Text(formatted(child))
                    }
                }
            }
        } else {
            Column {
                Text(labelFor(key), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (key in badged) StatusBadge(record.text(key), record.text("${key}_display"))
                else Text(formatted(value), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
