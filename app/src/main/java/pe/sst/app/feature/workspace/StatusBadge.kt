package pe.sst.app.feature.workspace

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun StatusBadge(value: String, display: String? = null) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) = when (value) {
        "CRITICA", "ALTA", "VENCIDA", "MORTAL", "INCAPACITANTE", "NO_CUMPLIDO", "ANULADO", "FALTANTE", "DETERIORADA", "CONFIRMADA" ->
            colors.errorContainer to colors.onErrorContainer
        "CERRADO", "REALIZADA", "VIGENTE", "BAJA", "VERIFICADA", "IMPLEMENTADA", "CUMPLIDO", "EJECUTADA", "AUTORIZADO", "BUENO", "LEVE" ->
            colors.primaryContainer to colors.onPrimaryContainer
        "MEDIA", "PENDIENTE", "EN_PROCESO", "EN_INVESTIGACION", "SOLICITADO", "PROGRAMADA", "BORRADOR", "SOSPECHA", "REGISTRADO" ->
            colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    val label = display?.takeIf { it.isNotBlank() } ?: when (value) {
        "CRITICA" -> "Crítica"
        "CONDICION" -> "Condición insegura"
        "ACTO" -> "Acto inseguro"
        else -> value.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)
    }
    Surface(color = background, contentColor = foreground, shape = MaterialTheme.shapes.small) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
    }
}
