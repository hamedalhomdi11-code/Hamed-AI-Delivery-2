package com.hamed.delivery2

import kotlin.math.*

/** Isolated navigation domain: no dependency on legacy route/session/UI state. */
data class GeoPointV3(val lat: Double, val lon: Double) {
    init { require(lat.isFinite() && lat in -90.0..90.0); require(lon.isFinite() && lon in -180.0..180.0) }
}
data class LocationFixV3(val point: GeoPointV3, val accuracyM: Double, val speedMps: Double, val bearingDeg: Double?, val elapsedMs: Long) {
    init { require(accuracyM.isFinite() && accuracyM >= 0.0); require(speedMps.isFinite() && speedMps >= 0.0); require(bearingDeg == null || bearingDeg.isFinite()); require(elapsedMs >= 0L) }
}
data class ManeuverV3(val point: GeoPointV3, val instruction: String, val kind: String, val routeDistanceM: Double)
data class RoadRouteV3(val points: List<GeoPointV3>, val distanceM: Double, val durationS: Double, val maneuvers: List<ManeuverV3>, val provider: String) {
    init { require(points.size >= 2); require(distanceM.isFinite() && distanceM > 0.0); require(durationS.isFinite() && durationS >= 0.0); require(provider.isNotBlank()) }
}
/** Provider must return real road-network geometry and encode one-way/turn restrictions. */
interface RoutingProviderV3 {
    suspend fun calculate(origin: LocationFixV3, destination: GeoPointV3, alternatives: Int = 2): List<RoadRouteV3>
}
enum class NavigationPhaseV3 { IDLE, NAVIGATING, OFF_ROUTE, REROUTE_REQUIRED, ARRIVED, LOCATION_UNRELIABLE }
data class NavigationFrameV3(
    val point: GeoPointV3, val bearingDeg: Double, val speedMps: Double,
    val distanceAlongM: Double, val remainingM: Double, val lateralErrorM: Double,
    val nextManeuver: ManeuverV3?, val phase: NavigationPhaseV3, val routeProvider: String?
)
data class MatchV3(val point: GeoPointV3, val segmentIndex: Int, val fraction: Double, val lateralM: Double, val distanceAlongM: Double, val roadBearingDeg: Double, val score: Double)

data class SmoothedCameraPoseV3(val point:GeoPointV3,val bearingDeg:Double)

/**
 * Frame-clock camera interpolation. Native animateCamera calls restarted on each GPS
 * update caused visible judder; this keeps a single continuous pose and eases toward
 * each fresh target without changing route matching or arrow guidance.
 */
class CameraMotionSmoother {
    private var point:GeoPointV3?=null
    private var bearing=0.0
    private var lastFrameMs=0L

    fun reset(point:GeoPointV3,bearingDeg:Double) {
        this.point=point
        this.bearing=((bearingDeg%360.0)+360.0)%360.0
        lastFrameMs=0L
    }

    fun update(target:GeoPointV3,targetBearingDeg:Double,nowMs:Long,speedMps:Double):SmoothedCameraPoseV3 {
        val current=point
        if(current==null) {
            reset(target,targetBearingDeg)
            return SmoothedCameraPoseV3(target,bearing)
        }
        if(lastFrameMs==0L) {
            lastFrameMs=nowMs
            return SmoothedCameraPoseV3(current,bearing)
        }
        val dt=((nowMs-lastFrameMs).coerceIn(0L,80L))/1000.0
        lastFrameMs=nowMs
        val positionTau=(0.17-(speedMps.coerceIn(0.0,45.0)/45.0)*0.045).coerceIn(0.125,0.17)
        val headingTau=(0.12-(speedMps.coerceIn(0.0,45.0)/45.0)*0.035).coerceIn(0.085,0.12)
        val positionAlpha=1.0-kotlin.math.exp(-dt/positionTau)
        val headingAlpha=1.0-kotlin.math.exp(-dt/headingTau)
        val next=GeoPointV3(
            current.lat+(target.lat-current.lat)*positionAlpha,
            current.lon+(target.lon-current.lon)*positionAlpha
        )
        val headingDelta=((targetBearingDeg-bearing+540.0)%360.0)-180.0
        bearing=(bearing+headingDelta*headingAlpha+360.0)%360.0
        point=next
        return SmoothedCameraPoseV3(next,bearing)
    }
}

