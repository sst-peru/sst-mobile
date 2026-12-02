package pe.sst.app.domain

import com.google.gson.JsonObject
import org.junit.Assert.*
import org.junit.Test
import pe.sst.app.feature.workspace.*

class ValidationTest {
    private fun values(vararg pairs: Pair<String, String>) = JsonObject().apply { pairs.forEach { addProperty(it.first, it.second) } }

    @Test fun quickReportWorksOfflineWithoutCatalogsOrPhoto() {
        assertNull(reportValidation("CONDICION", "MEDIA", "rapido", "", null, null, null, null))
    }

    @Test fun longReportRequiresAreaCategoryAndDescription() {
        assertNotNull(reportValidation("CONDICION", "MEDIA", "largo", "", null, null, null, null))
        assertNotNull(reportValidation("CONDICION", "MEDIA", "largo", "Piso mojado", 2, null, null, null))
        assertNotNull(reportValidation("CONDICION", "MEDIA", "largo", "  ", 2, 1, null, null))
        assertNull(reportValidation("CONDICION", "MEDIA", "largo", "Piso mojado", 2, 1, null, null))
    }

    @Test fun invalidEnumsAndGpsAreRejected() {
        assertNotNull(reportValidation("OTRO", "MEDIA", "rapido", "", null, null, null, null))
        assertNotNull(reportValidation("ACTO", "EXTREMA", "rapido", "", null, null, null, null))
        listOf(Double.NaN to 1.0, 91.0 to 1.0, 1.0 to 181.0, 1.0 to null).forEach { (lat, lon) ->
            assertNotNull(reportValidation("ACTO", "MEDIA", "rapido", "", null, null, lat, lon))
        }
    }

    @Test fun datesAndNumbersProduceFieldErrors() {
        val fields = listOf(Field("due_date", "Fecha", InputType.DATE, true), Field("stock", "Stock", InputType.INTEGER, min = 0))
        assertEquals(setOf("due_date", "stock"), validateFields(fields, values("due_date" to "2026-02-30", "stock" to "-1"), emptyMap()).keys)
        assertTrue(validateFields(fields, values("due_date" to "2026-10-07", "stock" to "0"), emptyMap()).isEmpty())
    }

    @Test fun identityFieldsAndConfirmationValidateLocally() {
        val fields = listOf(Field("email", "Correo"), Field("dni", "DNI"), Field("password", "Contraseña", InputType.PASSWORD), Field("password_confirm", "Repetir", InputType.PASSWORD))
        val errors = validateFields(fields, values("email" to "incorrecto", "dni" to "1234abcd", "password" to "abc", "password_confirm" to "diferente"), emptyMap())
        assertEquals(4, errors.size)
    }

    @Test fun categoryMustExistAndMatchReportKind() {
        val fields = listOf(Field("category", "Categoría", InputType.INTEGER, relation = "categories"))
        val relations = mapOf("categories" to listOf(values("id" to "1", "kind" to "ACTO")))
        assertTrue(validateFields(fields, values("category" to "1", "kind" to "ACTO"), relations).isEmpty())
        assertTrue(validateFields(fields, values("category" to "1", "kind" to "CONDICION"), relations).containsKey("category"))
        assertTrue(validateFields(fields, values("category" to "99", "kind" to "ACTO"), relations).containsKey("category"))
    }

    @Test fun requiredWhitespaceAndInvalidChoicesAreRejected() {
        val fields = listOf(Field("name", "Nombre", required = true), Field("status", "Estado", choices = listOf("ABIERTO" to "Abierto")))
        assertEquals(setOf("name", "status"), validateFields(fields, values("name" to "  ", "status" to "INVALIDO"), emptyMap()).keys)
    }

    @Test fun coordinatesMustBeCompleteAndExperimentDatesOrdered() {
        val fields = listOf(Field("latitude", "Latitud", InputType.DECIMAL), Field("longitude", "Longitud", InputType.DECIMAL), Field("started_at", "Inicio", InputType.DATETIME), Field("ended_at", "Fin", InputType.DATETIME))
        val errors = validateFields(fields, values("latitude" to "-12", "started_at" to "2026-10-07T10:00:00-05:00", "ended_at" to "2026-10-06T10:00:00-05:00"), emptyMap())
        assertEquals(setOf("latitude", "ended_at"), errors.keys)
    }
}
