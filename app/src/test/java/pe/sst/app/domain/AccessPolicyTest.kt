package pe.sst.app.domain

import org.junit.Assert.*
import org.junit.Test

class AccessPolicyTest {
    private val resources = listOf("reports", "matrices", "entries", "items", "deliveries", "schedules", "inspections", "areas", "categories", "experiments")

    @Test fun operatorCanOnlyCreateReportsAndCannotEditOrDelete() {
        val access = AccessPolicy("OPERARIO", 2)
        resources.forEach {
            assertEquals(it, it == "reports", access.canCreate(it))
            assertFalse(it, access.canEdit(it))
            assertFalse(it, access.canDelete(it))
        }
        assertFalse(access.canRead("metrics"))
        assertFalse(access.showInHome("experiments"))
        assertFalse(access.showInHome("areas"))
        assertTrue(access.showInHome("deliveries"))
    }

    @Test fun unverifiedOrUnknownSessionsHaveNoPermissions() {
        listOf(AccessPolicy(), AccessPolicy("ADMIN"), AccessPolicy(null, 2), AccessPolicy("admin", 2), AccessPolicy("OTHER", 2)).forEach { access ->
            resources.forEach {
                assertFalse(access.canRead(it))
                assertFalse(access.canCreate(it))
                assertFalse(access.canEdit(it))
                assertFalse(access.canDelete(it))
            }
            assertFalse(access.canAcknowledge(2))
        }
    }

    @Test fun managersCanManageOperationsButOnlyAdminCanManageConfiguration() {
        listOf("SUPERVISOR", "COMITE").forEach { role ->
            val access = AccessPolicy(role, 3)
            assertTrue(access.canCreate("inspections"))
            assertTrue(access.canEdit("reports"))
            assertTrue(access.canRead("metrics"))
            listOf("areas", "categories", "experiments").forEach { assertFalse(access.canCreate(it)) }
        }
        resources.forEach { assertTrue(AccessPolicy("ADMIN", 1).canCreate(it)) }
        assertFalse(AccessPolicy("ADMIN", 1).canCreate("unknown"))
    }

    @Test fun onlyRecipientCanAcknowledgeDelivery() {
        val access = AccessPolicy("OPERARIO", 2)
        assertTrue(access.canAcknowledge(2))
        assertFalse(access.canAcknowledge(3))
        assertFalse(access.canAcknowledge(null))
    }

    @Test fun managementActionsAreDeniedToOperators() {
        val actions = listOf("reports" to "assign", "reports" to "close", "reports" to "change-status", "schedules" to "generate-next", "inspections" to "complete")
        actions.forEach { (resource, action) ->
            assertFalse(AccessPolicy("OPERARIO", 2).canAction(resource, action))
            assertTrue(AccessPolicy("SUPERVISOR", 3).canAction(resource, action))
        }
        assertFalse(AccessPolicy("ADMIN", 1).canAction("reports", "unknown"))
    }
}
