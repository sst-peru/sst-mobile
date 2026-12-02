package pe.sst.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pe.sst.app.AppContainer
import pe.sst.app.data.remote.userMessage
import pe.sst.app.feature.workspace.ErrorNotice

@Composable
fun LoginScreen(container: AppContainer, onLoggedIn: () -> Unit, onRegister: () -> Unit) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var resetOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun signIn() {
        if (loading || username.isBlank() || password.isBlank()) return
        loading = true; error = null
        scope.launch {
            try { container.authRepository.login(username.trim(), password); onLoggedIn() }
            catch (failure: Exception) { error = failure.userMessage() }
            finally { loading = false }
        }
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.HealthAndSafety, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                Text("SST", style = MaterialTheme.typography.titleLarge)
                Text("EN CAMPO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Card(shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123F38), Color(0xFF096F61)))).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(color = Color(0xFF315F51), shape = MaterialTheme.shapes.small) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.VerifiedUser, null, Modifier.size(16.dp), tint = Color(0xFFBCEAD8))
                            Text("SEGURIDAD Y SALUD", style = MaterialTheme.typography.labelSmall, color = Color(0xFFDCF4EB))
                        }
                    }
                    Text("Tu seguridad.\nLa de todos.", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Text("Identifica peligros, reporta a tiempo\ny vuelve seguro a casa.", style = MaterialTheme.typography.bodyLarge, color = Color(0xFFC8E5DB))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Bienvenido de nuevo", style = MaterialTheme.typography.headlineSmall)
                Text("Ingresa con tu cuenta de trabajo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = username, onValueChange = { username = it; error = null }, label = { Text("Usuario") }, singleLine = true, enabled = !loading,
                    leadingIcon = { Icon(Icons.Outlined.PersonOutline, null) }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password, onValueChange = { password = it; error = null }, label = { Text("Contraseña") }, singleLine = true, enabled = !loading,
                    leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                    trailingIcon = { IconButton(onClick = { showPassword = !showPassword }) { Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (showPassword) "Ocultar contraseña" else "Mostrar contraseña") } },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { signIn() }), modifier = Modifier.fillMaxWidth())
                ErrorNotice(error)
                Button(onClick = ::signIn, enabled = !loading && username.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp)) {
                    if (loading) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)) }
                    Text(if (loading) "Ingresando…" else "Ingresar")
                    if (!loading) { Spacer(Modifier.width(10.dp)); Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp)) }
                }
                TextButton(onClick = { resetOpen = true }, enabled = !loading, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("¿Olvidaste tu contraseña?") }
                TextButton(onClick = onRegister, enabled = !loading, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("¿Eres nuevo? Crea tu cuenta") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Outlined.CloudDone, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Tus reportes te acompañan, incluso sin señal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (resetOpen) PasswordResetDialog(container) { resetOpen = false }
}

@Composable
private fun PasswordResetDialog(container: AppContainer, onDismiss: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text("Recuperar contraseña") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (sent) Text("Si el correo está registrado, te llegará un enlace para elegir una nueva contraseña. Revisa también la carpeta de spam.")
            else {
                Text("Escribe el correo de tu cuenta.")
                OutlinedTextField(value = email, onValueChange = { email = it; error = null }, label = { Text("Correo electrónico") }, singleLine = true,
                    enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                ErrorNotice(error)
            }
        }
    }, confirmButton = {
        if (sent) TextButton(onClick = onDismiss) { Text("Entendido") }
        else TextButton(enabled = !busy && email.isNotBlank(), onClick = {
            if (!email.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) { error = "Ingresa un correo válido."; return@TextButton }
            busy = true; error = null
            scope.launch {
                try { container.authRepository.requestPasswordReset(email); sent = true }
                catch (failure: Exception) { error = failure.userMessage() }
                finally { busy = false }
            }
        }) { Text(if (busy) "Enviando…" else "Enviar enlace") }
    }, dismissButton = { if (!sent) TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") } })
}
