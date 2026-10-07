package pe.sst.app.data.repository

import pe.sst.app.data.local.TokenStore
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.remote.LoginRequest
import pe.sst.app.data.remote.UserDto

class AuthRepository(
    private val api: ApiService,
    private val tokens: TokenStore,
) {

    suspend fun login(username: String, password: String): UserDto {
        val response = api.login(LoginRequest(username, password))
        tokens.startSession(response.access, response.refresh, response.user.id)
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

    suspend fun register(body: com.google.gson.JsonObject) = api.register(body)

    suspend fun verify() {
        val access = tokens.access() ?: error("Inicia sesión para continuar.")
        api.verify(pe.sst.app.data.remote.VerifyRequest(access))
    }

    suspend fun isLoggedIn(): Boolean = tokens.access() != null

    suspend fun currentVariant(): String = tokens.variant() ?: "rapido"

    suspend fun logout() = tokens.clear()

    suspend fun me(): UserDto {
        val access = tokens.access()
        val user = api.me()
        tokens.saveUser(user.id, access)
        return user
    }
}
