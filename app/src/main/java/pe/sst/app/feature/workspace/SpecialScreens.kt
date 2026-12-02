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
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.launch
import pe.sst.app.AppContainer
import pe.sst.app.data.remote.userMessage

@Composable
fun MetricsScreen(container: AppContainer, onBack: () -> Unit) {
    if (!LocalAccess.current.canRead("metrics")) { AccessDenied(onBack); return }
    var days by rememberSaveable { mutableStateOf("90") }
    var reload by remember { mutableIntStateOf(0) }
    Page("Indicadores", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Selection("Periodo", days, listOf("7" to "Últimos 7 días", "30" to "Últimos 30 días", "90" to "Últimos 90 días", "365" to "Último año")) { days = it }
            TextButton(onClick = { reload++ }) { Text("Actualizar indicadores") }
            RemotePanel("Comparación con el periodo anterior", "metrics/compare/", mapOf("days" to days), reload, container)
            RemotePanel("Tiempo medio de resolución", "metrics/mttr/", mapOf("days" to days), reload, container)
            RemotePanel("Índices de accidentabilidad", "metrics/accident-rates/", mapOf("days" to days), reload, container)
            RemotePanel("Resumen de reportes · todos los periodos", "metrics/reports-summary/", emptyMap(), reload, container)
            RemotePanel("Cumplimiento de inspecciones", "metrics/inspection-compliance/", mapOf("days" to days), reload, container)
            RemotePanel("Cumplimiento del comité", "committee-compliance/", emptyMap(), reload, container)
            RemotePanel("Programa anual de capacitación", "training/summary/", emptyMap(), reload, container)
            RemotePanel("Trabajadores sin capacitación vigente", "training/pending/", emptyMap(), reload, container)
            RemotePanel("Trabajadores sin inducción", "training/inductions/pending/", emptyMap(), reload, container)
            RemotePanel("Señalización por área", "signs-summary/", emptyMap(), reload, container)
        }
    }
}

/** Read-only GET rendered as-is: summaries, progress, attendance or receipts. */
@Composable
fun InsightScreen(container: AppContainer, title: String, path: String, onBack: () -> Unit) {
    var reload by remember { mutableIntStateOf(0) }
    Page(title, onBack, actions = { TextButton(onClick = { reload++ }) { Text("Actualizar") } }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RemotePanel(title, path, emptyMap(), reload, container)
        }
    }
}

@Composable
private fun RemotePanel(title: String, path: String, query: Map<String, String>, reload: Int, container: AppContainer) {
    var data by remember(path) { mutableStateOf<JsonElement?>(null) }
    var busy by remember(path) { mutableStateOf(true) }
    var error by remember(path) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(path, query, reload, retry) {
        busy = true; error = null; data = null
        try { data = container.workspaceRepository.element(path, query) }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { busy = false }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (busy) Loading()
            ErrorNotice(error) { retry++ }
            data?.let { element ->
                when {
                    element.isJsonObject -> RecordDetails(element.asJsonObject)
                    element.isJsonArray && element.asJsonArray.size() == 0 -> Text("Sin registros", style = MaterialTheme.typography.bodyMedium)
                    element.isJsonArray -> element.asJsonArray.forEach { child ->
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (child.isJsonObject) RecordDetails(child.asJsonObject) else Text(displayValue(child))
                            }
                        }
                    }
                    else -> Text(displayValue(element))
                }
            }
        }
    }
}

@Composable
fun ExperimentResultsScreen(container: AppContainer, key: String, onBack: () -> Unit) {
    if (!LocalAccess.current.canRead("experiments")) { AccessDenied(onBack); return }
    var reload by remember { mutableIntStateOf(0) }
    Page("Resultados del experimento", onBack, actions = { TextButton(onClick = { reload++ }) { Text("Actualizar") } }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RemotePanel("Mi variante", "experiments/my-variant/", mapOf("key" to key), reload, container)
            RemotePanel("Resultados", "experiments/${android.net.Uri.encode(key)}/results/", emptyMap(), reload, container)
        }
    }
}

