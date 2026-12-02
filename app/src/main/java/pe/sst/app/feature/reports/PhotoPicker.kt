package pe.sst.app.feature.reports

import android.Manifest
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.sst.app.data.remote.userMessage

@Composable
fun PhotoPicker(photoPath: String?, onPhoto: (String?) -> Unit, onLocation: (Double?, Double?) -> Unit, shareLocation: Boolean = true) {
    val context = LocalContext.current
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) requestLocation(context, onLocation)
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val path = pendingPath
        if (success && path != null) {
            onPhoto(path)
            // The worker can turn location off in Privacidad; then the app does not even ask for it.
            if (shareLocation) locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        } else path?.let { File(it).delete() }
        pendingPath = null
    }
    val choosePicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            importing = true
            error = null
            scope.launch {
                try {
                    val file = withContext(Dispatchers.IO) { copySelectedPhoto(context, uri) }
                    onPhoto(file.absolutePath)
                    // A gallery image does not establish where the incident occurred.
                    onLocation(null, null)
                } catch (failure: Exception) {
                    error = failure.userMessage()
                } finally {
                    importing = false
                }
            }
        }
    }
    Column {
        Button(onClick = {
            error = null
            val directory = File(context.filesDir, "reportes").apply { mkdirs() }
            val file = File(directory, "reporte_${java.util.UUID.randomUUID()}.jpg")
            pendingPath = file.absolutePath
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                takePicture.launch(uri)
            } catch (failure: Exception) { error = "No se pudo abrir la cámara. Puedes enviar el reporte sin foto."; pendingPath = null }
        }, enabled = !importing, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (photoPath == null) "Tomar foto" else "Tomar otra foto") }
        OutlinedButton(onClick = {
            error = null
            choosePicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
            Text(if (importing) "Copiando imagen…" else "Elegir imagen")
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (photoPath != null) AsyncImage(
            model = File(photoPath), contentDescription = "Evidencia del hallazgo", contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(200.dp).padding(top = 12.dp),
        ) else Text("Agrega una foto del peligro para facilitar su revisión.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
    }
}

private fun copySelectedPhoto(context: Context, uri: Uri): File {
    val mime = context.contentResolver.getType(uri)
    require(mime?.startsWith("image/") == true) { "Selecciona un archivo de imagen." }
    val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        ?: error("No se reconoce el formato de la imagen.")
    val directory = File(context.filesDir, "reportes").apply { mkdirs() }
    val file = File(directory, "reporte_${java.util.UUID.randomUUID()}.$extension")
    try {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("No se pudo abrir la imagen seleccionada.")
        input.use { source -> file.outputStream().use { target -> source.copyTo(target) } }
        require(file.length() > 0) { "La imagen seleccionada está vacía." }
        return file
    } catch (failure: Exception) {
        file.delete()
        throw failure
    }
}

private fun requestLocation(context: Context, onLocation: (Double?, Double?) -> Unit) {
    try {
        LocationServices.getFusedLocationProviderClient(context).lastLocation
            .addOnSuccessListener { onLocation(it?.latitude, it?.longitude) }
            .addOnFailureListener { onLocation(null, null) }
    } catch (_: SecurityException) { onLocation(null, null) }
}
