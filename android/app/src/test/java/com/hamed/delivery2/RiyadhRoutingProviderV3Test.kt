package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Test

class RiyadhRoutingProviderV3Test {
    @Test fun economyModeRequestsFewerRouteAlternatives() {
        assertEquals(1, routeAlternativesForEconomyMode(true))
        assertEquals(3, routeAlternativesForEconomyMode(false))
    }
}