@Composable
fun ProfileScreen(container: AppContainer, onBack: () -> Unit, onPrivacy: () -> Unit, onNotifications: () -> Unit, onCompany: () -> Unit) {
    val access = LocalAccess.current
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
    var logoutAllPrompt by remember { mutableStateOf(false) }
    var relationError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload) {
        loading = true; error = null
        try { profile = container.workspaceRepository.get("auth/me/") }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
        try { relations = loadRelations(container.workspaceRepository, profileFields, access); relationError = null }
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
            HorizontalDivider()
            Text("Cuenta", style = MaterialTheme.typography.titleMedium)
            TextButton(enabled = !busy, onClick = onPrivacy) { Text("Privacidad y ubicación") }
            TextButton(enabled = !busy, onClick = onNotifications) { Text("Avisos y preferencias") }
            TextButton(enabled = !busy, onClick = onCompany) { Text("Datos de la empresa") }
            OutlinedButton(enabled = !busy, onClick = { logoutPrompt = true }) { Text("Cerrar sesión") }
            TextButton(enabled = !busy, onClick = { logoutAllPrompt = true }) { Text("Cerrar sesión en todos mis dispositivos", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (logoutPrompt) AlertDialog(onDismissRequest = { logoutPrompt = false }, title = { Text("Cerrar sesión") },
        text = { Text("Los reportes pendientes se conservarán en este dispositivo y se enviarán cuando vuelvas a ingresar con la misma cuenta.") },
        confirmButton = { TextButton(onClick = { scope.launch { container.authRepository.logout() } }) { Text("Salir") } },
        dismissButton = { TextButton(onClick = { logoutPrompt = false }) { Text("Cancelar") } })
    if (logoutAllPrompt) AlertDialog(onDismissRequest = { if (!busy) logoutAllPrompt = false }, title = { Text("Cerrar todas las sesiones") },
        text = { Text("Se cerrará tu sesión en este celular, en la web y en cualquier otro dispositivo. Úsalo si perdiste un equipo o sospechas que alguien usa tu cuenta.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            busy = true; error = null
            scope.launch {
                try { container.authRepository.logoutEverywhere() }
                catch (failure: Exception) { error = failure.userMessage(); logoutAllPrompt = false }
                finally { busy = false }
            }
        }) { Text("Cerrar todas") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { logoutAllPrompt = false }) { Text("Cancelar") } })
}

@Composable
fun RegisterScreen(container: AppContainer, onBack: () -> Unit, onRegisterCompany: () -> Unit) {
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
                Text("Regístrate como trabajador de tu empresa. Necesitas el RUC con el que tu empresa se dio de alta.")
                ErrorNotice(error)
                FormEditor(registrationFields, null, emptyMap(), busy, "Crear cuenta") { body ->
                    busy = true; error = null
                    scope.launch {
                        try { container.authRepository.register(body); created = true }
                        catch (failure: Exception) { error = failure.userMessage() }
                        finally { busy = false }
                    }
                }
                TextButton(enabled = !busy, onClick = onRegisterCompany) { Text("¿Tu empresa aún no está registrada? Regístrala") }
            }
        }
    }
}

