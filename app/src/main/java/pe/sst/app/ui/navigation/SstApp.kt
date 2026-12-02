package pe.sst.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import pe.sst.app.AppContainer
import pe.sst.app.feature.auth.LoginScreen
import pe.sst.app.feature.reports.NewReportScreen
import pe.sst.app.feature.workspace.*
import pe.sst.app.sync.ReportSyncWorker

@Composable
fun SstApp(container: AppContainer) {
    val signedIn by container.tokenStore.session.collectAsState(initial = null)
    val access by container.tokenStore.permissions.collectAsState(initial = pe.sst.app.domain.AccessPolicy())
    val context = LocalContext.current
    if (signedIn == null) { Loading(); return }
    // Recreate the entire back stack on login/logout, including expired refresh tokens.
    key(signedIn) {
        val nav = rememberNavController()
        val back: () -> Unit = { nav.popBackStack(); Unit }
        LaunchedEffect(signedIn) {
            if (signedIn == true) {
                ReportSyncWorker.enqueue(context)
                try { container.authRepository.me() }
                catch (error: Exception) { if (error is kotlinx.coroutines.CancellationException) throw error }
                container.authRepository.refreshVariant()
            }
        }
        CompositionLocalProvider(LocalAccess provides access) {
        NavHost(navController = nav, startDestination = if (signedIn == true) "home" else "login") {
            composable("login") { LoginScreen(container, onLoggedIn = {}, onRegister = { nav.navigate("register") }) }
            composable("register") { RegisterScreen(container, back, onRegisterCompany = { nav.navigate("register-company") }) }
            composable("register-company") { CompanyRegisterScreen(container, back) }
            composable("home") {
                HomeScreen(container, onResource = { nav.navigate("resources/$it") }, onMetrics = { nav.navigate("metrics") },
                    onProfile = { nav.navigate("profile") }, onNewReport = { nav.navigate("new-report") },
                    onNotifications = { nav.navigate("notifications") }, onMyTraining = { nav.navigate("my-training") },
                    onPrivacy = { nav.navigate("privacy") })
            }
            composable("new-report") {
                // Unknown (never synced) consent does not block: an offline worker must still be able to report.
                val privacyAccepted by container.tokenStore.privacyAccepted.collectAsState(initial = null)
                when {
                    !access.canCreate("reports") -> AccessDenied(back)
                    privacyAccepted == false -> PrivacyScreen(container, back, requiredToReport = true)
                    else -> NewReportScreen(container, onDone = back, onCancel = back)
                }
            }
            composable("metrics") { MetricsScreen(container, back) }
            composable("profile") {
                ProfileScreen(container, back, onPrivacy = { nav.navigate("privacy") },
                    onNotifications = { nav.navigate("notification-preferences") }, onCompany = { nav.navigate("company") })
            }
            composable("privacy") { PrivacyScreen(container, back) }
            composable("notifications") { NotificationsScreen(container, back, onPreferences = { nav.navigate("notification-preferences") }) }
            composable("notification-preferences") { NotificationPreferencesScreen(container, back) }
            composable("company") { CompanyScreen(container, back) }
            composable("my-training") { MyTrainingScreen(container, back) }
            composable("view/{title}/{path}") { entry ->
                InsightScreen(container, entry.arguments?.getString("title").orEmpty(), entry.arguments?.getString("path")!!, back)
            }
            composable("resources/{resource}") { entry ->
                val resource = ResourceCatalog.get(entry.arguments?.getString("resource")!!)
                ResourceListScreen(container, resource, back,
                    onOpen = { nav.navigate("detail/${resource.key}/${Uri.encode(it)}") },
                    onCreate = { nav.navigate(if (resource.key == "reports") "new-report" else "create/${resource.key}") })
            }
            composable("create/{resource}") { entry ->
                ResourceEditScreen(container, ResourceCatalog.get(entry.arguments?.getString("resource")!!), null, back, back)
            }
            composable("detail/{resource}/{id}") { entry ->
                val key = entry.arguments?.getString("resource")!!
                val id = entry.arguments?.getString("id")!!
                ResourceDetailScreen(container, ResourceCatalog.get(key), id, back,
                    onEdit = { nav.navigate("edit/$key/${Uri.encode(id)}") },
                    onResults = { nav.navigate("results/${Uri.encode(id)}") },
                    onComplete = { nav.navigate("complete/${Uri.encode(id)}") },
                    onView = { path, title -> nav.navigate("view/${Uri.encode(title)}/${Uri.encode(path)}") })
            }
            composable("edit/{resource}/{id}") { entry ->
                val key = entry.arguments?.getString("resource")!!
                ResourceEditScreen(container, ResourceCatalog.get(key), entry.arguments?.getString("id"), back,
                    onSaved = {
                        // An experiment key can change; return to its collection after editing.
                        if (key == "experiments") nav.popBackStack("resources/$key", false) else nav.popBackStack()
                    })
            }
            composable("results/{key}") { entry -> ExperimentResultsScreen(container, entry.arguments?.getString("key")!!, back) }
            composable("complete/{id}") { entry -> CompleteInspectionScreen(container, entry.arguments?.getString("id")!!, back, back) }
        }
    }
    }
}
