package pe.sst.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.dataStore by preferencesDataStore(name = "sst_session")

/**
 * Guarda los tokens JWT. El refresh token dura 30 días a propósito: el operario puede
 * pasar varios días en obra o mina sin señal y no debería tener que volver a loguearse.
 */
class TokenStore(private val context: Context) {

    private val accessKey = stringPreferencesKey("access")
    private val refreshKey = stringPreferencesKey("refresh")
    private val userKey = stringPreferencesKey("user_id")
    private val roleKey = stringPreferencesKey("role")
    val permissions = context.dataStore.data.map {
        pe.sst.app.domain.AccessPolicy(it[roleKey], it[userKey]?.toIntOrNull())
    }
    suspend fun permissions() = permissions.first()
    val userIds = context.dataStore.data.map { it[userKey]?.toIntOrNull() }
    val session = context.dataStore.data.map { it[accessKey] != null }

    private val privacyKey = stringPreferencesKey("privacy_accepted")
    private val locationKey = stringPreferencesKey("location_sharing")

    /** null until the server has answered once: offline sessions are not blocked from reporting. */
    val privacyAccepted = context.dataStore.data.map { it[privacyKey]?.toBooleanStrictOrNull() }
    val locationSharing = context.dataStore.data.map { it[locationKey]?.toBooleanStrictOrNull() ?: true }

    suspend fun saveUser(id: Int, role: String, expectedAccess: String?, privacyAccepted: Boolean? = null, locationSharing: Boolean? = null) {
        context.dataStore.edit {
            if (it[accessKey] == expectedAccess && expectedAccess != null) {
                it[userKey] = id.toString()
                it[roleKey] = role
                privacyAccepted?.let { value -> it[privacyKey] = value.toString() }
                locationSharing?.let { value -> it[locationKey] = value.toString() }
            }
        }
    }

    suspend fun savePrivacy(accepted: Boolean, locationSharing: Boolean) {
        context.dataStore.edit {
            if (it[accessKey] != null) {
                it[privacyKey] = accepted.toString()
                it[locationKey] = locationSharing.toString()
            }
        }
    }
    data class Snapshot(val access: String?, val refresh: String?, val userId: Int?)
    suspend fun snapshot(): Snapshot = context.dataStore.data.first().let {
        Snapshot(it[accessKey], it[refreshKey], it[userKey]?.toIntOrNull())
    }
    suspend fun clearIfAccess(access: String) {
        context.dataStore.edit { if (it[accessKey] == access) it.clear() }
    }
    suspend fun userId(): Int? = context.dataStore.data.first()[userKey]?.toIntOrNull()

    private val variantKey = stringPreferencesKey("form_variant")

    suspend fun startSession(access: String, refresh: String, userId: Int, role: String, privacyAccepted: Boolean? = null, locationSharing: Boolean? = null) {
        context.dataStore.edit { prefs ->
            prefs.clear()
            prefs[accessKey] = access
            prefs[refreshKey] = refresh
            prefs[userKey] = userId.toString()
            prefs[roleKey] = role
            privacyAccepted?.let { prefs[privacyKey] = it.toString() }
            locationSharing?.let { prefs[locationKey] = it.toString() }
        }
    }

    suspend fun renew(expectedRefresh: String, access: String, refresh: String?): Boolean {
        var updated = false
        context.dataStore.edit { prefs ->
            if (prefs[refreshKey] == expectedRefresh) {
                prefs[accessKey] = access
                if (refresh != null) prefs[refreshKey] = refresh
                updated = true
            }
        }
        return updated
    }

    suspend fun clearIfRefresh(refresh: String) {
        context.dataStore.edit { if (it[refreshKey] == refresh) it.clear() }
    }

    suspend fun saveVariant(variant: String) {
        context.dataStore.edit { it[variantKey] = variant }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }

    suspend fun access(): String? = context.dataStore.data.first()[accessKey]

    suspend fun refresh(): String? = context.dataStore.data.first()[refreshKey]

    suspend fun variant(): String? = context.dataStore.data.first()[variantKey]

    /** Lectura síncrona para el interceptor de OkHttp, que no es suspend. */
    fun accessBlocking(): String? = runBlocking { access() }

    fun refreshBlocking(): String? = runBlocking { refresh() }
}
