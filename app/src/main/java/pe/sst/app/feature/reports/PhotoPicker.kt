package pe.sst.app.feature.reports

import android.Manifest
import android.content.Context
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

@Composable
fun PhotoPicker(photoPath: String?, onPhoto: (String?) -> Unit, onLocation: (Double?, Double?) -> Unit) {
    val context = LocalContext.current
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) requestLocation(context, onLocation)
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val path = pendingPath
        if (success && path != null) {
            onPhoto(path)
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        } else path?.let { File(it).delete() }
        pendingPath = null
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
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (photoPath == null) "Tomar foto" else "Tomar otra foto") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (photoPath != null) AsyncImage(
            model = File(photoPath), contentDescription = "Evidencia del hallazgo", contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(200.dp).padding(top = 12.dp),
        ) else Text("Agrega una foto del peligro para facilitar su revisión.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
    }
}

private fun requestLocation(context: Context, onLocation: (Double?, Double?) -> Unit) {
    try {
        LocationServices.getFusedLocationProviderClient(context).lastLocation
            .addOnSuccessListener { onLocation(it?.latitude, it?.longitude) }
            .addOnFailureListener { onLocation(null, null) }
    } catch (_: SecurityException) { onLocation(null, null) }
}
