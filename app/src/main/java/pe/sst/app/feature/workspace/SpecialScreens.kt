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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.launch
import pe.sst.app.AppContainer
import pe.sst.app.data.remote.userMessage

@Composable
fun HomeScreen(container: AppContainer, onResource: (String) -> Unit, onMetrics: () -> Unit, onProfile: () -> Unit, onNewReport: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        try {
            val user = container.authRepository.me()
            name = user.firstName.ifBlank { user.username }
            error = null
        } catch (failure: Exception) { error = failure.userMessage() }
    }
    Page("Seguridad y Salud", actions = { TextButton(onClick = onProfile) { Text("Mi perfil") } }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
            item {
                Text(if (name.isBlank()) "Tu espacio de trabajo" else "Hola, $name", style = MaterialTheme.typography.headlineMedium)
                Text("Gestiona la seguridad de tu equipo y registra los peligros del campo.", modifier = Modifier.padding(vertical = 8.dp))
                Button(onClick = onNewReport, modifier = Modifier.fillMaxWidth()) { Text("Reportar un peligro") }
            }
            item { ErrorNotice(error) { reload++ } }
            item {
                Card(onClick = onMetrics, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) { Text("Indicadores", style = MaterialTheme.typography.titleLarge); Text("Resolución de reportes y cumplimiento de inspecciones") }
                }
            }
            items(ResourceCatalog.all) { resource ->
                OutlinedCard(onClick = { onResource(resource.key) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(resource.title, style = MaterialTheme.typography.titleMedium)
                        Text(resource.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun MetricsScreen(container: AppContainer, onBack: () -> Unit) {
    var days by rememberSaveable { mutableStateOf("90") }
    var reload by remember { mutableIntStateOf(0) }
    Page("Indicadores", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Selection("Periodo", days, listOf("7" to "Últimos 7 días", "30" to "Últimos 30 días", "90" to "Últimos 90 días", "365" to "Último año")) { days = it }
            TextButton(onClick = { reload++ }) { Text("Actualizar indicadores") }
            RemotePanel("Tiempo medio de resolución", "metrics/mttr/", mapOf("days" to days), reload, container)
            RemotePanel("Resumen de reportes · todos los periodos", "metrics/reports-summary/", emptyMap(), reload, container)
            RemotePanel("Cumplimiento de inspecciones", "metrics/inspection-compliance/", mapOf("days" to days), reload, container)
        }
    }
}

@Composable
private fun RemotePanel(title: String, path: String, query: Map<String, String>, reload: Int, container: AppContainer) {
    var data by remember(path) { mutableStateOf<JsonObject?>(null) }
    var busy by remember(path) { mutableStateOf(true) }
    var error by remember(path) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(path, query, reload, retry) {
        busy = true; error = null; data = null
        try { data = container.workspaceRepository.get(path, query) }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { busy = false }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (busy) Loading()
            ErrorNotice(error) { retry++ }
            data?.let { RecordDetails(it) }
        }
    }
}

@Composable
fun ExperimentResultsScreen(container: AppContainer, key: String, onBack: () -> Unit) {
    var reload by remember { mutableIntStateOf(0) }
    Page("Resultados del experimento", onBack, actions = { TextButton(onClick = { reload++ }) { Text("Actualizar") } }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RemotePanel("Mi variante", "experiments/my-variant/", mapOf("key" to key), reload, container)
            RemotePanel("Resultados", "experiments/${android.net.Uri.encode(key)}/results/", emptyMap(), reload, container)
        }
    }
}

@Composable
fun ProfileScreen(container: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<JsonObject?>(null) }
    var relations by remember { mutableStateOf<Map<String, List<JsonObject>>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var logoutPrompt by remember { mutableStateOf(false) }
    var relationError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload) {
        loading = true; error = null
        try { profile = container.workspaceRepository.get("auth/me/") }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
        try { relations = loadRelations(container.workspaceRepository, profileFields); relationError = null }
        catch (failure: Exception) { relationError = failure.userMessage() }
    }
    Page("Mi perfil", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorNotice(error) { reload++ }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (loading) Loading()
            profile?.let { user ->
                if (editing) {
                    ErrorNotice(relationError) { reload++ }
                    if (relationError == null) FormEditor(profileFields, user, relations, busy) { body ->
                        busy = true; error = null
                        scope.launch {
                            try { profile = container.workspaceRepository.update("auth/me/", body); editing = false; message = "Perfil actualizado." }
                            catch (failure: Exception) { error = failure.userMessage() }
                            finally { busy = false }
                        }
                    }
                    TextButton(enabled = !busy, onClick = { editing = false }) { Text("Cancelar edición") }
                } else {
                    RecordDetails(user)
                    Button(onClick = { editing = true }, enabled = !busy) { Text("Editar perfil") }
                    OutlinedButton(enabled = !busy, onClick = {
                        busy = true; error = null; message = null
                        scope.launch {
                            try { container.authRepository.me(); container.authRepository.verify(); message = "Tu sesión está vigente." }
                            catch (failure: Exception) { error = failure.userMessage() }
                            finally { busy = false }
                        }
                    }) { Text("Comprobar sesión") }
                }
            }
            OutlinedButton(enabled = !busy, onClick = { logoutPrompt = true }) { Text("Cerrar sesión") }
        }
    }
    if (logoutPrompt) AlertDialog(onDismissRequest = { logoutPrompt = false }, title = { Text("Cerrar sesión") },
        text = { Text("Los reportes pendientes se conservarán en este dispositivo y se enviarán cuando vuelvas a ingresar con la misma cuenta.") },
        confirmButton = { TextButton(onClick = { scope.launch { container.authRepository.logout() } }) { Text("Salir") } },
        dismissButton = { TextButton(onClick = { logoutPrompt = false }) { Text("Cancelar") } })
}

