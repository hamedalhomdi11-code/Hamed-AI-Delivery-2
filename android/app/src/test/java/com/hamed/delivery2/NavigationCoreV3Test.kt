package com.hamed.delivery2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationCoreV3Test {
    private val road=listOf(GeoPointV3(24.71360,46.67530),GeoPointV3(24.71400,46.67530),GeoPointV3(24.71440,46.67530),GeoPointV3(24.71480,46.67530))
    private fun route(points:List<GeoPointV3> = road)=RoadRouteV3(points,NavigationMathV3.cumulative(points).last(),60.0,emptyList(),"test-road-graph")
    private fun fix(p:GeoPointV3,t:Long,speed:Double=8.0,bearing:Double?=0.0,accuracy:Double=5.0)=LocationFixV3(p,accuracy,speed,bearing,t)

    @Test fun projectionSnapsToRoadGeometry(){
        val match=NavigationMathV3.match(road,NavigationMathV3.cumulative(road),fix(GeoPointV3(24.71380,46.67534),1000),null)!!
        assertTrue(match.lateralM in 2.0..5.0);assertEquals(46.67530,match.point.lon,0.000001)
    }
    @Test fun headingDisambiguatesOppositeParallelRoads(){
        val east=listOf(GeoPointV3(24.71380,46.67530),GeoPointV3(24.71380,46.67600))
        val west=listOf(GeoPointV3(24.71380,46.67530),GeoPointV3(24.71380,46.67500))
        val f=fix(GeoPointV3(24.71380,46.67531),1000,bearing=90.0)
        val a=NavigationMathV3.match(east,NavigationMathV3.cumulative(east),f,null)!!
        val b=NavigationMathV3.match(west,NavigationMathV3.cumulative(west),f,null)!!
        assertTrue(a.score<b.score)
    }
    @Test fun predictionIsMonotonicAndRemainsOnRoute(){
        val core=NavigationCoreV3();core.start(route(),fix(road.first(),1000))
        val a=core.frame(1500);val b=core.frame(2000)
        assertTrue(b.distanceAlongM>=a.distanceAlongM);assertEquals(46.67530,b.point.lon,0.000001)
    }
    @Test fun persistentOffRoadFixesRaiseRerouteRequired(){
        val core=NavigationCoreV3();core.start(route(),fix(road.first(),1000))
        val far=GeoPointV3(24.71410,46.67680)
        var frame=core.update(fix(far,2000,bearing=90.0))
        assertNotEquals(NavigationPhaseV3.REROUTE_REQUIRED,frame.phase)
        frame=core.update(fix(far,3000,bearing=90.0))
        frame=core.update(fix(far,4000,bearing=90.0))
        assertNotEquals(NavigationPhaseV3.REROUTE_REQUIRED,frame.phase)
        frame=core.update(fix(far,5000,bearing=90.0))
        assertEquals(NavigationPhaseV3.REROUTE_REQUIRED,frame.phase)
        assertTrue("Rejected off-road fixes must not jump forward on the stale route",frame.distanceAlongM<40.0)
    }

    @Test fun routeCandidateScoringPrefersReliableCurrentCarriagewayHeading() {
        val east=listOf(GeoPointV3(24.71380,46.67530),GeoPointV3(24.71380,46.67600))
        val west=listOf(GeoPointV3(24.71380,46.67530),GeoPointV3(24.71380,46.67500))
        val reliable=fix(GeoPointV3(24.71380,46.67530),1000,speed=9.0,bearing=90.0,accuracy=5.0)
        assertTrue(routeCandidateScore(reliable,east,600.0)<routeCandidateScore(reliable,west,580.0))
    }

    @Test fun routeCandidateScoringIgnoresUnreliableHeading() {
        val east=listOf(GeoPointV3(24.71380,46.67530),GeoPointV3(24.71380,46.67600))
        val west=listOf(GeoPointV3(24.71380,46.67530),GeoPointV3(24.71380,46.67500))
        val unreliable=fix(GeoPointV3(24.71380,46.67530),1000,speed=0.5,bearing=90.0,accuracy=60.0)
        assertTrue(routeCandidateScore(unreliable,west,500.0)<routeCandidateScore(unreliable,east,600.0))
    }

    @Test fun inaccurateGpsCannotTriggerArrival(){
        val core=NavigationCoreV3();core.start(route(),fix(road.first(),1000))
        val frame=core.update(fix(road.last(),2000,accuracy=150.0))
        assertEquals(NavigationPhaseV3.LOCATION_UNRELIABLE,frame.phase)
        assertNotEquals(NavigationPhaseV3.ARRIVED,frame.phase)
    }
}
