package pe.sst.app.requested.functional

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.sst.app.feature.workspace.FormEditor
import pe.sst.app.feature.workspace.profileFields
import pe.sst.app.ui.theme.SstTheme

/** Functional UI scenario using the same editor and field definitions as Mi perfil. */
@RunWith(AndroidJUnit4::class)
class ProfileFormFunctionalTest {
    @get:Rule val compose = createComposeRule()

    @Test fun usuarioCorrigeDatosInvalidosYGuardaElFormularioDePerfil() {
        val submissions = mutableListOf<JsonObject>()
        compose.setContent {
            SstTheme {
                Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        FormEditor(
                            fields = profileFields.filter { it.key in setOf("username", "email", "dni") },
                            initial = null, relations = emptyMap(), busy = false,
                            onSubmit = { submissions.add(it) },
                        )
                    }
                }
            }
        }

        // 1. Intentar guardar con usuario vacío, correo inválido y DNI inválido.
        compose.onNodeWithText("Correo electrónico").performScrollTo().performTextInput("correo-invalido")
        compose.onNodeWithText("DNI").performScrollTo().performTextInput("1234ABCD")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()

        compose.onNodeWithText("Completa este campo.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ingresa un correo válido.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("El DNI debe tener 8 dígitos.").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertTrue("No debe enviarse un formulario inválido.", submissions.isEmpty()) }

        // 2. Corregir los datos y guardar desde el botón real del formulario.
        compose.onNodeWithText("Usuario *").performScrollTo().performTextInput("operario_demo")
        compose.onNodeWithText("Correo electrónico").performScrollTo().performTextReplacement("operario@example.com")
        compose.onNodeWithText("DNI").performScrollTo().performTextReplacement("12345678")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()

        // 3. Verificar un único envío y su contenido, sin un backend real.
        compose.runOnIdle {
            assertEquals(1, submissions.size)
            val expected = JsonObject().apply {
                addProperty("username", "operario_demo")
                addProperty("email", "operario@example.com")
                addProperty("dni", "12345678")
            }
            assertEquals(expected, submissions.single())
        }
        compose.onNodeWithText("Revisa los campos marcados antes de continuar.").assertDoesNotExist()
    }
}
