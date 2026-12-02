package pe.sst.app.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import pe.sst.app.data.local.TokenStore
import retrofit2.HttpException

/** Serializes refresh rotation: concurrent 401s reuse the token already refreshed. */
class AuthInterceptor(
    private val tokens: TokenStore,
    private val refreshService: () -> ApiService,
) : Interceptor {
    private val refreshLock = Any()
    private val publicPaths = setOf("login", "register", "register-company", "refresh", "verify", "password-reset")

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (publicPaths.any { original.url.encodedPath.endsWith("/auth/$it/") }) {
            return chain.proceed(original)
        }
        val session = runBlocking { tokens.snapshot() }
        val owner = session.userId
        val requiredOwner = original.tag(SessionOwner::class.java)
        if (requiredOwner != null && requiredOwner.id != owner) throw java.io.IOException("La cuenta activa cambió. La subida se retomará con la cuenta original.")
        val access = session.access
        val request = original.newBuilder().apply {
            if (access != null) header("Authorization", "Bearer $access")
        }.build()
        val response = chain.proceed(request)
        if (response.code != 401 || access == null) return response
        val newAccess = synchronized(refreshLock) {
            val current = runBlocking { tokens.snapshot() }
            if (current.userId != owner) null
            else if (current.access != access) current.access
            else {
                val refresh = current.refresh
                if (refresh == null) {
                    runBlocking { tokens.clearIfAccess(access) }
                    null
                } else try {
                    runBlocking {
                        val renewed = refreshService().refresh(RefreshRequest(refresh))
                        if (tokens.renew(refresh, renewed.access, renewed.refresh)) renewed.access else null
                    }
                } catch (error: Exception) {
                    // A temporary network/server failure must not erase an offline session.
                    if (error is HttpException && error.code() in setOf(400, 401)) {
                        runBlocking { tokens.clearIfRefresh(refresh) }
                    } else if (error is java.io.IOException ||
                        (error is HttpException && (error.code() == 429 || error.code() >= 500))) {
                        response.close()
                        throw java.io.IOException("No se pudo renovar la sesión. Inténtalo nuevamente.", error)
                    }
                    null
                }
            }
        } ?: return response
        response.close()
        val retried = chain.proceed(original.newBuilder().header("Authorization", "Bearer $newAccess").build())
        if (retried.code == 401) runBlocking { tokens.clearIfAccess(newAccess) }
        return retried
    }
}
