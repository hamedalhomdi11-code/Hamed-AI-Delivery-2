package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationEngineV2Test {
    private val road = listOf(
        NavCoordinate(24.71360, 46.67530),
        NavCoordinate(24.71400, 46.67530),
        NavCoordinate(24.71440, 46.67530)
    )

    @Test fun routeDistanceIsMonotonicAndInterpolationStaysOnGeometry() {
        val cumulative = NavigationGeometry.cumulative(road)
        val first = NavigationGeometry.interpolate(road, cumulative, 8.0)
        val second = NavigationGeometry.interpolate(road, cumulative, 24.0)
        assertTrue(second.latitude > first.latitude)
        assertEquals(46.67530, first.longitude, 0.000001)
        assertEquals(46.67530, second.longitude, 0.000001)
    }

    @Test fun snapFindsTheRoadAndReportsLateralOffset() {
        val cumulative = NavigationGeometry.cumulative(road)
        val snap = NavigationGeometry.snap(road, NavCoordinate(24.71380, 46.67536), cumulative)!!
        assertTrue(snap.offsetMeters in 5.0..8.0)
        assertTrue(snap.alongMeters > 15.0)
    }

    @Test fun sessionUsesOneSharedFrameAndDoesNotMoveBackwards() {
        val route = NavRoute(road, NavigationGeometry.cumulative(road).last(), 30.0, emptyList(), emptyList(), 0.0, "test")
        val start = NavFix(road.first(), 5f, 4f, 0f, true, 1000L)
        val session = NavigationSession()
        session.begin(route, start)
        val a = session.frame(1500L)
        val b = session.frame(2000L)
        assertTrue(b.distanceAlongMeters >= a.distanceAlongMeters)
        assertTrue(b.coordinate.latitude >= a.coordinate.latitude)
    }

    @Test fun headingDifferenceUsesShortestAngularDistance() {
        assertEquals(2.0, NavigationGeometry.angle(359.0, 1.0), 0.001)
        assertEquals(180.0, NavigationGeometry.angle(0.0, 180.0), 0.001)
    }
}
