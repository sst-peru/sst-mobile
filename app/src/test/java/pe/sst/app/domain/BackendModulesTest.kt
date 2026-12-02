package pe.sst.app.domain

import com.google.gson.JsonObject
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import pe.sst.app.data.remote.ApiService
import pe.sst.app.data.repository.WorkspaceRepository
import pe.sst.app.feature.workspace.*

/** Modules added to sst-api after the first mobile release: permissions, routes and forms. */
class BackendModulesTest {
    private val operator = AccessPolicy("OPERARIO", 2)
    private val supervisor = AccessPolicy("SUPERVISOR", 3)
    private val calls = mutableListOf<String>()
    private var responsible = 2
    private var access = operator
    private val api = Proxy.newProxyInstance(ApiService::class.java.classLoader, arrayOf(ApiService::class.java)) { _, method, _ ->
        calls += method.name
        JsonObject().apply { addProperty("responsible", responsible) }
    } as ApiService
    private val repository = WorkspaceRepository(api) { access }

    private fun denied(block: suspend () -> Unit) {
        assertThrows(IllegalStateException::class.java) { runBlocking { block() } }
    }

    @Test fun everyCatalogResourceHasAUniqueKeyAndARepositoryRoute() = runBlocking {
        assertEquals(ResourceCatalog.all.size, ResourceCatalog.all.map { it.key }.toSet().size)
        access = AccessPolicy("ADMIN", 1)
        ResourceCatalog.all.forEach { resource ->
            if (access.canRead(resource.key)) repository.list(resource.path)
            else denied { repository.list(resource.path) }
        }
        assertTrue(calls.isNotEmpty())
    }

    @Test fun everyResourceBelongsToAHomeGroupAndRelationsExist() {
        val keys = ResourceCatalog.all.map { it.key }.toSet()
        ResourceCatalog.all.forEach { resource ->
            assertTrue(resource.key, resource.group in Groups.ordered)
            (resource.fields + resource.filters).mapNotNull { it.relation }.forEach { assertTrue("${resource.key} → $it", it in keys) }
        }
    }

    @Test fun operatorRegistersAccidentsAndPermitsButCannotManageThem() {
        listOf("accidents", "permits").forEach {
            assertTrue(operator.canCreate(it))
            assertFalse(operator.canEdit(it))
            assertFalse(operator.canDelete(it))
        }
        listOf("trainings", "documents", "meetings", "contractors", "signs", "programs").forEach {
            assertTrue(it, operator.canRead(it))
            assertFalse(it, operator.canCreate(it))
        }
    }

    @Test fun sensitiveRegistersAreManagerOnly() {
        listOf("diseases", "users", "audit", "training-pending", "signs-summary").forEach {
            assertFalse(it, operator.canRead(it))
            assertTrue(it, supervisor.canRead(it))
        }
        assertFalse(supervisor.canCreate("audit"))
        assertFalse(supervisor.canCreate("risk-maps"))
    }

    @Test fun mandatoryRecordsAreNeverDeletedFromTheApp() {
        listOf("accidents", "inductions", "users").forEach { assertFalse(it, AccessPolicy("ADMIN", 1).canDelete(it)) }
        assertTrue(supervisor.canDelete("trainings"))
    }

    @Test fun legalSeparationOfDutiesInActions() {
        listOf("investigate", "notify-mtpe", "close").forEach {
            assertFalse(operator.canAction("accidents", it))
            assertTrue(supervisor.canAction("accidents", it))
        }
        assertTrue(operator.canAction("documents", "acknowledge"))
        assertFalse(operator.canAction("permits", "authorize"))
        assertTrue(operator.canCompleteMeasure(2))
        assertFalse(operator.canCompleteMeasure(5))
        assertTrue(supervisor.canCompleteMeasure(5))
    }

    @Test fun nestedCollectionsResolveToTheirOwnRules() {
        // contractors/documents/ must not be treated as a contractor id called "documents".
        denied { repository.delete("contractors/documents/1/") }
        denied { repository.create("committee/members/", JsonObject()) }
        denied { repository.create("training/inductions/", JsonObject()) }
        assertTrue(calls.isEmpty())
    }

    @Test fun onlyWhitelistedCollectionActionsAreAllowed() = runBlocking {
        repository.action("notifications/read-all/")
        repository.action("notifications/7/read/")
        access = supervisor
        denied { repository.action("reports/close/") }
        assertEquals(listOf("post", "post"), calls)
    }

    @Test fun measureCompletionChecksTheResponsibleBeforePosting() = runBlocking {
        repository.action("corrective-measures/4/complete/")
        assertEquals(listOf("get", "post"), calls)
        calls.clear(); responsible = 9
        denied { repository.action("corrective-measures/4/complete/") }
        assertEquals(listOf("get"), calls)
        denied { repository.action("corrective-measures/4/verify/") }
    }

    @Test fun companyDataIsEditableOnlyByManagersAndOnlyItsOwnFields() = runBlocking {
        denied { repository.update("auth/company/", JsonObject().apply { addProperty("name", "Otra") }) }
        access = supervisor
        denied { repository.update("auth/company/", JsonObject().apply { addProperty("ruc", "20123456789") }) }
        denied { repository.update("auth/company/", JsonObject().apply { addProperty("plan", "PREMIUM") }) }
        repository.update("auth/company/", JsonObject().apply { addProperty("worker_count", 30) })
        assertEquals(listOf("patch"), calls)
    }

    @Test fun permitAuthorizationSendsTheChecklistAsAnObject() {
        val authorize = ResourceCatalog.get("permits").actions.first { it.name == "authorize" }
        val row = JsonObject().apply {
            addProperty("status", "SOLICITADO")
            add("required_conditions", com.google.gson.JsonArray().apply { add("Arnés inspeccionado"); add("Área señalizada") })
            add("checklist", JsonObject().apply { addProperty("Arnés inspeccionado", true) })
        }
        val fields = authorize.fields(row)
        assertEquals(listOf("Arnés inspeccionado", "Área señalizada"), fields.map { it.key })
        assertEquals(listOf("true", "false"), fields.map { it.initial })
        val form = JsonObject().apply { addProperty("Arnés inspeccionado", true); addProperty("Área señalizada", true) }
        assertEquals(form, authorize.body(row, form).getAsJsonObject("checklist"))
        assertTrue(authorize.visible(row, supervisor))
        assertFalse(authorize.visible(row, operator))
    }

    @Test fun rucFollowsTheServerRules() {
        assertNull(rucError("20123456789"))
        assertNull(rucError("10456789012"))
        assertNotNull(rucError("2012345678"))
        assertNotNull(rucError("30123456789"))
        assertNotNull(rucError("20-12345678"))
        val fields = registrationFields.filter { it.key == "company_ruc" }
        assertTrue(validateFields(fields, JsonObject().apply { addProperty("company_ruc", "123") }, emptyMap()).containsKey("company_ruc"))
        assertFalse(registrationFields.any { it.key == "company" })
    }

    @Test fun multiSelectionRequiresKnownRecords() {
        val fields = listOf(Field("workers", "Asistentes", InputType.MULTI, true, relation = "users"))
        val users = mapOf("users" to listOf(JsonObject().apply { addProperty("id", 4) }, JsonObject().apply { addProperty("id", 5) }))
        assertTrue(validateFields(fields, JsonObject().apply { addProperty("workers", "") }, users).containsKey("workers"))
        assertTrue(validateFields(fields, JsonObject().apply { addProperty("workers", "4,9") }, users).containsKey("workers"))
        assertTrue(validateFields(fields, JsonObject().apply { addProperty("workers", "4,5") }, users).isEmpty())
    }
}
