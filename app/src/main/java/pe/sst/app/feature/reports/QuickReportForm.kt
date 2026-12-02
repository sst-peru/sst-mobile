@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package pe.sst.app.feature.reports

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Variante "rapido" del experimento: tres pasos y listo.
 *
 * Paso 1: ¿acto o condición?  Paso 2: categoría (iconos grandes).  Paso 3: foto y enviar.
 * La descripción escrita es opcional a propósito: con guantes y casco, escribir es la
 * barrera que hace que el operario no reporte.
 */
@Composable
fun QuickReportForm(
    state: NewReportState,
    viewModel: NewReportViewModel,
    onCancel: () -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(1) }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("REPORTAR UN PELIGRO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("Paso $step de 3 · ${when (step) { 1 -> "Identifica"; 2 -> "Clasifica"; else -> "Registra" }}", modifier = Modifier.padding(top = 8.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { step / 3f }, modifier = Modifier.fillMaxWidth().height(6.dp))
        pe.sst.app.feature.workspace.ErrorNotice(state.error)
        if (state.catalogError != null) Text("No pudimos cargar los catálogos. Puedes continuar sin categoría.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        when (step) {
            1 -> {
                Text(
                    "¿Qué viste?",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
                BigChoice("Una condición insegura", "Algo del ambiente: piso mojado, cable pelado, andamio roto") {
                    viewModel.onKind("CONDICION")
                    step = 2
                }
                BigChoice("Un acto inseguro", "Algo que alguien está haciendo mal: sin casco, sin arnés") {
                    viewModel.onKind("ACTO")
                    step = 2
                }
            }

            2 -> {
                Text(
                    "¿De qué tipo?",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
                val options = state.categories.filter { it.kind == state.kind }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(options) { category ->
                        BigChoice(category.name, null) {
                            viewModel.onCategory(category.id)
                            step = 3
                        }
                    }
                }
                OutlinedButton(onClick = { step = 3 }, modifier = Modifier.fillMaxWidth()) {
                    Text("No estoy seguro, continuar")
                }
            }

            3 -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(
                    "Registra lo que viste",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
                PhotoPicker(
                    photoPath = state.photoPath,
                    onPhoto = viewModel::onPhoto,
                    onLocation = viewModel::onLocation,
                    shareLocation = state.shareLocation,
                )
                Text("¿Qué tan grave es?", modifier = Modifier.padding(top = 20.dp, bottom = 6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("BAJA", "MEDIA", "ALTA", "CRITICA").forEach { level ->
                        FilterChip(
                            selected = state.severity == level,
                            onClick = { viewModel.onSeverity(level) },
                            label = { Text(if (level == "CRITICA") "Crítica" else level.lowercase().replaceFirstChar(Char::uppercase)) },
                        )
                    }
                }
                AnonymousOption(state.anonymous, !state.saving, viewModel::onAnonymous)
                Button(
                    onClick = viewModel::save,
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(56.dp),
                ) {
                    Text(if (state.saving) "Guardando…" else "Guardar reporte")
                }
                Text(
                    "Si no hay señal, el reporte se guarda en el celular y se envía solo cuando vuelva la conexión.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }

        OutlinedButton(
            onClick = { if (step > 1) step-- else onCancel() },
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) {
            Text(if (step > 1) "Atrás" else "Cancelar")
        }
    }
}

@Composable
private fun BigChoice(title: String, subtitle: String?, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        onClick = onClick,
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)) }
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
