package pe.sst.app.requested.unit

import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.sst.app.feature.workspace.profileFields
import pe.sst.app.feature.workspace.validateFields

class ProfileValidationTest {
    @Test fun correoYDniInvalidosGeneranErroresYSeAceptanAlCorregirlos() {
        val fields = profileFields.filter { it.key in setOf("email", "dni") }
        val values = JsonObject().apply {
            addProperty("email", "correo-invalido")
            addProperty("dni", "1234ABCD")
        }

        assertEquals(setOf("email", "dni"), validateFields(fields, values, emptyMap()).keys)

        values.addProperty("email", "operario@example.com")
        values.addProperty("dni", "12345678")
        assertTrue(validateFields(fields, values, emptyMap()).isEmpty())
    }
}