object NavigationMathV3 {
    private const val EARTH_M = 6_371_000.0
    fun distance(a: GeoPointV3, b: GeoPointV3): Double {
        val p1=Math.toRadians(a.lat); val p2=Math.toRadians(b.lat); val dp=p2-p1; val dl=Math.toRadians(b.lon-a.lon)
        val h=sin(dp/2).pow(2)+cos(p1)*cos(p2)*sin(dl/2).pow(2)
        return 2.0*EARTH_M*asin(sqrt(h.coerceIn(0.0,1.0)))
    }
    fun bearing(a: GeoPointV3,b: GeoPointV3):Double {
        val p1=Math.toRadians(a.lat);val p2=Math.toRadians(b.lat);val dl=Math.toRadians(b.lon-a.lon)
        val y=sin(dl)*cos(p2);val x=cos(p1)*sin(p2)-sin(p1)*cos(p2)*cos(dl)
        return (Math.toDegrees(atan2(y,x))+360.0)%360.0
    }
    fun angle(a:Double,b:Double)=abs((a-b+540.0)%360.0-180.0)
    fun cumulative(points:List<GeoPointV3>):DoubleArray {
        require(points.size>=2)
        return DoubleArray(points.size).also { d -> for(i in 1 until points.size) d[i]=d[i-1]+distance(points[i-1],points[i]) }
    }
    fun interpolate(points:List<GeoPointV3>,cumulative:DoubleArray,alongM:Double):GeoPointV3 {
        require(points.size>=2 && cumulative.size==points.size)
        val d=alongM.coerceIn(0.0,cumulative.last());var lo=0;var hi=cumulative.lastIndex
        while(lo<hi){val mid=(lo+hi) ushr 1;if(cumulative[mid]<d)lo=mid+1 else hi=mid}
        val i=(lo-1).coerceIn(0,points.lastIndex-1);val span=(cumulative[i+1]-cumulative[i]).coerceAtLeast(0.001)
        return lerp(points[i],points[i+1],((d-cumulative[i])/span).coerceIn(0.0,1.0))
    }
    private fun lerp(a:GeoPointV3,b:GeoPointV3,t:Double)=GeoPointV3(a.lat+(b.lat-a.lat)*t,a.lon+(b.lon-a.lon)*t)

    /** Scores road candidates by lateral distance, heading, and continuity. */
    fun match(points:List<GeoPointV3>,cumulative:DoubleArray,fix:LocationFixV3,previousAlongM:Double?):MatchV3? {
        if(points.size<2 || cumulative.size!=points.size)return null
        val latScale=111320.0;val lonScale=111320.0*cos(Math.toRadians(fix.point.lat)).coerceAtLeast(0.01)
        val headingReliable=fix.bearingDeg!=null && fix.speedMps>=4.0 && fix.accuracyM<=25.0
        // Keep matching local to the driver's current route progress. Searching the
        // entire polyline lets a nearby parallel return leg win and teleports the arrow.
        val lowerAlong=(previousAlongM?.minus(max(22.0,fix.accuracyM*1.4)) ?: 0.0).coerceAtLeast(0.0)
        val forwardWindow=max(90.0,fix.speedMps*8.0+fix.accuracyM*2.5+35.0)
        val upperAlong=previousAlongM?.plus(forwardWindow) ?: cumulative.last()
        val firstSegment=(cumulative.indexOfLast { it<=lowerAlong }.coerceAtLeast(0)-1).coerceAtLeast(0)
        val lastSegment=cumulative.indexOfFirst { it>=upperAlong }.let { if(it<0) points.lastIndex-1 else it.coerceAtMost(points.lastIndex-1) }
        var best:MatchV3?=null
        for(i in firstSegment..max(firstSegment,lastSegment)){
            val a=points[i];val b=points[i+1]
            val ax=(a.lon-fix.point.lon)*lonScale;val ay=(a.lat-fix.point.lat)*latScale
            val bx=(b.lon-fix.point.lon)*lonScale;val by=(b.lat-fix.point.lat)*latScale
            val dx=bx-ax;val dy=by-ay;val denom=dx*dx+dy*dy
            if(denom<0.01)continue
            val t=(-(ax*dx+ay*dy)/denom).coerceIn(0.0,1.0)
            val lateral=hypot(ax+t*dx,ay+t*dy)
            val along=cumulative[i]+(cumulative[i+1]-cumulative[i])*t
            val roadBearing=bearing(a,b)
            val headingPenalty=if(headingReliable) angle(roadBearing,fix.bearingDeg!!)*0.55 else 0.0
            val continuityPenalty=previousAlongM?.let { prev ->
                (prev-along-8.0).coerceAtLeast(0.0)*2.2+(along-prev-max(28.0,fix.speedMps*4.5)).coerceAtLeast(0.0)*0.38
            }?:0.0
            val score=lateral+headingPenalty+continuityPenalty
            if(best==null||score<best.score)best=MatchV3(lerp(a,b,t),i,t,lateral,along,roadBearing,score)
        }
        return best
    }
    fun smoothBearing(from:Double,to:Double,amount:Double):Double {
        val delta=(to-from+540.0)%360.0-180.0
        return (from+delta*amount+360.0)%360.0
    }
}

