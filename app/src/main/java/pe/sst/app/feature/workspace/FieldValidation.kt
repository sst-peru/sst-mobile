package pe.sst.app.feature.workspace

import com.google.gson.JsonObject
import java.time.LocalDate
import java.time.OffsetDateTime

/** Runs before submission; errors stay next to the fields that need attention. */
fun validateFields(fields: List<Field>, values: JsonObject, relations: Map<String, List<JsonObject>>): Map<String, String> {
    val errors = linkedMapOf<String, String>()
    fields.forEach { field ->
        val raw = values.text(field.key).let { if (field.type == InputType.PASSWORD) it else it.trim() }
        val error = when {
            raw.isBlank() -> if (field.required) "Completa este campo." else null
            field.type == InputType.MULTI -> when {
                field.required && multiValues(raw).isEmpty() -> "Selecciona al menos uno."
                field.relation != null && multiValues(raw).any { id -> relations[field.relation].orEmpty().none { it.text("id") == id } } ->
                    "Selecciona registros válidos de la lista."
                else -> null
            }
            field.choices.isNotEmpty() && field.choices.none { it.first == raw } -> "Selecciona una opción válida."
            field.relation != null && relations[field.relation].orEmpty().none {
                it.text(if (field.relation == "experiments") "key" else "id") == raw &&
                    (field.relation != "categories" || values.text("kind").isBlank() || it.text("kind") == values.text("kind"))
            } -> "Selecciona un registro válido de la lista."
            (field.key == "email" || field.key.endsWith("_email")) && !raw.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) -> "Ingresa un correo válido."
            (field.key == "dni" || field.key.endsWith("_dni")) && !raw.matches(Regex("[0-9]{8}")) -> "El DNI debe tener 8 dígitos."
            (field.key == "phone" || field.key.endsWith("_phone")) && !raw.matches(Regex("\\+?[0-9 ()-]{6,20}")) -> "Ingresa un teléfono válido."
            (field.key == "ruc" || field.key.endsWith("_ruc")) -> rucError(raw)
            field.key == "username" && !raw.matches(Regex("[\\p{L}\\p{N}@.+_-]{1,150}")) -> "Usa hasta 150 letras, números o @ . + - _ sin espacios."
            field.key == "key" && !raw.matches(Regex("[a-zA-Z0-9_-]+")) -> "Usa letras, números, guiones o guiones bajos."
            field.type == InputType.PASSWORD && raw.length < 8 -> "Usa al menos 8 caracteres."
            field.type == InputType.INTEGER -> {
                val number = raw.toIntOrNull()
                when {
                    number == null -> "Ingresa un número entero válido."
                    field.min != null && number < field.min -> "El mínimo es ${field.min}."
                    field.max != null && number > field.max -> "El máximo es ${field.max}."
                    else -> null
                }
            }
            field.type == InputType.DECIMAL -> {
                val number = raw.toDoubleOrNull()
                when {
                    number == null || !number.isFinite() || raw.toBigDecimalOrNull() == null -> "Ingresa un número válido."
                    field.key == "latitude" && number !in -90.0..90.0 -> "La latitud debe estar entre -90 y 90."
                    field.key == "longitude" && number !in -180.0..180.0 -> "La longitud debe estar entre -180 y 180."
                    else -> null
                }
            }
            field.type == InputType.DATE && runCatching { LocalDate.parse(raw) }.isFailure -> "Usa una fecha válida: AAAA-MM-DD."
            field.type == InputType.DATETIME && runCatching { OffsetDateTime.parse(raw) }.isFailure -> "Incluye fecha, hora y zona: 2026-10-07T09:00:00-05:00."
            field.type == InputType.BOOLEAN && raw !in setOf("true", "false") -> "Selecciona una opción válida."
            field.max != null && raw.length > field.max -> "Usa como máximo ${field.max} caracteres."
            else -> null
        }
        if (error != null) errors[field.key] = error
    }
    if (fields.any { it.key == "password_confirm" } && values.text("password") != values.text("password_confirm")) {
        errors["password_confirm"] = "Las contraseñas no coinciden."
    }
    if (fields.any { it.key == "latitude" } && values.text("latitude").isBlank() != values.text("longitude").isBlank()) {
        errors["latitude"] = "Completa latitud y longitud, o deja ambas vacías."
    }
    val start = runCatching { OffsetDateTime.parse(values.text("started_at")) }.getOrNull()
    val end = runCatching { OffsetDateTime.parse(values.text("ended_at")) }.getOrNull()
    if (start != null && end != null && end.isBefore(start)) errors["ended_at"] = "El fin debe ser posterior al inicio."
    return errors
}

/** Same shape rules as sst-api: 11 digits and a SUNAT prefix (10, 15, 16, 17 or 20). */
fun rucError(raw: String): String? = when {
    !raw.all(Char::isDigit) -> "El RUC solo admite dígitos, sin guiones ni espacios."
    raw.length != 11 -> "El RUC debe tener exactamente 11 dígitos."
    listOf("10", "15", "16", "17", "20").none { raw.startsWith(it) } -> "El RUC debe empezar en 10, 15, 16, 17 o 20."
    else -> null
}
