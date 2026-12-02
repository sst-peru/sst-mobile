package pe.sst.app.feature.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import pe.sst.app.AppContainer
import pe.sst.app.data.remote.userMessage

fun resourceIcon(key: String): ImageVector = when (key) {
    "reports" -> Icons.AutoMirrored.Outlined.Assignment
    "matrices" -> Icons.Outlined.GridView
    "entries" -> Icons.Outlined.HealthAndSafety
    "items" -> Icons.Outlined.Construction
    "deliveries" -> Icons.Outlined.Inventory2
    "inspections" -> Icons.Outlined.FactCheck
    "schedules" -> Icons.Outlined.EventNote
    "areas" -> Icons.Outlined.Business
    "categories" -> Icons.Outlined.Category
    "experiments" -> Icons.Outlined.Science
    "accidents" -> Icons.Outlined.PersonalInjury
    "measures" -> Icons.Outlined.TaskAlt
    "diseases" -> Icons.Outlined.MedicalServices
    "programs", "measurements" -> Icons.Outlined.Sensors
    "risk-maps" -> Icons.Outlined.Map
    "signs" -> Icons.Outlined.Signpost
    "trainings", "inductions" -> Icons.Outlined.School
    "drills" -> Icons.AutoMirrored.Outlined.DirectionsRun
    "documents", "versions" -> Icons.Outlined.Description
    "plans", "activities" -> Icons.Outlined.CalendarMonth
    "committees", "members", "meetings", "agreements", "elections", "candidates" -> Icons.Outlined.Groups
    "contractors", "contractor-docs" -> Icons.Outlined.Handshake
    "permits" -> Icons.Outlined.VerifiedUser
    "users" -> Icons.Outlined.ManageAccounts
    "audit" -> Icons.Outlined.History
    else -> Icons.Outlined.Dashboard
}

@Composable
fun HomeScreen(
    container: AppContainer, onResource: (String) -> Unit, onMetrics: () -> Unit, onProfile: () -> Unit, onNewReport: () -> Unit,
    onNotifications: () -> Unit, onMyTraining: () -> Unit, onPrivacy: () -> Unit,
) {
    val access = LocalAccess.current
    var name by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var demo by remember { mutableStateOf(false) }
    var unread by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val pending by remember { container.reportRepository.observePendingCount() }.collectAsState(initial = 0)
    val privacyAccepted by container.tokenStore.privacyAccepted.collectAsState(initial = null)
    LaunchedEffect(reload) {
        try {
            val user = container.authRepository.me()
            name = user.firstName.ifBlank { user.username }
            company = user.companyName.orEmpty()
            demo = user.companyIsDemo == true
            error = null
        } catch (failure: Exception) { error = failure.userMessage() }
        // The badge is a convenience: without network it simply stays hidden.
        unread = runCatching { container.workspaceRepository.unreadNotifications() }.getOrDefault(0)
    }
    Page("SST · En campo", actions = {
        IconButton(onClick = onNotifications) {
            BadgedBox(badge = { if (unread > 0) Badge { Text(if (unread > 99) "99+" else unread.toString()) } }) {
                Icon(Icons.Outlined.Notifications, "Avisos")
            }
        }
        IconButton(onClick = onProfile) { Icon(Icons.Outlined.AccountCircle, "Mi perfil") }
    }, bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Outlined.Home, null) }, label = { Text("Inicio") })
            if (access.canRead("reports")) NavigationBarItem(selected = false, onClick = { onResource("reports") }, icon = { Icon(Icons.AutoMirrored.Outlined.Assignment, null) }, label = { Text("Reportes") })
            NavigationBarItem(selected = false, onClick = onProfile, icon = { Icon(Icons.Outlined.PersonOutline, null) }, label = { Text("Mi perfil") })
        }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                        Text(access.label, Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text("TU ESPACIO DE TRABAJO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (name.isBlank()) "Trabajemos seguros." else "Hola, $name", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.headlineLarge)
                Text(company.ifBlank { "La seguridad empieza contigo." }, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (demo) Text("Empresa de demostración: los datos son de prueba.", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
            }
            if (privacyAccepted == false) item {
                OutlinedCard(onClick = onPrivacy, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.PrivacyTip, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("Acepta la política de privacidad", style = MaterialTheme.typography.titleSmall)
                            Text("Es necesaria para registrar reportes.", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Outlined.ChevronRight, null)
                    }
                }
            }
            if (access.canCreate("reports")) item {
                Card(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123F38), Color(0xFF096F61)))).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.HealthAndSafety, null, Modifier.size(34.dp), tint = Color(0xFF9FE1CB))
                        Text("Un reporte puede\nevitar un accidente.", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text("¿Viste algo inseguro? Regístralo aquí,\nincluso cuando no tengas conexión.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFC8E5DB))
                        Button(onClick = onNewReport, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 54.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD1AC), contentColor = Color(0xFF48290F))) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reportar un peligro")
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(20.dp))
                        }
                    }
                }
            }
            item { ErrorNotice(error) { reload++ } }
            if (pending > 0) item {
                OutlinedCard(onClick = { onResource("reports") }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.CloudUpload, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("$pending reporte(s) por enviar", style = MaterialTheme.typography.titleSmall)
                            Text("Guardados en este dispositivo", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Outlined.ChevronRight, null)
                    }
                }
            }
            if (access.canRead("my-training")) item {
                OutlinedCard(onClick = onMyTraining, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(Icons.Outlined.School, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) { Text("Mis capacitaciones", style = MaterialTheme.typography.titleMedium); Text("Inducción y vigencias", style = MaterialTheme.typography.bodySmall) }
                        Icon(Icons.Outlined.ChevronRight, null)
                    }
                }
            }
            if (access.canRead("metrics")) item {
                OutlinedCard(onClick = onMetrics, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(Icons.Outlined.Insights, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) { Text("Indicadores del equipo", style = MaterialTheme.typography.titleMedium); Text("Reportes, accidentes, inspecciones, comité y capacitación", style = MaterialTheme.typography.bodySmall) }
                        Icon(Icons.Outlined.ChevronRight, null)
                    }
                }
            }
            item {
                Text(if (access.isManager) "Gestión de seguridad" else "Tu seguridad al día", style = MaterialTheme.typography.titleLarge)
                Text(if (access.isManager) "Accede a las herramientas de tu equipo." else "Consulta los riesgos y tus equipos de protección.", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Groups.ordered.forEach { group ->
                val resources = ResourceCatalog.all.filter { it.group == group && access.showInHome(it.key) }
                if (resources.isNotEmpty()) item(key = group) {
                    Text(group, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                items(resources.chunked(2), key = { pair -> pair.joinToString { it.key } }) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { resource ->
                        Card(onClick = { onResource(resource.key) }, modifier = Modifier.weight(1f).heightIn(min = 128.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) { Icon(resourceIcon(resource.key), null, Modifier.padding(10.dp).size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                                Text(resource.title, style = MaterialTheme.typography.titleMedium)
                                Text(if (access.canEdit(resource.key)) "Gestionar" else "Consultar", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                }
            }
        }
    }
}
