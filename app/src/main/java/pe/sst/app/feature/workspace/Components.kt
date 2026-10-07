@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package pe.sst.app.feature.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.gson.*
import pe.sst.app.BuildConfig
import pe.sst.app.data.remote.userMessage
import pe.sst.app.data.repository.WorkspaceRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Page(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(topBar = {
        TopAppBar(title = { Text(title, maxLines = 2) }, navigationIcon = {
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

suspend fun loadRelations(repository: WorkspaceRepository, fields: List<Field>): Map<String, List<JsonObject>> = coroutineScope {
    fields.mapNotNull { it.relation }.distinct().associateWith { key ->
        async { repository.all(ResourceCatalog.get(key).path) }
    }.mapValues { it.value.await() }
}

private fun initialValue(field: Field, initial: JsonObject?): String {
    val value = initial?.get(field.key)?.takeUnless { it.isJsonNull } ?: return if (initial == null) field.initial else ""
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
    var encoded by rememberSaveable(initial?.toString()) {
        mutableStateOf(JsonObject().apply { fields.forEach { addProperty(it.key, initialValue(it, initial)) } }.toString())
    }
    val values = remember(encoded) { JsonParser.parseString(encoded).asJsonObject }
    var validation by remember { mutableStateOf<String?>(null) }
    fun change(key: String, value: String) {
        encoded = values.deepCopy().apply {
            addProperty(key, value)
            if (key == "kind" && has("category")) addProperty("category", "")
        }.toString()
        validation = null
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
            field.type == InputType.BOOLEAN -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = value == "true", onCheckedChange = { change(field.key, it.toString()) }, enabled = !busy)
                Text(label)
            }
            field.relation != null || options.isNotEmpty() -> Selection(label, value,
                (if (!field.required) listOf("" to "Sin seleccionar") else emptyList()) + options, !busy) { change(field.key, it) }
            else -> OutlinedTextField(
                value = value, onValueChange = { change(field.key, it) }, label = { Text(label) }, enabled = !busy,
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
                    val hint = field.help ?: when (field.type) {
                        InputType.DATE -> "AAAA-MM-DD"
                        InputType.DATETIME -> "AAAA-MM-DDTHH:MM:SS-05:00"
                        else -> null
                    }
                    hint?.let { Text(it) }
                },
            )
        }
    }
    ErrorNotice(validation)
    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
        try {
            val body = JsonObject()
            fields.forEach { field ->
                val raw = values.text(field.key).let { if (field.type == InputType.PASSWORD) it else it.trim() }
                require(!field.required || raw.isNotBlank()) { "Completa ${field.label.lowercase()}." }
                if (field.key == "key") require(raw.matches(Regex("[a-zA-Z0-9_-]+"))) { "La clave solo admite letras, números, guiones y guiones bajos." }
                if (raw.isBlank() && field.nullable) body.add(field.key, JsonNull.INSTANCE)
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
                        body.addProperty(field.key, number.setScale(6, java.math.RoundingMode.HALF_UP))
                    }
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
    "is_overdue" to "Fuera de plazo", "results" to "Resultados", "performed_by" to "Realizada por (ID)", "checklist" to "Lista de inspección",
    "company_name" to "Empresa", "company" to "Empresa (ID)", "role" to "Rol", "username" to "Usuario", "email" to "Correo", "first_name" to "Nombres", "last_name" to "Apellidos", "dni" to "DNI", "phone" to "Teléfono",
    "window_days" to "Periodo (días)", "closed_reports" to "Reportes cerrados", "open_reports" to "Reportes abiertos", "mttr_hours" to "Tiempo medio de resolución (h)",
    "by_severity" to "Por severidad", "by_status" to "Por estado", "by_kind" to "Por tipo", "by_area" to "Por área", "total" to "Total", "closed" to "Cerrados",
    "overdue_critical" to "Críticos abiertos", "scheduled" to "Programadas", "performed" to "Realizadas", "pending" to "Pendientes", "overdue" to "Fuera de plazo", "compliance_rate_pct" to "Cumplimiento (%)",
    "experiment" to "Experimento", "experiment_key" to "Experimento", "variant" to "Variante", "assigned_at" to "Asignada el", "users" to "Usuarios", "reports" to "Reportes",
    "reports_per_user" to "Reportes por usuario", "reports_with_photo" to "Reportes con foto", "daily" to "Reportes por día", "day" to "Día", "lift_pct_first_vs_second" to "Variación entre grupos (%)",
    "label" to "Punto", "text" to "Punto", "ok" to "Conforme",
) + ResourceCatalog.all.flatMap { it.fields }.associate { it.key to it.label }

fun labelFor(key: String) = labels[key] ?: key.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
private fun formatted(value: JsonElement?): String {
    val raw = displayValue(value)
    if (raw.matches(Regex("\\d{4}-\\d{2}-\\d{2}T.*"))) return runCatching {
        OffsetDateTime.parse(raw).atZoneSameInstant(java.time.ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale("es", "PE")))
    }.getOrDefault(raw)
    return raw
}

@Composable
fun RecordDetails(record: JsonObject) {
    record.entrySet().forEach { (key, value) ->
        if (key == "photo" && !value.isJsonNull && value.asString.isNotBlank()) {
            val url = java.net.URI(BuildConfig.API_BASE_URL).resolve(value.asString).toString()
            AsyncImage(model = url, contentDescription = "Evidencia del reporte", modifier = Modifier.fillMaxWidth().height(240.dp))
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
                Text(formatted(value), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
