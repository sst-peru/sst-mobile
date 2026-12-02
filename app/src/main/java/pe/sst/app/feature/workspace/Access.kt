package pe.sst.app.feature.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pe.sst.app.domain.AccessPolicy

val LocalAccess = staticCompositionLocalOf { AccessPolicy() }

@Composable
fun AccessDenied(onBack: () -> Unit) {
    Page("Acceso restringido", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Lock, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(20.dp))
            Text("Esta opción no está disponible", style = MaterialTheme.typography.titleLarge)
            Text("Tu cuenta no tiene permisos para realizar esta acción.", Modifier.padding(vertical = 12.dp))
            Button(onClick = onBack) { Text("Volver") }
        }
    }
}