@Composable
fun CompanyRegisterScreen(container: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var created by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Registrar empresa", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val company = created
            if (company != null) {
                Text("$company quedó registrada.", style = MaterialTheme.typography.titleLarge)
                Text("Tu cuenta es la del administrador. Inicia sesión para crear las áreas y las cuentas de supervisor y del comité de SST.")
                Button(onClick = onBack) { Text("Ir al inicio de sesión") }
            } else {
                Text("Crea la empresa y la cuenta de su administrador. Los trabajadores se registrarán después con el RUC.")
                ErrorNotice(error)
                FormEditor(companyRegistrationFields, null, emptyMap(), busy, "Registrar empresa") { body ->
                    busy = true; error = null
                    scope.launch {
                        try {
                            val response = container.authRepository.registerCompany(body)
                            created = response.getAsJsonObject("company")?.text("name")?.ifBlank { null } ?: body.text("name")
                        } catch (failure: Exception) { error = failure.userMessage() }
                        finally { busy = false }
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacyScreen(container: AppContainer, onBack: () -> Unit, requiredToReport: Boolean = false) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var revokePrompt by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        loading = true; error = null
        try { state = container.authRepository.privacy() }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    fun run(block: suspend () -> JsonObject) {
        busy = true; error = null
        scope.launch {
            try { state = block() }
            catch (failure: Exception) { error = failure.userMessage() }
            finally { busy = false }
        }
    }
    Page(if (requiredToReport) "Antes de reportar" else "Privacidad y ubicación", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ErrorNotice(error) { reload++ }
            if (loading) Loading()
            state?.let { privacy ->
                val accepted = privacy.text("accepted") == "true"
                val version = privacy.text("policy_version")
                Text("Política de privacidad · versión $version", style = MaterialTheme.typography.titleLarge)
                Text("Tus datos personales (nombre, DNI, teléfono, fotos y ubicación de los reportes) se usan solo para gestionar la seguridad y salud en el trabajo de tu empresa, según la Ley N° 29733. Puedes retirar tu consentimiento cuando quieras.")
                if (accepted) {
                    Text("Aceptaste esta política el ${privacy.text("granted_at").take(10)}.", color = MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Enviar mi ubicación en los reportes", style = MaterialTheme.typography.titleSmall)
                            Text("Si la apagas, el servidor no guarda coordenadas aunque el celular las tenga.", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = privacy.text("location_sharing") == "true", enabled = !busy,
                            onCheckedChange = { enabled -> run { container.authRepository.setLocationSharing(enabled) } })
                    }
                    if (requiredToReport) Text("Listo. Ya puedes registrar tu reporte.")
                    else OutlinedButton(enabled = !busy, onClick = { revokePrompt = true }) { Text("Retirar mi consentimiento", color = MaterialTheme.colorScheme.error) }
                } else {
                    if (requiredToReport) Text("Para registrar reportes necesitas aceptar la política vigente.", style = MaterialTheme.typography.titleSmall)
                    Button(enabled = !busy && version.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = { run { container.authRepository.acceptPrivacy(version) } }) {
                        Text(if (busy) "Guardando…" else "Acepto la política de privacidad")
                    }
                }
            }
        }
    }
    if (revokePrompt) AlertDialog(onDismissRequest = { revokePrompt = false }, title = { Text("Retirar consentimiento") },
        text = { Text("También se dejará de enviar tu ubicación. Para volver a reportar tendrás que aceptar la política otra vez.") },
        confirmButton = { TextButton(onClick = { revokePrompt = false; run { container.authRepository.revokePrivacy() } }) { Text("Retirar") } },
        dismissButton = { TextButton(onClick = { revokePrompt = false }) { Text("Cancelar") } })
}

@Composable
fun NotificationsScreen(container: AppContainer, onBack: () -> Unit, onPreferences: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var hasNext by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    fun load(next: Boolean = false) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val response = container.workspaceRepository.list("notifications/", if (next) page + 1 else 1, if (unreadOnly) mapOf("unread" to "true") else emptyMap())
                rows = if (next) (rows + response.results).distinctBy { it.text("id") } else response.results
                page = if (next) page + 1 else 1
                hasNext = response.next != null
            } catch (failure: Exception) { error = failure.userMessage() }
            finally { busy = false }
        }
    }
    fun mark(path: String) {
        busy = true; error = null
        scope.launch {
            try { container.workspaceRepository.action(path) }
            catch (failure: Exception) { error = failure.userMessage() }
            finally { busy = false; reload++ }
        }
    }
    LaunchedEffect(unreadOnly, reload) { load() }
    Page("Avisos", onBack, actions = {
        TextButton(enabled = !busy && rows.any { it.text("is_read") != "true" }, onClick = { mark("notifications/read-all/") }) { Text("Marcar todo") }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !unreadOnly, onClick = { unreadOnly = false }, label = { Text("Todos") })
                    FilterChip(selected = unreadOnly, onClick = { unreadOnly = true }, label = { Text("Sin leer") })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onPreferences) { Text("Preferencias") }
                }
            }
            item { ErrorNotice(error) { load() } }
            if (!busy && error == null && rows.isEmpty()) item {
                Text("No tienes avisos.", Modifier.padding(vertical = 32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(rows, key = { it.text("id") }) { row ->
                val unread = row.text("is_read") != "true"
                Card(onClick = { if (unread && !busy) mark("notifications/${row.text("id")}/read/") }, modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (unread) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(row.text("kind_display"), style = MaterialTheme.typography.labelMedium)
                        Text(row.text("title"), style = MaterialTheme.typography.titleMedium)
                        if (row.text("body").isNotBlank()) Text(row.text("body"), style = MaterialTheme.typography.bodyMedium)
                        Text(row.text("created_at").take(16).replace('T', ' ') + if (unread) " · toca para marcar como leído" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (busy) item { Loading() }
            if (hasNext && !busy) item { OutlinedButton(onClick = { load(true) }, modifier = Modifier.fillMaxWidth()) { Text("Cargar más") } }
        }
    }
}

@Composable
fun NotificationPreferencesScreen(container: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        loading = true; error = null
        try { prefs = container.workspaceRepository.notificationPreferences().map { it.asJsonObject } }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    Page("Preferencias de avisos", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorNotice(error) { reload++ }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (loading) Loading()
            Text("Elige qué avisos recibir y por qué canal. Las notificaciones push requieren que tu empresa las tenga configuradas.", style = MaterialTheme.typography.bodySmall)
            prefs.forEachIndexed { index, pref ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(pref.text("label"), style = MaterialTheme.typography.titleSmall)
                        listOf("in_app" to "En la app", "email" to "Correo", "push" to "Push").forEach { (key, label) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = pref.text(key) == "true", enabled = !busy, onCheckedChange = { checked ->
                                    prefs = prefs.toMutableList().also { it[index] = pref.deepCopy().apply { addProperty(key, checked) } }
                                    message = null
                                })
                                Text(label)
                            }
                        }
                    }
                }
            }
            if (prefs.isNotEmpty()) Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                busy = true; error = null
                scope.launch {
                    try {
                        val body = JsonArray().apply { prefs.forEach { pref ->
                            add(JsonObject().apply { listOf("kind", "in_app", "email", "push").forEach { key -> add(key, pref[key]) } })
                        } }
                        prefs = container.workspaceRepository.saveNotificationPreferences(body).map { it.asJsonObject }
                        message = "Preferencias guardadas."
                    } catch (failure: Exception) { error = failure.userMessage() }
                    finally { busy = false }
                }
            }) { Text(if (busy) "Guardando…" else "Guardar preferencias") }
        }
    }
}

