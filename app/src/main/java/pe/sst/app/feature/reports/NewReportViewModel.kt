package pe.sst.app.feature.reports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.sst.app.AppContainer
import pe.sst.app.data.local.PendingReport
import pe.sst.app.data.remote.userMessage
import pe.sst.app.data.remote.AreaDto
import pe.sst.app.data.remote.CategoryDto
import pe.sst.app.sync.ReportSyncWorker
import java.time.Instant
import java.util.UUID

data class NewReportState(
    val variant: String = "rapido",
    val initializing: Boolean = true,
    val kind: String = "CONDICION",
    val severity: String = "MEDIA",
    val description: String = "",
    val areaId: Int? = null,
    val categoryId: Int? = null,
    val photoPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val anonymous: Boolean = false,
    val shareLocation: Boolean = true,
    val areas: List<AreaDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val catalogError: String? = null,
)

class NewReportViewModel(
    application: Application,
    private val container: AppContainer,
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(NewReportState())
    val state: StateFlow<NewReportState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            kotlinx.coroutines.withTimeoutOrNull(2500) { container.authRepository.refreshVariant() }
            val shareLocation = container.tokenStore.locationSharing.first()
            _state.update { it.copy(variant = container.authRepository.currentVariant(), shareLocation = shareLocation, initializing = false) }
            // Los catálogos pueden fallar sin señal: el formulario rápido funciona sin ellos.
            runCatching { container.reportRepository.areas() }
                .onSuccess { areas -> _state.update { it.copy(areas = areas) } }
                .onFailure { error -> _state.update { it.copy(catalogError = error.userMessage()) } }
            runCatching { container.reportRepository.categories() }
                .onSuccess { cats -> _state.update { it.copy(categories = cats) } }
                .onFailure { error -> _state.update { it.copy(catalogError = error.userMessage()) } }
        }
    }

    fun onKind(value: String) = _state.update { it.copy(kind = value, categoryId = null) }
    fun onSeverity(value: String) = _state.update { it.copy(severity = value) }
    fun onDescription(value: String) = _state.update { it.copy(description = value) }
    fun onArea(value: Int?) = _state.update { it.copy(areaId = value) }
    fun onCategory(value: Int?) = _state.update { it.copy(categoryId = value) }
    fun onPhoto(path: String?) = _state.update { it.copy(photoPath = path) }
    fun onLocation(lat: Double?, lon: Double?) =
        _state.update { if (it.shareLocation) it.copy(latitude = lat, longitude = lon) else it }
    fun onAnonymous(value: Boolean) = _state.update { it.copy(anonymous = value) }

    /**
     * Guarda el reporte en el celular y dispara la sincronización.
     *
     * Nunca esperamos a la red para decirle al operario que su reporte quedó registrado:
     * eso es justo lo que hace que deje de reportar.
     */
    fun save() {
        val current = _state.value
        if (current.saving || current.saved) return
        val validation = pe.sst.app.domain.reportValidation(current.kind, current.severity, current.variant,
            current.description, current.areaId, current.categoryId, current.latitude, current.longitude)
            ?: when {
                current.areaId != null && current.areas.none { it.id == current.areaId } -> "Selecciona un área disponible."
                current.categoryId != null && current.categories.none { it.id == current.categoryId && it.kind == current.kind } -> "La categoría no corresponde al tipo de peligro."
                else -> null
            }
        if (validation != null) { _state.update { it.copy(error = validation) }; return }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                container.reportRepository.enqueue(
                    PendingReport(
                        clientUuid = UUID.randomUUID().toString(),
                        kind = current.kind,
                        severity = current.severity,
                        description = current.description.trim(),
                        areaId = current.areaId,
                        categoryId = current.categoryId,
                        latitude = current.latitude,
                        longitude = current.longitude,
                        photoPath = current.photoPath,
                        occurredAtIso = Instant.now().toString(),
                        formVariant = current.variant,
                        anonymous = current.anonymous,
                    )
                )
                ReportSyncWorker.enqueue(getApplication())
                _state.update { it.copy(saving = false, saved = true) }
            } catch (error: Exception) {
                _state.update { it.copy(saving = false, error = error.userMessage()) }
            }
        }
    }

    companion object {
        fun factory(application: Application, container: AppContainer) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    NewReportViewModel(application, container) as T
            }
    }
}
