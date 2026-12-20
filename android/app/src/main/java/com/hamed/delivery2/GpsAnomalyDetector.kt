package com.hamed.delivery2

data class GpsAnomaly(
    val code: String,
    val severity: String,
    val consecutiveRejected: Int,
    val eventTimeMillis: Long,
    val accuracyMeters: Float?,
    val detail: String
)

/** Small deterministic detector; it reports evidence, never changes navigation state. */
class GpsAnomalyDetector(
    private val rejectionThreshold: Int = 3,
    private val windowMillis: Long = 10_000L
) {
    private var consecutiveRejected = 0
    private var firstRejectedAt = 0L

    @Synchronized
    fun observe(
        accepted: Boolean,
        reason: String,
        eventTimeMillis: Long,
        accuracyMeters: Float? = null
    ): GpsAnomaly? {
        if (accepted) {
            consecutiveRejected = 0
            firstRejectedAt = 0L
            return if (accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters > 35f) {
                GpsAnomaly("gps_accuracy_degraded", "warning", 0, eventTimeMillis, accuracyMeters,
                    "Accepted GPS fix has low confidence")
            } else null
        }

        val severe = when (reason) {
            "mock_provider", "invalid_coordinates" -> "critical"
            "implausible_motion_jump" -> "warning"
            "accuracy_over_limit", "missing_accuracy", "invalid_accuracy" -> "warning"
            else -> "info"
        }
        if (severe == "critical" || reason == "implausible_motion_jump") {
            return GpsAnomaly("gps_fix_rejected_$reason", severe, 1, eventTimeMillis, accuracyMeters,
                "GPS filter rejected a fix: $reason")
        }

        if (firstRejectedAt == 0L || eventTimeMillis - firstRejectedAt > windowMillis) {
            firstRejectedAt = eventTimeMillis
            consecutiveRejected = 0
        }
        consecutiveRejected++
        if (consecutiveRejected == rejectionThreshold) {
            return GpsAnomaly("gps_rejection_burst", "warning", consecutiveRejected, eventTimeMillis,
                accuracyMeters, "Repeated GPS rejections within ${windowMillis / 1000} seconds; latest reason: $reason")
        }
        return null
    }

    @Synchronized
    fun reset() {
        consecutiveRejected = 0
        firstRejectedAt = 0L
    }
}