/** Single authoritative motion state, bounded prediction and reroute hysteresis. */
class NavigationCoreV3(private val offRouteSamplesRequired:Int=4,private val onRouteSamplesRequired:Int=3) {
    private var route:RoadRouteV3?=null
    private var cumulative=doubleArrayOf()
    private var progressM=0.0
    private var anchorProgressM=0.0
    private var anchorTimeMs=0L
    private var correctionM=0.0
    private var speedMps=0.0
    private var bearingDeg=0.0
    private var lateralErrorM=0.0
    private var offCount=0
    private var onCount=0
    private var phase=NavigationPhaseV3.IDLE
    private var lastFix:LocationFixV3?=null

    @Synchronized fun start(newRoute:RoadRouteV3,fix:LocationFixV3):NavigationFrameV3 {
        val newCumulative=NavigationMathV3.cumulative(newRoute.points)
        val match=NavigationMathV3.match(newRoute.points,newCumulative,fix,null)?:error("Unable to match starting fix")
        require(match.lateralM<=max(45.0,min(90.0,fix.accuracyM*2.0))){"Starting fix is too far from road geometry"}
        // Validate the new route before replacing the active route; failed starts leave
        // the previous navigation session intact.
        route=newRoute;cumulative=newCumulative
        progressM=match.distanceAlongM;anchorProgressM=progressM;anchorTimeMs=fix.elapsedMs;correctionM=0.0
        speedMps=fix.speedMps.coerceIn(0.0,45.0);bearingDeg=fix.bearingDeg?:match.roadBearingDeg
        lateralErrorM=match.lateralM;offCount=0;onCount=0;phase=NavigationPhaseV3.NAVIGATING;lastFix=fix
        return frame(fix.elapsedMs)
    }

    @Synchronized fun update(fix:LocationFixV3):NavigationFrameV3 {
        val active=route?:return emptyFrame(fix)
        if(fix.accuracyM>35.0){phase=NavigationPhaseV3.LOCATION_UNRELIABLE;lastFix=fix;return frame(fix.elapsedMs)}
        val match=NavigationMathV3.match(active.points,cumulative,fix,progressM)
        if(match==null){
            offCount++;onCount=0
            if(offCount>=offRouteSamplesRequired)phase=NavigationPhaseV3.REROUTE_REQUIRED
            lastFix=fix;return frame(fix.elapsedMs)
        }
        val limit=max(18.0,min(42.0,fix.accuracyM*1.25+8.0))
        // Course can wobble at low speed; only a high-quality, sustained heading
        // disagreement is allowed to contribute to an off-route decision.
        val headingGood=fix.bearingDeg==null||fix.speedMps<4.0||fix.accuracyM>25.0||NavigationMathV3.angle(match.roadBearingDeg,fix.bearingDeg)<=100.0
        val onRoad=match.lateralM<=limit&&headingGood
        if(onRoad){
            onCount++;offCount=0
            if(phase==NavigationPhaseV3.OFF_ROUTE||phase==NavigationPhaseV3.REROUTE_REQUIRED||phase==NavigationPhaseV3.LOCATION_UNRELIABLE){
                if(onCount>=onRouteSamplesRequired)phase=NavigationPhaseV3.NAVIGATING
            }else phase=NavigationPhaseV3.NAVIGATING
        }else{
            offCount++;onCount=0
            phase=if(offCount>=offRouteSamplesRequired)NavigationPhaseV3.REROUTE_REQUIRED else NavigationPhaseV3.OFF_ROUTE
        }
        // A rejected off-road fix must never drag progress forward onto a nearby
        // parallel/stale route segment. Keep prediction bounded while the caller
        // requests a fresh route from the actual GPS fix.
        if(!onRoad){
            val predictedOffRoad=predictedProgress(fix.elapsedMs)
            anchorProgressM=predictedOffRoad
            anchorTimeMs=fix.elapsedMs
            correctionM=0.0
            speedMps=fix.speedMps.coerceIn(0.0,45.0)
            lateralErrorM=match.lateralM
            lastFix=fix
            return frame(fix.elapsedMs)
        }

        val predicted=predictedProgress(fix.elapsedMs)
        val observed=match.distanceAlongM.coerceAtLeast(progressM-2.0)
        anchorProgressM=predicted;anchorTimeMs=fix.elapsedMs
        speedMps=fix.speedMps.coerceIn(0.0,45.0)
        if(fix.bearingDeg!=null&&fix.speedMps>=1.8&&fix.accuracyM<=40.0)bearingDeg=NavigationMathV3.smoothBearing(bearingDeg,fix.bearingDeg,0.24)
        val correctionLimit=max(3.0,min(14.0,speedMps*0.65+3.0))
        correctionM=(observed-predicted).coerceIn(-correctionLimit,correctionLimit)
        progressM=max(progressM,observed);lateralErrorM=match.lateralM;lastFix=fix
        if(phase!=NavigationPhaseV3.REROUTE_REQUIRED&&phase!=NavigationPhaseV3.OFF_ROUTE){
            val remaining=(cumulative.last()-progressM).coerceAtLeast(0.0)
            val destinationDistance=NavigationMathV3.distance(fix.point,active.points.last())
            if(remaining<=20.0&&destinationDistance<=max(22.0,fix.accuracyM*1.2))phase=NavigationPhaseV3.ARRIVED
        }
        return frame(fix.elapsedMs)
    }

