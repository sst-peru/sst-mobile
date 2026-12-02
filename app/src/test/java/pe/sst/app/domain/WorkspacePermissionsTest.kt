package pe.sst.app.domain

import com.google.gson.JsonObject
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.repository.WorkspaceRepository

class WorkspacePermissionsTest {
    private val calls = mutableListOf<String>()
    private var worker = 2
    private var access = AccessPolicy("OPERARIO", 2)
    private val api = Proxy.newProxyInstance(ApiService::class.java.classLoader, arrayOf(ApiService::class.java)) { _, method, _ ->
        calls += method.name
        JsonObject().apply { addProperty("worker", worker) }
    } as ApiService
    private val repository = WorkspaceRepository(api) { access }

    private fun denied(block: suspend () -> Unit) {
        assertThrows(IllegalStateException::class.java) { runBlocking { block() } }
    }

    @Test fun operatorManagementWritesNeverReachApi() {
        val collections = listOf("iperc/matrices/", "iperc/entries/", "epp/items/", "epp/deliveries/", "inspections/", "inspections/schedules/", "auth/areas/", "categories/", "experiments/")
        collections.forEach {
            denied { repository.create(it, JsonObject()) }
            denied { repository.update("${it}1/", JsonObject(), true) }
            denied { repository.delete("${it}1/") }
        }
        denied { repository.update("reports/1/", JsonObject()) }
        denied { repository.delete("reports/1/") }
        assertTrue(calls.isEmpty())
    }

    @Test fun actionsCannotBeCalledThroughGenericCreateOrUpdate() {
        listOf("reports/1/close/", "reports/1/assign/", "inspections/1/complete/", "inspections/schedules/1/generate-next/").forEach {
            denied { repository.action(it) }
            denied { repository.create(it, JsonObject()) }
            denied { repository.update(it, JsonObject()) }
        }
        assertTrue(calls.isEmpty())
    }

    @Test fun ownAcknowledgementUsesNarrowPatch() = runBlocking {
        repository.update("epp/deliveries/5/", JsonObject().apply { addProperty("acknowledged", true) })
        assertEquals(listOf("get", "patch"), calls)
    }

    @Test fun anotherWorkersAcknowledgementIsRejectedBeforePatch() {
        worker = 3
        denied { repository.update("epp/deliveries/5/", JsonObject().apply { addProperty("acknowledged", true) }) }
        assertEquals(listOf("get"), calls)
    }

    @Test fun acknowledgementCannotSmuggleOtherChangesOrBeUndone() {
        denied { repository.update("epp/deliveries/5/", JsonObject().apply { addProperty("acknowledged", true); addProperty("quantity", 99) }) }
        denied { repository.update("epp/deliveries/5/", JsonObject().apply { addProperty("acknowledged", false) }) }
        assertTrue(calls.isEmpty())
    }

    @Test fun profileCannotEscalateRoleOrChangeCompany() {
        listOf("role", "company", "is_staff", "is_superuser").forEach { field ->
            denied { repository.update("auth/me/", JsonObject().apply { addProperty(field, "ADMIN") }) }
        }
        assertTrue(calls.isEmpty())
    }

    @Test fun permissionsAreCheckedAgainForEveryWrite() = runBlocking {
        access = AccessPolicy("SUPERVISOR", 3)
        repository.create("inspections/", JsonObject())
        access = AccessPolicy("OPERARIO", 2)
        denied { repository.create("inspections/", JsonObject()) }
        assertEquals(listOf("post"), calls)
    }

    @Test fun invalidPathsAreRejectedEvenForAdmin() {
        access = AccessPolicy("ADMIN", 1)
        listOf("unknown/", "https://other.test/reports/", "auth/me/", "reports/../").forEach { path ->
            denied { repository.delete(path) }
        }
        assertTrue(calls.isEmpty())
    }
}
