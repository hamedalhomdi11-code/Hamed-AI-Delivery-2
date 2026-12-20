package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsDiagnosticAdvisorTest {
    @Test fun jumpAdviceIsHighConfidenceAndReversible() {
        val advice = GpsDiagnosticAdvisor.advice("gps_fix_rejected_implausible_motion_jump")
        assertNotNull(advice)
        assertTrue(advice!!.confidence >= 0.9)
        assertTrue(advice.reversible)
        assertTrue(advice.action.contains("last filtered position"))
    }

    @Test fun rejectionBurstSuggestsWaitingRatherThanBlindRerouting() {
        val advice = GpsDiagnosticAdvisor.advice("gps_rejection_burst")!!
        assertEquals(0.78, advice.confidence, 0.0)
        assertTrue(advice.action.contains("before rerouting"))
    }

    @Test fun routeFailureAdvicePreservesCurrentRoute() {
        val advice=GpsDiagnosticAdvisor.advice("route_calculation_failed")!!
        assertTrue(advice.action.contains("Keep the current route"))
        assertTrue(advice.reversible)
    }

    @Test fun disabledLocationProviderAdviceIsActionable() {
        val advice=GpsDiagnosticAdvisor.advice("gps_provider_disabled")!!
        assertTrue(advice.action.contains("Enable device location services"))
        assertEquals(0.99,advice.confidence,0.0)
    }

    @Test fun unknownDiagnosticHasNoInventedAdvice() {
        assertEquals(null, GpsDiagnosticAdvisor.advice("unknown_event"))
    }
}
