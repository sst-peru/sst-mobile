package pe.sst.app.domain

fun reportValidation(
    kind: String, severity: String, variant: String, description: String,
    areaId: Int?, categoryId: Int?, latitude: Double?, longitude: Double?,
): String? = when {
    kind !in setOf("ACTO", "CONDICION") -> "Selecciona un tipo de reporte válido."
    severity !in setOf("BAJA", "MEDIA", "ALTA", "CRITICA") -> "Selecciona una severidad válida."
    variant !in setOf("rapido", "largo") -> "El formulario no es válido. Vuelve a abrirlo."
    areaId != null && areaId <= 0 -> "Selecciona un área válida."
    categoryId != null && categoryId <= 0 -> "Selecciona una categoría válida."
    variant == "largo" && areaId == null -> "Selecciona el área del hallazgo."
    variant == "largo" && categoryId == null -> "Selecciona la categoría del peligro."
    variant == "largo" && description.isBlank() -> "Describe el hallazgo antes de continuar."
    (latitude == null) != (longitude == null) -> "La ubicación está incompleta. Vuelve a obtenerla."
    latitude != null && (!latitude.isFinite() || latitude !in -90.0..90.0) -> "La latitud no es válida."
    longitude != null && (!longitude.isFinite() || longitude !in -180.0..180.0) -> "La longitud no es válida."
    else -> null
}
