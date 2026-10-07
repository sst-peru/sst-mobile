package pe.sst.app.data.remote

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

fun Throwable.userMessage(): String {
    if (this is CancellationException) throw this
    if (this is HttpException) {
        val details = runCatching {
            JsonParser.parseString(response()?.errorBody()?.string().orEmpty()).messages()
        }.getOrNull().orEmpty()
        return when (code()) {
            401 -> "Tu sesión venció o las credenciales no son válidas. Vuelve a ingresar."
            403 -> "No tienes permisos para esta operación."
            404 -> "El registro ya no está disponible."
            in 500..599 -> "El servidor no pudo completar la operación. Inténtalo nuevamente."
            else -> details.ifBlank { "No se pudo completar la solicitud (${code()})." }
        }
    }
    return if (this is IOException) "No se pudo conectar al servidor. Revisa tu conexión e inténtalo nuevamente."
    else message ?: "No se pudo completar la operación."
}

private fun JsonElement.messages(): String = when {
    isJsonNull -> ""
    isJsonArray -> asJsonArray.joinToString("\n") { it.messages() }
    isJsonObject -> asJsonObject.entrySet().joinToString("\n") { (key, value) ->
        if (key == "detail" || key == "non_field_errors") value.messages()
        else "${key.replace('_', ' ')}: ${value.messages()}"
    }
    else -> asString
}