@Composable
fun CompanyScreen(container: AppContainer, onBack: () -> Unit) {
    val access = LocalAccess.current
    val scope = rememberCoroutineScope()
    var company by remember { mutableStateOf<JsonObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        loading = true; error = null
        try { company = container.workspaceRepository.get("auth/company/") }
        catch (failure: Exception) { error = failure.userMessage() }
        finally { loading = false }
    }
    Page("Mi empresa", if (busy) null else onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ErrorNotice(error) { reload++ }
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (loading) Loading()
            company?.let { data ->
                if (editing) {
                    FormEditor(companyFields, data, emptyMap(), busy) { body ->
                        busy = true; error = null
                        scope.launch {
                            try { company = container.workspaceRepository.update("auth/company/", body); editing = false; message = "Datos de la empresa actualizados." }
                            catch (failure: Exception) { error = failure.userMessage() }
                            finally { busy = false }
                        }
                    }
                    TextButton(enabled = !busy, onClick = { editing = false }) { Text("Cancelar edición") }
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { RecordDetails(data) }
                    }
                    if (access.isManager) Button(enabled = !busy, onClick = { editing = true }) { Text("Editar datos") }
                    RemotePanel("Suscripción", "auth/company/subscription/", emptyMap(), reload, container)
                }
            }
        }
    }
}

@Composable
fun MyTrainingScreen(container: AppContainer, onBack: () -> Unit) {
    var reload by remember { mutableIntStateOf(0) }
    Page("Mis capacitaciones", onBack, actions = { TextButton(onClick = { reload++ }) { Text("Actualizar") } }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Tu inducción y las capacitaciones a las que asististe, con su vigencia.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            RemotePanel("Mi registro", "training/mine/", emptyMap(), reload, container)
            RemotePanel("Programa anual de la empresa", "training/summary/", emptyMap(), reload, container)
        }
    }
}

@Composable
fun CompleteInspectionScreen(container: AppContainer, id: String, onBack: () -> Unit, onDone: () -> Unit) {
    if (!LocalAccess.current.canAction("inspections", "complete")) { AccessDenied(onBack); return }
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
