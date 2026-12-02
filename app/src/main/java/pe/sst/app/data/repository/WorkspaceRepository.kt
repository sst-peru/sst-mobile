package pe.sst.app.data.repository

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import pe.sst.app.data.local.TokenStore
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.remote.Paginated
import retrofit2.HttpException

class WorkspaceRepository(
    private val api: ApiService,
    private val permissions: suspend () -> pe.sst.app.domain.AccessPolicy,
) {
    constructor(api: ApiService, tokens: TokenStore) : this(api, { tokens.permissions() })
    suspend fun list(path: String, page: Int = 1, filters: Map<String, String> = emptyMap()): Paginated<JsonObject> {
        requireRead(path)
        return api.list(path, filters + ("page" to page.toString()))
    }

    suspend fun all(path: String): List<JsonObject> {
        val rows = mutableListOf<JsonObject>()
        var page = 1
        do {
            val response = list(path, page++)
            rows.addAll(response.results)
        } while (response.next != null)
        return rows
    }

    suspend fun get(path: String, query: Map<String, String> = emptyMap()): JsonObject {
        requireRead(path)
        return api.get(path, query)
    }

    /** For read-only summaries that may answer with an object or a bare array. */
    suspend fun element(path: String, query: Map<String, String> = emptyMap()): JsonElement {
        requireRead(path)
        return api.getElement(path, query)
    }

    suspend fun unreadNotifications(): Int {
        requireRead("notifications/")
        return api.unreadNotifications()["unread"]?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
    }

    suspend fun notificationPreferences(): JsonArray {
        requireRead("notifications/")
        return api.notificationPreferences()
    }

    suspend fun saveNotificationPreferences(body: JsonArray): JsonArray {
        requireRead("notifications/")
        return api.saveNotificationPreferences(body)
    }

    suspend fun create(path: String, body: JsonObject): JsonObject {
        requirePermission(permissions().canCreate(resource(path)) && path == collection(path))
        return api.post(path, body)
    }

    suspend fun update(path: String, body: JsonObject, replace: Boolean = false): JsonObject {
        val access = permissions()
        if (path == "auth/me/") {
            requirePermission(access.isKnown && !replace && body.keySet().all {
                it in setOf("username", "email", "first_name", "last_name", "dni", "phone", "area")
            })
        } else if (path == "auth/company/") {
            requirePermission(access.isManager && !replace && body.keySet().all {
                it in setOf("name", "address", "worker_count", "daily_summary_hour", "evidence_retention_days")
            })
        } else {
            requirePermission(isDetail(path))
            val acknowledgement = resource(path) == "deliveries" && !replace &&
                body.keySet() == setOf("acknowledged") && body["acknowledged"]?.isJsonPrimitive == true &&
                body["acknowledged"].asJsonPrimitive.isBoolean && body["acknowledged"].asBoolean
            if (acknowledgement) {
                val row = get(path)
                requirePermission(access.canAcknowledge(row["worker"]?.takeUnless { it.isJsonNull }?.asInt))
            } else requirePermission(access.canEdit(resource(path)))
        }
        return if (replace) api.put(path, body) else api.patch(path, body)
    }

    suspend fun delete(path: String) {
        requirePermission(isDetail(path) && permissions().canDelete(resource(path)))
        val response = api.delete(path)
        if (!response.isSuccessful) throw HttpException(response)
    }

    suspend fun action(path: String, body: JsonObject = JsonObject()): JsonObject {
        val action = path.trimEnd('/').substringAfterLast('/')
        val detail = path.removeSuffix("$action/")
        val access = permissions()
        val target = isDetail(detail) || (action in collectionActions && detail == collection(path))
        requirePermission(target && access.canAction(resource(path), action))
        if (resource(path) == "measures" && action == "complete" && !access.isManager) {
            val row = get(detail)
            requirePermission(access.canCompleteMeasure(row["responsible"]?.takeUnless { it.isJsonNull }?.asInt))
        }
        return api.post(path, body)
    }

    private suspend fun requireRead(path: String) {
        requirePermission(if (path == "auth/me/") permissions().isKnown else permissions().canRead(resource(path)))
    }

    private val collectionActions = setOf("read-all")

    private fun requirePermission(allowed: Boolean) {
        check(allowed) { "Tu rol no permite realizar esta acción." }
    }

    private fun collection(path: String) = collections.keys.firstOrNull { path.startsWith(it) }
    private fun resource(path: String) = collections[collection(path)].orEmpty()
    private fun isDetail(path: String): Boolean {
        val prefix = collection(path) ?: return false
        val remainder = path.removePrefix(prefix).trimEnd('/')
        return remainder.isNotBlank() && '/' !in remainder && remainder !in setOf(".", "..")
    }

    // Order matters: nested collections must come before the collection that prefixes them.
    private val collections = linkedMapOf(
        "inspections/schedules/" to "schedules", "inspections/" to "inspections",
        "reports/" to "reports", "iperc/matrices/" to "matrices", "iperc/entries/" to "entries",
        "epp/items/" to "items", "epp/deliveries/" to "deliveries", "auth/areas/" to "areas",
        "auth/users/" to "users", "auth/company/" to "company",
        "categories/" to "categories", "experiments/" to "experiments", "metrics/" to "metrics",
        "accidents/" to "accidents", "corrective-measures/" to "measures", "occupational-diseases/" to "diseases",
        "training/sessions/" to "trainings", "training/inductions/" to "inductions", "training/drills/" to "drills",
        "training/summary/" to "trainings", "training/mine/" to "my-training", "training/pending/" to "training-pending",
        "risk-maps/" to "risk-maps", "signs-summary/" to "signs-summary", "signs/" to "signs",
        "documents/" to "documents", "document-versions/" to "versions",
        "sst-plans/" to "plans", "sst-plan-activities/" to "activities",
        "committee/members/" to "members", "committee/meetings/" to "meetings",
        "committee/agreements/" to "agreements", "committee/elections/" to "elections",
        "committee/candidates/" to "candidates", "committee/" to "committees", "committee-compliance/" to "committees",
        "contractors/documents/" to "contractor-docs", "contractors/" to "contractors", "work-permits/" to "permits",
        "agents/programs/" to "programs", "agents/measurements/" to "measurements",
        "notifications/" to "notifications", "audit-log/" to "audit",
    )
}
