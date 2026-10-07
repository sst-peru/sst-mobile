package pe.sst.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import pe.sst.app.data.local.TokenStore
import pe.sst.app.data.remote.userMessage
import retrofit2.HttpException
import java.util.Locale
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import pe.sst.app.data.local.PendingReport
import pe.sst.app.data.local.PendingReportDao
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.remote.AreaDto
import pe.sst.app.data.remote.CategoryDto
import pe.sst.app.data.remote.ReportDto
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ReportRepository(
    private val api: ApiService,
    private val dao: PendingReportDao,
    private val tokens: TokenStore,
) {

    fun observeLocal(): Flow<List<PendingReport>> = tokens.userIds.flatMapLatest { dao.observeAll(it ?: -2) }

    fun observePendingCount(): Flow<Int> = tokens.userIds.flatMapLatest { dao.observePendingCount(it ?: -2) }

    /** Guarda el reporte en el celular. La subida la hace el worker de sincronización. */
    suspend fun enqueue(report: PendingReport) {
        val owner = tokens.userId() ?: error("Conéctate e inicia sesión antes de guardar reportes.")
        dao.insert(report.copy(ownerId = owner))
    }

    fun observeLegacyCount() = dao.observeLegacyCount()

    suspend fun claimLegacy() {
        val owner = tokens.userId() ?: error("Inicia sesión para recuperar tus reportes.")
        dao.claimLegacy(owner)
    }

    suspend fun retryPending() { tokens.userId()?.let { dao.retry(it) } }

    suspend fun remoteReports(status: String? = null): List<ReportDto> =
        allPages { api.reports(status, it) }

    suspend fun areas(): List<AreaDto> = allPages { api.areas(it) }

    suspend fun categories(): List<CategoryDto> = allPages { api.categories(it) }

    /**
     * Sube los reportes pendientes. Devuelve true si no quedan reintentos automáticos.
     *
     * Un fallo de red deja el reporte en la cola para el siguiente intento; un rechazo del
     * servidor (400) también queda registrado con su error, para no reintentar en bucle
     * algo que nunca va a pasar.
     */
    suspend fun syncPending(): Boolean {
        val owner = tokens.userId() ?: return true
        val pending = dao.pending(owner)
        var allOk = true
        for (report in pending) {
            if (tokens.userId() != owner) return false
            try {
                api.createReport(
                    owner = pe.sst.app.data.remote.SessionOwner(owner),
                    clientUuid = report.clientUuid.toPart(),
                    kind = report.kind.toPart(),
                    severity = report.severity.toPart(),
                    description = report.description.toPart(),
                    occurredAt = report.occurredAtIso.toPart(),
                    formVariant = report.formVariant.toPart(),
                    syncedOffline = "true".toPart(),
                    area = report.areaId?.toString()?.toPart(),
                    category = report.categoryId?.toString()?.toPart(),
                    latitude = report.latitude?.let { String.format(Locale.US, "%.6f", it).toPart() },
                    longitude = report.longitude?.let { String.format(Locale.US, "%.6f", it).toPart() },
                    photo = report.photoPath?.let { path ->
                        val file = File(path)
                        check(file.exists()) { "No se encuentra la foto guardada del reporte." }
                        MultipartBody.Part.createFormData(
                            "photo",
                            file.name,
                            file.asRequestBody("image/jpeg".toMediaTypeOrNull()),
                        )
                    },
                )
                dao.markUploaded(report.clientUuid)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                val retryable = error is java.io.IOException || (error is HttpException && (error.code() == 401 || error.code() == 429 || error.code() >= 500))
                dao.markFailed(report.clientUuid, error.userMessage(), retryable)
                if (retryable) allOk = false
                if (error is HttpException && error.code() == 401) return true
            }
        }
        return allOk
    }

    private suspend fun <T> allPages(load: suspend (Int) -> pe.sst.app.data.remote.Paginated<T>): List<T> {
        val result = mutableListOf<T>()
        var page = 1
        do {
            val response = load(page++)
            result.addAll(response.results)
        } while (response.next != null)
        return result
    }

    private fun String.toPart(): RequestBody =
        toRequestBody("text/plain".toMediaTypeOrNull())
}
