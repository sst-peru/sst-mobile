package pe.sst.app.data.repository

import com.google.gson.JsonObject
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.remote.Paginated
import retrofit2.HttpException

class WorkspaceRepository(private val api: ApiService) {
    suspend fun list(path: String, page: Int = 1, filters: Map<String, String> = emptyMap()): Paginated<JsonObject> =
        api.list(path, filters + ("page" to page.toString()))

    suspend fun all(path: String): List<JsonObject> {
        val rows = mutableListOf<JsonObject>()
        var page = 1
        do {
            val response = list(path, page++)
            rows.addAll(response.results)
        } while (response.next != null)
        return rows
    }

    suspend fun get(path: String, query: Map<String, String> = emptyMap()) = api.get(path, query)
    suspend fun create(path: String, body: JsonObject) = api.post(path, body)
    suspend fun update(path: String, body: JsonObject, replace: Boolean = false) =
        if (replace) api.put(path, body) else api.patch(path, body)
    suspend fun delete(path: String) {
        val response = api.delete(path)
        if (!response.isSuccessful) throw HttpException(response)
    }
    suspend fun action(path: String, body: JsonObject = JsonObject()) = api.post(path, body)
}
