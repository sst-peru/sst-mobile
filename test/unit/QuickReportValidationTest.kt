package pe.sst.app.requested.unit

import org.junit.Assert.assertNull
import org.junit.Test
import pe.sst.app.domain.reportValidation

class QuickReportValidationTest {
    @Test fun reporteRapidoPermiteGuardarSinCatalogosNiUbicacion() {
        val error = reportValidation(
            kind = "CONDICION", severity = "MEDIA", variant = "rapido", description = "",
            areaId = null, categoryId = null, latitude = null, longitude = null,
        )

        assertNull("El reporte rápido debe funcionar sin datos opcionales.", error)
    }
}
