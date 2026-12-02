package pe.sst.app.requested.unit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import pe.sst.app.domain.AccessPolicy

class OperatorPermissionsTest {
    @Test fun operarioSoloPuedeCrearReportesYNoModificarRegistrosDeGestion() {
        val operario = AccessPolicy(role = "OPERARIO", userId = 2)
        val recursos = listOf("reports", "matrices", "entries", "items", "deliveries",
            "schedules", "inspections", "areas", "categories", "experiments")

        recursos.forEach { recurso ->
            assertEquals("Crear $recurso", recurso == "reports", operario.canCreate(recurso))
            assertFalse("Editar $recurso", operario.canEdit(recurso))
            assertFalse("Eliminar $recurso", operario.canDelete(recurso))
        }
    }
}
