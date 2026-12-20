package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteOverviewBoundsTest {
    @Test fun boundsIncludeBothRouteEndpointsAndEveryBend() {
        val route = listOf(
            24.0 to 46.0,
            24.02 to 46.01,
            24.01 to 46.04,
            24.03 to 46.02
        )
        val bounds = RouteOverviewBoundsCalculator.calculate(route)!!
        assertEquals(24.0, bounds.south, 0.0)
        assertEquals(46.0, bounds.west, 0.0)
        assertEquals(24.03, bounds.north, 0.0)
        assertEquals(46.04, bounds.east, 0.0)
    }

    @Test fun boundsAlsoIncludeLatestDriverPosition() {
        val route = listOf(24.1 to 46.1, 24.2 to 46.2)
        val bounds = RouteOverviewBoundsCalculator.calculate(route, 24.0 to 46.0)!!
        assertEquals(24.0, bounds.south, 0.0)
        assertEquals(46.0, bounds.west, 0.0)
    }

    @Test fun invalidOrIncompleteRouteFailsClosed() {
        assertNull(RouteOverviewBoundsCalculator.calculate(listOf(24.0 to 46.0)))
        assertNull(RouteOverviewBoundsCalculator.calculate(listOf(24.0 to 46.0, Double.NaN to 46.1)))
        assertNull(RouteOverviewBoundsCalculator.calculate(listOf(24.0 to 46.0, 24.1 to 181.0)))
    }
}
