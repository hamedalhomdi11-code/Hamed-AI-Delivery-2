package com.hamed.delivery2

data class DiagnosticAdvice(
    val title: String,
    val action: String,
    val confidence: Double,
    val reversible: Boolean
)

/** Evidence-based suggestions only; it never mutates navigation or device settings. */
object GpsDiagnosticAdvisor {
    fun advice(code: String): DiagnosticAdvice? = when (code) {
        "gps_rejection_burst" -> DiagnosticAdvice(
            "Repeated low-quality GPS fixes",
            "Keep the last accepted position and wait for a stable fix before rerouting.",
            0.78,
            true
        )
        "gps_fix_rejected_implausible_motion_jump" -> DiagnosticAdvice(
            "GPS position jump rejected",
            "Discard the outlier and continue from the last filtered position.",
            0.94,
            true
        )
        "gps_fix_rejected_mock_provider" -> DiagnosticAdvice(
            "Mock location source detected",
            "Keep mock fixes blocked and inspect Android developer mock-location settings.",
            0.99,
            true
        )
        "gps_accuracy_degraded" -> DiagnosticAdvice(
            "GPS accuracy has degraded",
            "Wait for a better satellite fix; do not treat the current point as precise.",
            0.82,
            true
        )
        "gps_fix_rejected_invalid_coordinates" -> DiagnosticAdvice(
            "Invalid GPS coordinates rejected",
            "Ignore the invalid point and retain the last valid location.",
            0.99,
            true
        )
        "gps_provider_disabled" -> DiagnosticAdvice(
            "Android location provider is disabled",
            "Enable device location services, then wait for a fresh GPS fix before navigation.",
            0.99,
            true
        )
        "route_calculation_failed" -> DiagnosticAdvice(
            "Route service did not return a route",
            "Keep the current route and check connectivity before retrying; do not replace it with a straight-line path.",
            0.88,
            true
        )
        else -> null
    }
}
