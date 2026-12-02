package pe.sst.app.requested.unit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.sst.app.domain.AccessPolicy
import pe.sst.app.feature.workspace.ResourceCatalog

/**
 * US43 — Menú según mi rol (sst-report, sección 3.2, EP01).
 * Dado un operario, el menú solo ofrece reportar, reportes, EPP y consultas, más lo que el
 * backend le permite registrar en campo: accidentes, permisos de trabajo y la recepción de
 * documentos del SGSST.
 * Prueba la política y el catálogo reales que consume HomeScreen, sin renderizar la UI.
 */
class US43RoleMenuTest {
    @Test fun operarioVeReportesEppYConsultasSinOpcionesDeGestion() {
        // Dado que el usuario autenticado tiene rol operario.
        val operario = AccessPolicy(role = "OPERARIO", userId = 2)

        // Cuando el inicio selecciona sus módulos con el catálogo real de la app.
        val modulosVisibles = ResourceCatalog.all
            .filter { operario.showInHome(it.key) }
            .map { it.key }
            .toSet()

        // Entonces conserva reportes, EPP y consultas de riesgos e inspecciones.
        assertEquals(
            "US43: el operario no debe ver módulos de gestión en el inicio.",
            setOf("reports", "matrices", "entries", "items", "deliveries", "inspections",
                "accidents", "permits", "documents"),
            modulosVisibles,
        )
        listOf("users", "audit", "diseases", "experiments", "areas", "categories").forEach {
            assertFalse("US43: $it es un módulo de gestión.", it in modulosVisibles)
        }
        assertTrue("US43: debe estar disponible Reportar un peligro.", operario.canCreate("reports"))
        assertFalse("US43: no debe mostrarse Indicadores del equipo.", operario.canRead("metrics"))
    }
}