    @Synchronized fun frame(nowElapsedMs:Long):NavigationFrameV3 {
        val active=route?:return emptyFrame(lastFix)
        val d=predictedProgress(nowElapsedMs);val point=NavigationMathV3.interpolate(active.points,cumulative,d)
        val i=cumulative.indexOfLast{it<=d}.coerceIn(0,active.points.lastIndex-1)
        // Average bearings around a speed-dependent look-ahead point. This anticipates
        // bends without snapping at vertices or waiting until the driver reaches the turn.
        fun bearingAt(distance:Double):Double {
            val index=cumulative.indexOfLast { it<=distance.coerceIn(0.0,cumulative.last()) }.coerceIn(0,active.points.lastIndex-1)
            return NavigationMathV3.bearing(active.points[index],active.points[index+1])
        }
        val lookAhead=(5.0+speedMps*0.75).coerceIn(5.0,18.0)
        val samples=listOf((d-3.0) to 0.7,d to 1.0,(d+lookAhead*0.55) to 1.5,(d+lookAhead) to 1.0)
        var headingX=0.0;var headingY=0.0
        for((sampleDistance,weight) in samples) {
            val angle=Math.toRadians(bearingAt(sampleDistance))
            headingX+=sin(angle)*weight;headingY+=cos(angle)*weight
        }
        val roadHeading=if(hypot(headingX,headingY)<1e-8) bearingAt(d) else (Math.toDegrees(atan2(headingX,headingY))+360.0)%360.0
        val blend=if(speedMps<1.5) 0.22 else if(speedMps<5.0) 0.62 else 0.84
        val displayBearing=NavigationMathV3.smoothBearing(bearingDeg,roadHeading,blend)
        val next=active.maneuvers.firstOrNull{it.routeDistanceM>=d+4.0}
        return NavigationFrameV3(point,displayBearing,speedMps,d,(cumulative.last()-d).coerceAtLeast(0.0),lateralErrorM,next,phase,active.provider)
    }

    @Synchronized fun clear(){
        route=null;cumulative=doubleArrayOf();progressM=0.0;anchorProgressM=0.0;anchorTimeMs=0L;correctionM=0.0
        speedMps=0.0;bearingDeg=0.0;lateralErrorM=0.0;offCount=0;onCount=0;phase=NavigationPhaseV3.IDLE;lastFix=null
    }
    private fun predictedProgress(nowMs:Long):Double {
        if(route==null)return 0.0
        val elapsed=((nowMs-anchorTimeMs).coerceAtLeast(0L)/1000.0).coerceAtMost(1.5)
        val t=(elapsed/0.8).coerceIn(0.0,1.0);val eased=t*t*(3.0-2.0*t)
        return (anchorProgressM+speedMps*elapsed+correctionM*eased).coerceIn(progressM,cumulative.last())
    }
    private fun emptyFrame(fix:LocationFixV3?)=NavigationFrameV3(
        fix?.point?:GeoPointV3(0.0,0.0),fix?.bearingDeg?:0.0,fix?.speedMps?:0.0,
        0.0,0.0,Double.POSITIVE_INFINITY,null,phase,null
    )
}
