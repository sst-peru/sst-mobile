package pe.sst.app.requested.unit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pe.sst.app.domain.reportValidation

class LongReportValidationTest {
    @Test fun reporteLargoExigeAreaCategoriaYDescripcionAntesDeGuardar() {
        fun validar(area: Int?, categoria: Int?, descripcion: String) = reportValidation(
            kind = "ACTO", severity = "ALTA", variant = "largo", description = descripcion,
            areaId = area, categoryId = categoria, latitude = null, longitude = null,
        )

        assertEquals("Selecciona el área del hallazgo.", validar(null, 1, "Sin casco"))
        assertEquals("Selecciona la categoría del peligro.", validar(2, null, "Sin casco"))
        assertEquals("Describe el hallazgo antes de continuar.", validar(2, 1, "   "))
        assertNull(validar(2, 1, "Trabajador sin casco en zona de carga"))
    }
}
