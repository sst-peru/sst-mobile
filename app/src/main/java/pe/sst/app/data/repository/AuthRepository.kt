package pe.sst.app.data.repository

import com.google.gson.JsonObject
import pe.sst.app.data.local.TokenStore
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.remote.LoginRequest
import pe.sst.app.data.remote.UserDto
import retrofit2.HttpException

class AuthRepository(
    private val api: ApiService,
    private val tokens: TokenStore,
) {

    suspend fun login(username: String, password: String): UserDto {
        val response = api.login(LoginRequest(username, password))
        tokens.startSession(response.access, response.refresh, response.user.id, response.user.role,
            response.user.hasAcceptedPrivacyPolicy, response.user.locationSharing)
        return response.user
    }

    suspend fun refreshVariant() {
        try {
            val owner = tokens.userId()
            val variant = api.myVariant().variant
            if (tokens.userId() == owner) tokens.saveVariant(variant)
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            // An inactive experiment or no network leaves the cached/default variant usable.
        }
    }

    /** Public sign-up always joins an existing company as OPERARIO; the server ignores any role. */
    suspend fun register(body: JsonObject): UserDto {
        require(body.keySet().all { it in workerRegistrationKeys }) {
            "El registro solo permite crear una cuenta de operario."
        }
        return api.register(body)
    }

    /** Creates the company and its ADMIN account together. */
    suspend fun registerCompany(body: JsonObject): JsonObject {
        require(body.keySet().all { it in companyRegistrationKeys }) { "El registro de empresa tiene campos no permitidos." }
        return api.registerCompany(body)
    }

    suspend fun requestPasswordReset(email: String) {
        val response = api.passwordReset(JsonObject().apply { addProperty("email", email.trim()) })
        if (!response.isSuccessful) throw HttpException(response)
    }

    suspend fun verify() {
        val access = tokens.access() ?: error("Inicia sesión para continuar.")
        api.verify(pe.sst.app.data.remote.VerifyRequest(access))
    }

    suspend fun isLoggedIn(): Boolean = tokens.access() != null

    suspend fun currentVariant(): String = tokens.variant() ?: "rapido"

    suspend fun logout() = tokens.clear()

    /** Ends the session on every device; this one is cleared locally right after. */
    suspend fun logoutEverywhere() {
        val response = api.logoutAll()
        if (!response.isSuccessful) throw HttpException(response)
        tokens.clear()
    }

    suspend fun me(): UserDto {
        val access = tokens.access()
        val user = api.me()
        tokens.saveUser(user.id, user.role, access, user.hasAcceptedPrivacyPolicy, user.locationSharing)
        return user
    }

    suspend fun privacy(): JsonObject = api.privacy().also { rememberPrivacy(it) }

    suspend fun acceptPrivacy(policyVersion: String): JsonObject =
        api.acceptPrivacy(JsonObject().apply {
            addProperty("source", "ANDROID")
            addProperty("accept_policy_version", policyVersion)
        }).also { rememberPrivacy(it) }

    /** Revoking consent also turns location off on the server. */
    suspend fun revokePrivacy(): JsonObject = api.revokePrivacy().also { rememberPrivacy(it) }

    suspend fun setLocationSharing(enabled: Boolean): JsonObject =
        api.updatePrivacy(JsonObject().apply { addProperty("location_sharing", enabled) }).also { rememberPrivacy(it) }

    private suspend fun rememberPrivacy(state: JsonObject) {
        val accepted = state["accepted"]?.takeIf { it.isJsonPrimitive }?.asBoolean ?: return
        val location = state["location_sharing"]?.takeIf { it.isJsonPrimitive }?.asBoolean ?: return
        tokens.savePrivacy(accepted, location)
    }

    private companion object {
        val workerRegistrationKeys = setOf("username", "email", "first_name", "last_name", "dni", "phone",
            "password", "password_confirm", "company_ruc")
        val companyRegistrationKeys = setOf("name", "ruc", "address", "worker_count", "username", "email",
            "first_name", "last_name", "dni", "phone", "password", "password_confirm")
    }
}
