package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GpsAnomalyDetectorTest {
    @Test fun repeatedRejectionsProduceOneBurstIncident() {
        val detector = GpsAnomalyDetector(rejectionThreshold = 3, windowMillis = 10_000L)
        assertNull(detector.observe(false, "accuracy_over_limit", 1_000L, 60f))
        assertNull(detector.observe(false, "accuracy_over_limit", 2_000L, 58f))
        val incident = detector.observe(false, "missing_accuracy", 3_000L)
        assertNotNull(incident)
        assertEquals("gps_rejection_burst", incident!!.code)
        assertEquals(3, incident.consecutiveRejected)
        assertNull(detector.observe(false, "accuracy_over_limit", 4_000L))
    }

    @Test fun acceptedFixResetsRejectionBurst() {
        val detector = GpsAnomalyDetector(rejectionThreshold = 2)
        assertNull(detector.observe(false, "accuracy_over_limit", 1_000L))
        assertNull(detector.observe(true, "accepted", 1_500L, 8f))
        assertNull(detector.observe(false, "accuracy_over_limit", 2_000L))
    }

    @Test fun motionJumpAndMockProviderAreReportedImmediately() {
        val detector = GpsAnomalyDetector()
        assertEquals("gps_fix_rejected_implausible_motion_jump",
            detector.observe(false, "implausible_motion_jump", 1_000L, 5f)!!.code)
        assertEquals("critical",
            detector.observe(false, "mock_provider", 2_000L)!!.severity)
    }

    @Test fun lowConfidenceAcceptedFixProducesWarning() {
        val detector = GpsAnomalyDetector()
        val warning = detector.observe(true, "accepted", 1_000L, 40f)
        assertEquals("gps_accuracy_degraded", warning!!.code)
    }
}