@Composable
fun RegisterScreen(container: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var created by rememberSaveable { mutableStateOf(false) }
    Page("Crear cuenta", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (created) {
                Text("Tu cuenta fue creada. Inicia sesión para continuar.", style = MaterialTheme.typography.titleLarge)
                Button(onClick = onBack) { Text("Ir al inicio de sesión") }
            } else {
                Text("Regístrate como trabajador de tu empresa.")
                ErrorNotice(error)
                FormEditor(registrationFields, null, emptyMap(), busy, "Crear cuenta") { body ->
                    busy = true; error = null
                    scope.launch {
                        try { container.authRepository.register(body); created = true }
                        catch (failure: Exception) { error = failure.userMessage() }
                        finally { busy = false }
                    }
                }
            }
        }
    }
}

@Composable
fun CompleteInspectionScreen(container: AppContainer, id: String, onBack: () -> Unit, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var checklist by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var findings by rememberSaveable { mutableStateOf("") }
    var answers by rememberSaveable { mutableStateOf("{}") }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(id, reload) {
        loading = true; error = null
        try {
            val inspection = container.workspaceRepository.get("inspections/$id/")
            val schedule = container.workspaceRepository.get("inspections/schedules/${inspection.text("schedule")}/")
            checklist = schedule.getAsJsonArray("checklist")?.mapIndexed { index, item ->
                if (item.isJsonObject) {
                    val obj = item.asJsonObject
                    val label = obj.text("label").ifBlank { obj.text("text") }.ifBlank { obj.text("question") }.ifBlank { "Punto ${index + 1}" }
                    obj.text("id").ifBlank { label } to label
                } else item.asString to item.asString
            }.orEmpty()
            if (!initialized) {
                findings = inspection.text("findings")
                answers = inspection.get("results")?.takeIf { it.isJsonObject }?.toString() ?: "{}"
                initialized = true
            }
            loaded = true
        } catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    val values = remember(answers) { JsonParser.parseString(answers).asJsonObject }
    Page("Completar inspección", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorNotice(error) { reload++ }
            if (loading) Loading()
            else if (loaded) {
                Text("Revisa cada punto y registra los hallazgos.", style = MaterialTheme.typography.titleMedium)
                checklist.forEach { (key, label) ->
                    Selection(label, values.text(key), listOf("" to "Sin revisar", "true" to "Conforme", "false" to "No conforme"), !busy) { value ->
                        answers = values.deepCopy().apply { if (value.isBlank()) remove(key) else addProperty(key, value.toBoolean()) }.toString()
                    }
                }
                if (checklist.isEmpty()) Text("Esta programación no tiene puntos de inspección. Puedes registrar los hallazgos.")
                OutlinedTextField(value = findings, onValueChange = { findings = it }, label = { Text("Hallazgos y observaciones") }, minLines = 4, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && checklist.all { values.text(it.first) in setOf("true", "false") }, modifier = Modifier.fillMaxWidth(), onClick = {
                    busy = true; error = null
                    scope.launch {
                        try {
                            container.workspaceRepository.action("inspections/$id/complete/", JsonObject().apply { addProperty("findings", findings.trim()); add("results", values) })
                            onDone()
                        } catch (failure: Exception) { error = failure.userMessage() }
                        finally { busy = false }
                    }
                }) { Text(if (busy) "Guardando…" else "Completar inspección") }
            }
        }
    }
}
