package pe.sst.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Reporte guardado en el celular esperando subida.
 *
 * Todo reporte entra primero acá. Así la app nunca pierde un reporte por falta de señal
 * y el operario ve "guardado" de inmediato, sin esperar a la red.
 */
@Entity(tableName = "pending_reports")
data class PendingReport(
    @PrimaryKey val clientUuid: String,
    val kind: String,
    val severity: String,
    val description: String,
    val areaId: Int?,
    val categoryId: Int?,
    val latitude: Double?,
    val longitude: Double?,
    val photoPath: String?,
    val occurredAtIso: String,
    val formVariant: String,
    val attempts: Int = 0,
    val lastError: String? = null,
    val uploaded: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "-1") val ownerId: Int = -1,
    @androidx.room.ColumnInfo(defaultValue = "1") val retryable: Boolean = true,
    @androidx.room.ColumnInfo(defaultValue = "0") val anonymous: Boolean = false,
)

@Dao
interface PendingReportDao {

    @Insert
    suspend fun insert(report: PendingReport)

    @Query("SELECT * FROM pending_reports WHERE uploaded = 0 AND ownerId = :ownerId AND retryable = 1 ORDER BY occurredAtIso")
    suspend fun pending(ownerId: Int): List<PendingReport>

    @Query("SELECT * FROM pending_reports WHERE ownerId = :ownerId ORDER BY occurredAtIso DESC")
    fun observeAll(ownerId: Int): Flow<List<PendingReport>>

    @Query("SELECT COUNT(*) FROM pending_reports WHERE uploaded = 0 AND ownerId = :ownerId")
    fun observePendingCount(ownerId: Int): Flow<Int>

    @Query("UPDATE pending_reports SET uploaded = 1 WHERE clientUuid = :uuid")
    suspend fun markUploaded(uuid: String)

    @Query("UPDATE pending_reports SET attempts = attempts + 1, lastError = :error, retryable = :retryable WHERE clientUuid = :uuid")
    suspend fun markFailed(uuid: String, error: String?, retryable: Boolean)
    @Query("SELECT COUNT(*) FROM pending_reports WHERE ownerId = -1 AND uploaded = 0")
    fun observeLegacyCount(): Flow<Int>

    @Query("UPDATE pending_reports SET ownerId = :ownerId WHERE ownerId = -1 AND uploaded = 0")
    suspend fun claimLegacy(ownerId: Int)

    @Query("UPDATE pending_reports SET retryable = 1, lastError = NULL WHERE ownerId = :ownerId AND uploaded = 0")
    suspend fun retry(ownerId: Int)

    /** The server rejects a uuid already used by someone else; a fresh one makes it a new report. */
    @Query("UPDATE pending_reports SET clientUuid = :newUuid WHERE clientUuid = :oldUuid AND uploaded = 0")
    suspend fun replaceUuid(oldUuid: String, newUuid: String)
}

@Database(entities = [PendingReport::class], version = 3)
abstract class SstDatabase : RoomDatabase() {
    abstract fun pendingReports(): PendingReportDao
}
