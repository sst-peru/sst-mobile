@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package pe.sst.app.feature.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.Alignment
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
    val access = LocalAccess.current
    if (!access.canRead(resource.key)) { AccessDenied(onBack); return }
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
        try { relations = loadRelations(container.workspaceRepository, resource.filters, access); relationError = null }
        catch (failure: Exception) { relationError = failure.userMessage() }
    }
    Page(resource.title, onBack, actions = {
        IconButton(onClick = { reload++ }, enabled = !busy) { Icon(Icons.Outlined.Refresh, "Actualizar") }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
            item {
                Text(resource.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!access.canEdit(resource.key)) Text("Solo consulta", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (access.canCreate(resource.key)) Button(onClick = onCreate) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (resource.key == "reports") "Reportar" else "Crear") }
                    if (resource.filters.isNotEmpty() || resource.searchable) OutlinedButton(onClick = { filtersOpen = !filtersOpen }) { Icon(Icons.Outlined.Tune, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Filtros") }
                }
            }
            if (filtersOpen) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErrorNotice(relationError) { reload++ }
                    if (resource.searchable) OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Buscar") }, modifier = Modifier.fillMaxWidth())
                    resource.filters.filter { it.relation == null || access.canRead(it.relation) }.forEach { field ->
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
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(resourceIcon(resource.key), null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.outline)
                    Text("Nada por aquí todavía", style = MaterialTheme.typography.titleMedium)
                    Text("Los registros aparecerán en este espacio.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (appliedFilters != "{}") TextButton(onClick = { filterJson = "{}"; appliedFilters = "{}"; search = "" }) { Text("Quitar filtros") }
                }
            }
            if (rows.isNotEmpty()) item { Text("${rows.size} de $total registros", style = MaterialTheme.typography.labelLarge) }
            items(rows, key = { resource.id(it) }) { row ->
                Card(onClick = { onOpen(resource.id(row)) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(resourceIcon(resource.key), null, tint = MaterialTheme.colorScheme.primary)
                            Text(resource.title(row), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Icon(Icons.Outlined.ChevronRight, "Ver detalle", tint = MaterialTheme.colorScheme.outline)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("status", "severity").forEach { key -> if (row.text(key).isNotBlank()) StatusBadge(row.text(key), row.text("${key}_display")) }
                        }
                        resource.summary.forEach { key ->
                            if (row.text(key).isNotBlank()) Text(
                                if (key in setOf("description", "suggestion")) displayValue(row[key]) else "${labelFor(key)} · ${displayValue(row[key])}",
                                maxLines = 2, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        warnings.filter { (key, _) -> row.text(key) == "true" }.map { it.second }.distinct().forEach {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                        }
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
    val access = LocalAccess.current
    if (!(if (id == null) access.canCreate(resource.key) else access.canEdit(resource.key))) { AccessDenied(onBack); return }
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
            relations = loadRelations(container.workspaceRepository, resource.fields, access)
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
                        else container.workspaceRepository.update(resource.detail(id), body, replace = !resource.partialUpdate)
                        onSaved()
                    } catch (failure: Exception) { error = failure.userMessage() }
                    finally { busy = false }
                }
            }
        }
    }
}

@Composable
fun ResourceDetailScreen(
    container: AppContainer, resource: Resource, id: String, onBack: () -> Unit, onEdit: () -> Unit,
    onResults: () -> Unit, onComplete: () -> Unit, onView: (path: String, title: String) -> Unit,
) {
    val access = LocalAccess.current
    if (!access.canRead(resource.key)) { AccessDenied(onBack); return }
    val scope = rememberCoroutineScope()
    var record by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var deletePrompt by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<ResourceAction?>(null) }
    var actionRelations by remember { mutableStateOf<Map<String, List<JsonObject>>>(emptyMap()) }
    var actionLoading by remember { mutableStateOf(false) }
    LaunchedEffect(resource.key, id, reload) {
        loading = true; error = null
        try { record = container.workspaceRepository.get(resource.detail(id)) }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    LaunchedEffect(action) {
        val selected = action ?: return@LaunchedEffect
        val row = record ?: return@LaunchedEffect
        actionLoading = true
        try { actionRelations = loadRelations(container.workspaceRepository, selected.fields(row), access) }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { actionLoading = false }
    }
    fun perform(selected: ResourceAction, form: JsonObject) {
        val row = record ?: return
        busy = true; error = null; message = null
        scope.launch {
            try {
                if (resource.key == "deliveries" && selected.name == "acknowledge")
                    container.workspaceRepository.update(resource.detail(id), JsonObject().apply { addProperty("acknowledged", true) })
                else container.workspaceRepository.action("${resource.detail(id)}${selected.name}/", selected.body(row, form))
                action = null
                message = selected.done
                reload++
            } catch (failure: Exception) { error = failure.userMessage() }
            finally { busy = false }
        }
    }
    val acknowledgeDelivery = remember {
        ResourceAction("acknowledge", "Confirmar recepción", { row, policy -> policy.canAcknowledge(row.text("worker").toIntOrNull()) && row.text("acknowledged") != "true" },
            confirm = "Confirmo que recibí los equipos indicados.", done = "Recepción confirmada.")
    }
    val actions = resource.actions + if (resource.key == "deliveries") listOf(acknowledgeDelivery) else emptyList()
    Page(resource.title, if (busy) null else onBack, actions = {
        val row = record
        if (access.canEdit(resource.key) && row != null && resource.editableWhen(row)) TextButton(enabled = !busy, onClick = onEdit) { Text("Editar") }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ErrorNotice(error) { reload++ }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (loading) Loading()
            record?.let { row ->
                Text(resource.title(row), style = MaterialTheme.typography.headlineSmall)
                actions.filter { it.visible(row, access) }.forEachIndexed { index, candidate ->
                    if (index == 0) Button(enabled = !busy, onClick = { error = null; action = candidate }, modifier = Modifier.fillMaxWidth()) { Text(candidate.label) }
                    else OutlinedButton(enabled = !busy, onClick = { error = null; action = candidate }, modifier = Modifier.fillMaxWidth()) { Text(candidate.label) }
                }
                if (resource.key == "inspections" && access.canAction("inspections", "complete") && row.text("status") != "REALIZADA") Button(onClick = onComplete, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Completar inspección") }
                if (resource.key == "experiments") Button(onClick = onResults) { Text("Ver resultados y mi variante") }
                resource.views.filter { it.visible(row, access) }.forEach { view ->
                    TextButton(enabled = !busy, onClick = { onView("${resource.detail(id)}${view.name}/", view.label) }) { Text(view.label) }
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { RecordDetails(row) }
                }
                if (access.canDelete(resource.key)) OutlinedButton(enabled = !busy, onClick = { deletePrompt = true }) { Text("Eliminar registro", color = MaterialTheme.colorScheme.error) }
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
    val selected = action
    val row = record
    if (selected != null && row != null) {
        val fields = remember(selected, row) { selected.fields(row) }
        AlertDialog(onDismissRequest = { if (!busy) action = null }, title = { Text(selected.label) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ErrorNotice(error)
                if (selected.confirm.isNotBlank()) Text(selected.confirm)
                if (actionLoading) Loading()
                else FormEditor(fields, null, actionRelations, busy, "Confirmar") { perform(selected, it) }
            }
        }, confirmButton = {}, dismissButton = { TextButton(enabled = !busy, onClick = { action = null; error = null }) { Text("Cancelar") } })
    }
}

/** Flags that deserve attention in a list, by the computed field that raises them. */
private val warnings = listOf(
    "is_expired" to "Fuera de plazo", "is_overdue" to "Fuera de plazo", "overdue" to "Fuera de plazo",
    "notice_overdue" to "Aviso al MTPE fuera de plazo", "exceeds_limit" to "Supera el límite permisible",
    "is_observed" to "Observada: requiere atención",
)
