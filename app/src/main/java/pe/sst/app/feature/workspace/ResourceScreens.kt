@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package pe.sst.app.feature.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.launch
import pe.sst.app.AppContainer
import pe.sst.app.data.remote.userMessage
import pe.sst.app.sync.ReportSyncWorker
import androidx.compose.ui.platform.LocalContext

@Composable
fun ResourceListScreen(container: AppContainer, resource: Resource, onBack: () -> Unit, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var hasNext by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var filterJson by rememberSaveable { mutableStateOf("{}") }
    var appliedFilters by rememberSaveable { mutableStateOf("{}") }
    var search by rememberSaveable { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var relations by remember { mutableStateOf<Map<String, List<JsonObject>>>(emptyMap()) }
    var relationError by remember { mutableStateOf<String?>(null) }
    val filters = remember(filterJson) { JsonParser.parseString(filterJson).asJsonObject }
    var claimPrompt by remember { mutableStateOf(false) }
    val legacyCount by remember { container.reportRepository.observeLegacyCount() }.collectAsState(initial = 0)
    val local by remember { container.reportRepository.observeLocal() }.collectAsState(initial = emptyList())

    fun load(next: Boolean = false) {
        if (busy) return
        busy = true; error = null
        if (!next) { rows = emptyList(); total = 0; hasNext = false }
        scope.launch {
            try {
                val query = JsonParser.parseString(appliedFilters).asJsonObject.entrySet().associate { it.key to it.value.asString }.filterValues { it.isNotBlank() }
                val response = container.workspaceRepository.list(resource.path, if (next) page + 1 else 1, query)
                rows = if (next) (rows + response.results).distinctBy { resource.id(it) } else response.results
                page = if (next) page + 1 else 1
                total = response.count; hasNext = response.next != null
            } catch (failure: Exception) { error = failure.userMessage() }
            finally { busy = false }
        }
    }
    LaunchedEffect(resource.key, appliedFilters, reload) { load() }
    LaunchedEffect(resource.key, reload) {
        try { relations = loadRelations(container.workspaceRepository, resource.filters); relationError = null }
        catch (failure: Exception) { relationError = failure.userMessage() }
    }
    Page(resource.title, onBack, actions = {
        TextButton(onClick = { reload++ }, enabled = !busy) { Text("Actualizar") }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
            item {
                Text(resource.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onCreate) { Text(if (resource.key == "reports") "Reportar" else "Crear") }
                    if (resource.filters.isNotEmpty() || resource.searchable) OutlinedButton(onClick = { filtersOpen = !filtersOpen }) { Text("Filtros") }
                }
            }
            if (filtersOpen) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErrorNotice(relationError) { reload++ }
                    if (resource.searchable) OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Buscar") }, modifier = Modifier.fillMaxWidth())
                    resource.filters.forEach { field ->
                        val options = field.relation?.let { key -> relations[key].orEmpty().map { ResourceCatalog.get(key).id(it) to ResourceCatalog.get(key).title(it) } } ?: field.choices
                        Selection(field.label, filters.text(field.key), listOf("" to "Todos") + options, !busy) { value ->
                            filterJson = filters.deepCopy().apply { addProperty(field.key, value) }.toString()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy, onClick = {
                            appliedFilters = filters.deepCopy().apply { if (resource.searchable) addProperty("search", search.trim()) }.toString()
                            filtersOpen = false
                        }) { Text("Aplicar") }
                        TextButton(enabled = !busy, onClick = { filterJson = "{}"; appliedFilters = "{}"; search = "" }) { Text("Limpiar") }
                    }
                }
            }
            if (resource.key == "reports") {
                if (legacyCount > 0) item {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Hay $legacyCount reporte(s) pendientes de una versión anterior sin cuenta asociada.")
                            TextButton(onClick = { claimPrompt = true }) { Text("Recuperar mis reportes") }
                        }
                    }
                }
                val pending = local.filter { !it.uploaded }
                if (pending.isNotEmpty()) item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${pending.size} reporte(s) guardados en este dispositivo", style = MaterialTheme.typography.titleMedium)
                            Text("Se enviarán cuando haya conexión. Los rechazos necesitan revisión.")
                            TextButton(onClick = { scope.launch {
                                try { container.reportRepository.retryPending(); ReportSyncWorker.enqueue(context) }
                                catch (failure: Exception) { error = failure.userMessage() }
                            } }) { Text("Reintentar envíos") }
                        }
                    }
                }
                items(pending, key = { "local-${it.clientUuid}" }) { report ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(if (report.retryable) "Pendiente de envío" else "No enviado · requiere revisión", style = MaterialTheme.typography.titleSmall)
                            Text(report.description.ifBlank { if (report.kind == "ACTO") "Acto inseguro" else "Condición insegura" })
                            Text("${report.severity.lowercase()} · ${report.occurredAtIso.take(10)}")
                            report.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            item { ErrorNotice(error) { load() } }
            if (!busy && error == null && rows.isEmpty()) item {
                Text("No hay registros para mostrar. Crea uno o cambia los filtros.", modifier = Modifier.padding(vertical = 24.dp))
            }
            if (rows.isNotEmpty()) item { Text("${rows.size} de $total registros", style = MaterialTheme.typography.labelLarge) }
            items(rows, key = { resource.id(it) }) { row ->
                Card(onClick = { onOpen(resource.id(row)) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(resource.title(row), style = MaterialTheme.typography.titleMedium)
                        listOf("status", "severity", "area_name", "risk_level", "due_date", "expires_at", "stock", "frequency", "description").forEach { key ->
                            if (row.has(key) && row.text(key).isNotBlank()) Text("${labelFor(key)}: ${displayValue(row[key])}", maxLines = 2)
                        }
                        if (row.text("is_expired") == "true" || row.text("is_overdue") == "true") Text("Fuera de plazo", color = MaterialTheme.colorScheme.error)
                        Text("Ver detalle", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (busy) item { Loading() }
            if (hasNext && !busy) item { OutlinedButton(onClick = { load(true) }, modifier = Modifier.fillMaxWidth()) { Text("Cargar más") } }
        }
    }
    if (claimPrompt) AlertDialog(onDismissRequest = { claimPrompt = false }, title = { Text("Asociar reportes anteriores") },
        text = { Text("Confirma solo si los reportes pendientes de la versión anterior te pertenecen. Se asociarán a tu cuenta y se enviarán con tu usuario.") },
        confirmButton = { TextButton(onClick = {
            claimPrompt = false
            scope.launch {
                try { container.reportRepository.claimLegacy(); ReportSyncWorker.enqueue(context) }
                catch (failure: Exception) { error = failure.userMessage() }
            }
        }) { Text("Son mis reportes") } },
        dismissButton = { TextButton(onClick = { claimPrompt = false }) { Text("Cancelar") } })
}

@Composable
fun ResourceEditScreen(container: AppContainer, resource: Resource, id: String?, onBack: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var initial by remember { mutableStateOf<JsonObject?>(null) }
    var relations by remember { mutableStateOf<Map<String, List<JsonObject>>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(resource.key, id, reload) {
        loading = true; error = null
        try {
            initial = id?.let { container.workspaceRepository.get(resource.detail(it)) }
            relations = loadRelations(container.workspaceRepository, resource.fields)
            loaded = true
        } catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    Page(if (id == null) "Crear · ${resource.title}" else "Editar · ${resource.title}", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorNotice(error) { reload++ }
            if (loading) Loading()
            else if (loaded) FormEditor(resource.fields, initial, relations, busy) { body ->
                busy = true; error = null
                scope.launch {
                    try {
                        if (id == null) container.workspaceRepository.create(resource.path, body)
                        else container.workspaceRepository.update(resource.detail(id), body, replace = true)
                        onSaved()
                    } catch (failure: Exception) { error = failure.userMessage() }
                    finally { busy = false }
                }
            }
        }
    }
}

@Composable
fun ResourceDetailScreen(container: AppContainer, resource: Resource, id: String, onBack: () -> Unit, onEdit: () -> Unit, onResults: () -> Unit, onComplete: () -> Unit) {
    val scope = rememberCoroutineScope()
    var record by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var deletePrompt by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<String?>(null) }
    var canManage by remember { mutableStateOf(false) }
    LaunchedEffect(resource.key, id, reload) {
        loading = true; error = null
        try { record = container.workspaceRepository.get(resource.detail(id)) }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    LaunchedEffect(Unit) {
        try { canManage = container.authRepository.me().role in setOf("SUPERVISOR", "COMITE", "ADMIN") }
        catch (failure: Exception) { if (failure is kotlinx.coroutines.CancellationException) throw failure }
    }
    fun perform(name: String, body: JsonObject = JsonObject()) {
        busy = true; error = null; message = null
        scope.launch {
            try {
                if (name == "acknowledge") container.workspaceRepository.update(resource.detail(id), JsonObject().apply { addProperty("acknowledged", true) })
                else container.workspaceRepository.action("${resource.detail(id)}$name/", body)
                action = null
                message = if (name == "generate-next") "Siguiente inspección generada. Puedes verla en Inspecciones." else "Cambios guardados."
                reload++
            } catch (failure: Exception) { error = failure.userMessage() }
            finally { busy = false }
        }
    }
    Page(resource.title, if (busy) null else onBack, actions = {
        TextButton(enabled = !busy && record != null, onClick = onEdit) { Text("Editar") }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ErrorNotice(error) { reload++ }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (loading) Loading()
            record?.let { row ->
                Text(resource.title(row), style = MaterialTheme.typography.headlineSmall)
                if (resource.key == "reports" && canManage) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(enabled = !busy, onClick = { action = "assign" }) { Text("Asignar") }
                        OutlinedButton(enabled = !busy, onClick = { action = "close" }) { Text("Cerrar") }
                    }
                    OutlinedButton(enabled = !busy, onClick = { action = "change-status" }) { Text("Cambiar estado") }
                }
                if (resource.key == "schedules") Button(enabled = !busy, onClick = { action = "generate-next" }) { Text("Generar siguiente inspección") }
                if (resource.key == "inspections" && row.text("status") != "REALIZADA") Button(onClick = onComplete, enabled = !busy) { Text("Completar inspección") }
                if (resource.key == "deliveries" && row.text("acknowledged") != "true") Button(enabled = !busy, onClick = { action = "acknowledge" }) { Text("Confirmar recepción") }
                if (resource.key == "experiments") Button(onClick = onResults) { Text("Ver resultados y mi variante") }
                RecordDetails(row)
                OutlinedButton(enabled = !busy, onClick = { deletePrompt = true }) { Text("Eliminar registro", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (deletePrompt) AlertDialog(
        onDismissRequest = { if (!busy) deletePrompt = false }, title = { Text("¿Eliminar este registro?") },
        text = { Text("Se eliminará del servidor. El backend puede eliminar registros relacionados o rechazar la operación si está en uso.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                try { container.workspaceRepository.delete(resource.detail(id)); deletePrompt = false; onBack() }
                catch (failure: Exception) { error = failure.userMessage(); deletePrompt = false }
                finally { busy = false }
            }
        }) { Text("Eliminar") } }, dismissButton = { TextButton(enabled = !busy, onClick = { deletePrompt = false }) { Text("Cancelar") } },
    )
    action?.let { name ->
        val title = when (name) { "assign" -> "Asignar responsable"; "close" -> "Cerrar reporte"; "change-status" -> "Cambiar estado"; "acknowledge" -> "Confirmar recepción"; else -> "Generar siguiente inspección" }
        val fields = when (name) {
            "assign" -> listOf(Field("assigned_to", "ID del responsable", InputType.INTEGER, true, min = 1, help = "Solicita el ID al administrador."), Field("note", "Comentario", InputType.LONG_TEXT))
            "close" -> listOf(Field("closure_note", "Acción correctiva aplicada", InputType.LONG_TEXT, true))
            "change-status" -> listOf(Field("status", "Estado", required = true, choices = reportStatuses), Field("note", "Comentario", InputType.LONG_TEXT))
            else -> emptyList()
        }
        AlertDialog(onDismissRequest = { if (!busy) action = null }, title = { Text(title) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ErrorNotice(error)
                if (fields.isEmpty()) Text(if (name == "acknowledge") "Confirmo que recibí los equipos indicados." else "Se creará una nueva inspección según la frecuencia de esta programación.")
                FormEditor(fields, null, emptyMap(), busy, "Confirmar") { perform(name, it) }
            }
        }, confirmButton = {}, dismissButton = { TextButton(enabled = !busy, onClick = { action = null; error = null }) { Text("Cancelar") } })
    }
}
