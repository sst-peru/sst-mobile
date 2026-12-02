package pe.sst.app.domain

/**
 * Local permissions are deny-by-default, including sessions from older app versions.
 *
 * They mirror sst-api: most SGSST records are readable by the whole company and written only by
 * supervisor, committee or admin (ManagerEscribe). The server still has the last word; these rules
 * keep the app from offering actions that would only come back as a 403.
 */
data class AccessPolicy(val role: String? = null, val userId: Int? = null) {
    val isKnown get() = userId != null && role in setOf("OPERARIO", "SUPERVISOR", "COMITE", "ADMIN")
    val isManager get() = isKnown && role in setOf("SUPERVISOR", "COMITE", "ADMIN")
    val isAdmin get() = isKnown && role == "ADMIN"
    val label get() = when (role) {
        "OPERARIO" -> "Operario"
        "SUPERVISOR" -> "Supervisor"
        "COMITE" -> "Comité SST"
        "ADMIN" -> "Administrador"
        else -> "Sin permisos verificados"
    }

    fun canRead(resource: String): Boolean = when (resource) {
        in companyWide -> isKnown
        in managerOnly -> isManager
        "experiments" -> isAdmin
        else -> false
    }

    fun showInHome(resource: String) = canRead(resource) && (isManager || resource in operatorHome)

    fun canCreate(resource: String): Boolean = when (resource) {
        "reports", "accidents", "permits" -> isKnown
        "areas", "categories", "experiments" -> isAdmin
        in managerWrites -> isManager
        else -> false
    }

    fun canEdit(resource: String) = when (resource) {
        "reports", "accidents", "permits" -> isManager
        else -> canCreate(resource)
    }

    fun canDelete(resource: String) = when (resource) {
        // Accidents are mandatory records, inductions have no DELETE and users are deactivated, not erased.
        "accidents", "inductions", "users" -> false
        "risk-maps" -> isManager
        else -> canEdit(resource)
    }

    fun canAcknowledge(workerId: Int?) = isKnown && workerId != null && workerId == userId

    /** A corrective measure is marked as implemented by its owner or by a manager. */
    fun canCompleteMeasure(responsibleId: Int?) = isManager || canAcknowledge(responsibleId)

    fun canAction(resource: String, action: String): Boolean = when (resource to action) {
        "documents" to "acknowledge", "notifications" to "read", "notifications" to "read-all" -> isKnown
        "measures" to "complete" -> isKnown
        in managerActions -> isManager
        else -> false
    }

    private companion object {
        val companyWide = setOf(
            "reports", "matrices", "entries", "items", "deliveries", "inspections", "areas", "categories",
            "accidents", "measures", "trainings", "inductions", "drills", "my-training", "risk-maps", "signs",
            "documents", "versions", "plans", "activities", "committees", "members", "meetings", "agreements",
            "elections", "candidates", "contractors", "contractor-docs", "permits", "programs", "measurements",
            "notifications", "company",
        )
        val managerOnly = setOf("schedules", "metrics", "diseases", "training-pending", "signs-summary", "users", "audit")
        val managerWrites = setOf(
            "matrices", "entries", "items", "deliveries", "schedules", "inspections", "measures", "diseases",
            "trainings", "inductions", "drills", "signs", "documents", "versions", "plans", "activities",
            "committees", "members", "meetings", "agreements", "elections", "candidates", "contractors",
            "contractor-docs", "programs", "measurements", "users",
        )
        val operatorHome = setOf("reports", "matrices", "entries", "items", "deliveries", "inspections",
            "accidents", "permits", "documents")
        val managerActions = setOf(
            "reports" to "assign", "reports" to "close", "reports" to "change-status",
            "schedules" to "generate-next", "inspections" to "complete", "inspections" to "generate-report",
            "accidents" to "investigate", "accidents" to "notify-mtpe", "accidents" to "close",
            "measures" to "verify", "trainings" to "attendance", "trainings" to "cancel",
            "versions" to "publish", "permits" to "authorize", "permits" to "close", "permits" to "cancel",
            "measurements" to "generate-iperc",
        )
    }
}
