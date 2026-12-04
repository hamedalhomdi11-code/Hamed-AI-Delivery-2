package com.hamed.delivery2

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.*

/**
 * Independent navigation pipeline. It deliberately does not consume the legacy
 * RoutePlan, routeProgress, or ContinuousNavigationMotion state.
 *
 * Road legality still comes from the configured routing graph/profile. OSRM's
 * public demo endpoint is a prototype provider, not a guarantee of complete
 * Riyadh turn-restriction coverage.
 */
data class NavCoordinate(val latitude: Double, val longitude: Double)
data class NavManeuver(
    val instruction: String,
    val location: NavCoordinate,
    val distanceFromStartMeters: Double,
    val kind: String
)
data class NavRouteAlternative(
    val geometry: List<NavCoordinate>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val initialBearing: Double
)
data class NavRoute(
    val geometry: List<NavCoordinate>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val maneuvers: List<NavManeuver>,
    val alternatives: List<NavRouteAlternative>,
    val initialBearing: Double,
    val provider: String
)
data class NavFix(
    val coordinate: NavCoordinate,
    val accuracyMeters: Float,
    val speedMetersPerSecond: Float,
    val bearingDegrees: Float,
    val bearingReliable: Boolean,
    val elapsedRealtimeMillis: Long
)
data class NavFrame(
    val coordinate: NavCoordinate,
    val bearingDegrees: Float,
    val speedMetersPerSecond: Float,
    val distanceAlongMeters: Double
)
enum class NavPhase { IDLE, ROUTING, NAVIGATING, OFF_ROUTE, REROUTING, ARRIVED, FAILED }
data class NavState(
    val phase: NavPhase = NavPhase.IDLE,
    val route: NavRoute? = null,
    val frame: NavFrame? = null,
    val nextManeuver: NavManeuver? = null,
    val remainingMeters: Double = 0.0,
    val message: String = ""
)

/** Geometry helpers use local tangent-plane projection for short road segments. */
object NavigationGeometry {
    fun distance(a: NavCoordinate, b: NavCoordinate): Double {
        val r = 6371000.0
        val p1 = Math.toRadians(a.latitude)
        val p2 = Math.toRadians(b.latitude)
        val dp = Math.toRadians(b.latitude - a.latitude)
        val dl = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dp / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2)
        return 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun bearing(a: NavCoordinate, b: NavCoordinate): Double {
        val p1 = Math.toRadians(a.latitude)
        val p2 = Math.toRadians(b.latitude)
        val dl = Math.toRadians(b.longitude - a.longitude)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun angle(a: Double, b: Double): Double = abs((a - b + 540.0) % 360.0 - 180.0)

    fun cumulative(points: List<NavCoordinate>): DoubleArray {
        val result = DoubleArray(points.size)
        for (i in 1 until points.size) result[i] = result[i - 1] + distance(points[i - 1], points[i])
        return result
    }

    data class Snap(val point: NavCoordinate, val segment: Int, val fraction: Double, val offsetMeters: Double, val alongMeters: Double)

    fun snap(points: List<NavCoordinate>, fix: NavCoordinate, cumulative: DoubleArray, minAlong: Double = 0.0): Snap? {
        if (points.size < 2) return null
        val latScale = 111320.0
        val lonScale = 111320.0 * cos(Math.toRadians(fix.latitude)).coerceAtLeast(0.01)
        var best: Snap? = null
        for (i in 0 until points.lastIndex) {
            val a = points[i]; val b = points[i + 1]
            val ax = (a.longitude - fix.longitude) * lonScale
            val ay = (a.latitude - fix.latitude) * latScale
            val bx = (b.longitude - fix.longitude) * lonScale
            val by = (b.latitude - fix.latitude) * latScale
            val dx = bx - ax; val dy = by - ay
            val denom = dx * dx + dy * dy
            val t = if (denom < 0.001) 0.0 else (-(ax * dx + ay * dy) / denom).coerceIn(0.0, 1.0)
            val px = ax + t * dx; val py = ay + t * dy
            val offset = hypot(px, py)
            val along = cumulative[i] + (cumulative[i + 1] - cumulative[i]) * t
            if (along + 8.0 < minAlong) continue
            if (best == null || offset < best.offsetMeters) {
                best = Snap(
                    NavCoordinate(a.latitude + (b.latitude - a.latitude) * t, a.longitude + (b.longitude - a.longitude) * t),
                    i, t, offset, along
                )
            }
        }
        return best
    }

    fun interpolate(points: List<NavCoordinate>, cumulative: DoubleArray, distance: Double): NavCoordinate {
        if (points.isEmpty()) return NavCoordinate(0.0, 0.0)
        if (points.size == 1) return points.first()
        val d = distance.coerceIn(0.0, cumulative.last())
        var lo = 0; var hi = cumulative.lastIndex
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (cumulative[mid] < d) lo = mid + 1 else hi = mid
        }
        val i = (lo - 1).coerceIn(0, points.lastIndex - 1)
        val span = (cumulative[i + 1] - cumulative[i]).coerceAtLeast(0.001)
        val t = ((d - cumulative[i]) / span).coerceIn(0.0, 1.0)
        val a = points[i]; val b = points[i + 1]
        return NavCoordinate(a.latitude + (b.latitude - a.latitude) * t, a.longitude + (b.longitude - a.longitude) * t)
    }
}

/**
 * New route acquisition and selection. Candidates with an implausible first
 * movement against a reliable GPS heading are rejected rather than hidden by
 * a broad 145-degree tolerance. The provider must encode one-way and turn
 * restrictions in its road graph.
 */
class NavigationRouteEngine(
    private val endpoint: String = "https://router.project-osrm.org",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(28, TimeUnit.SECONDS)
        .build()
) {
    private data class Candidate(
        val points: List<NavCoordinate>,
        val distance: Double,
        val duration: Double,
        val json: JSONObject,
        val initialBearing: Double
    )

    suspend fun calculate(origin: NavFix, destination: NavCoordinate, english: Boolean): NavRoute = withContext(Dispatchers.IO) {
        require(origin.coordinate.latitude.isFinite() && origin.coordinate.longitude.isFinite())
        require(destination.latitude.isFinite() && destination.longitude.isFinite())
        val reliableHeading = origin.bearingDegrees.toDouble().takeIf {
            origin.bearingReliable && origin.speedMetersPerSecond >= 2.2f && origin.accuracyMeters <= 35f
        }
        val candidates = fetch(origin.coordinate, destination, reliableHeading)
        val acceptable = if (reliableHeading != null) {
            candidates.filter { NavigationGeometry.angle(it.initialBearing, reliableHeading.toDouble()) <= 82.0 }
        } else candidates
        val pool = acceptable.ifEmpty {
            // Do not silently accept a backward departure when heading is reliable.
            if (reliableHeading != null) emptyList() else candidates
        }
        require(pool.isNotEmpty()) {
            "لم أجد مساراً يبدأ باتجاه حركة موثوق. حدّث GPS أو انتظر حتى تتضح جهة السير."
        }
        val selected = pool.minBy { it.duration + it.distance * 0.0008 }
        val cumulative = NavigationGeometry.cumulative(selected.points)
        val maneuvers = parseManeuvers(selected.json, cumulative, selected.points, english)
        val alternatives = pool.filter { it !== selected }.take(3).map {
            NavRouteAlternative(it.points, it.distance, it.duration, it.initialBearing)
        }
        NavRoute(selected.points, selected.distance, selected.duration, maneuvers, alternatives, selected.initialBearing, "OSRM")
    }

    private fun fetch(origin: NavCoordinate, destination: NavCoordinate, heading: Double?): List<Candidate> {
        val bearing = heading?.let { "&bearings=${it.toInt().coerceIn(0, 359)},55;" } ?: ""
        val url = "${endpoint.trimEnd('/')}/route/v1/driving/${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}" +
            "?overview=full&geometries=geojson&steps=true&alternatives=3&continue_straight=true$bearing"
        val request = Request.Builder().url(url).header("User-Agent", "Hamed-AI-Delivery/2").build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "خدمة حساب المسار غير متاحة حالياً (${response.code})" }
            val root = JSONObject(response.body?.string() ?: "{}")
            check(root.optString("code") == "Ok") { "لم يتمكن محرك الطرق من إيجاد مسار قانوني بين النقطتين" }
            val routes = root.optJSONArray("routes") ?: return emptyList()
            return (0 until routes.length()).mapNotNull { index ->
                val item = routes.optJSONObject(index) ?: return@mapNotNull null
                val coords = item.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
                val points = (0 until coords.length()).mapNotNull { i ->
                    val p = coords.optJSONArray(i) ?: return@mapNotNull null
                    if (p.length() < 2) return@mapNotNull null
                    val lon = p.optDouble(0, Double.NaN); val lat = p.optDouble(1, Double.NaN)
                    if (lat.isFinite() && lon.isFinite()) NavCoordinate(lat, lon) else null
                }
                if (points.size < 2) null else Candidate(
                    points, item.optDouble("distance", Double.MAX_VALUE),
                    item.optDouble("duration", Double.MAX_VALUE), item,
                    NavigationGeometry.bearing(points[0], points[1])
                )
            }
        }
    }

    private fun parseManeuvers(
        route: JSONObject, cumulative: DoubleArray, points: List<NavCoordinate>, english: Boolean
    ): List<NavManeuver> {
        val result = mutableListOf<NavManeuver>()
        val steps = route.optJSONArray("legs")?.optJSONObject(0)?.optJSONArray("steps") ?: return result
        for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            val maneuver = step.optJSONObject("maneuver") ?: continue
            val loc = maneuver.optJSONArray("location") ?: continue
            if (loc.length() < 2) continue
            val coordinate = NavCoordinate(loc.optDouble(1), loc.optDouble(0))
            val snap = NavigationGeometry.snap(points, coordinate, cumulative) ?: continue
            val type = maneuver.optString("type")
            val modifier = maneuver.optString("modifier")
            val road = step.optString("name").takeIf { it.isNotBlank() }
            val phrase = if (english) {
                when (type) {
                    "depart" -> "Head out"; "arrive" -> "You have arrived"
                    "turn" -> when (modifier) { "left", "sharp left", "slight left" -> "Turn left"; "right", "sharp right", "slight right" -> "Turn right"; "uturn" -> "Make a U-turn"; else -> "Change direction" }
                    "roundabout", "rotary" -> "Enter the roundabout"; "merge" -> "Merge onto the road"
                    "fork" -> if (modifier.contains("left")) "Keep left at the fork" else "Keep right at the fork"
                    "on ramp" -> "Take the ramp"; "off ramp" -> "Take the exit"; else -> "Continue straight"
                }
            } else {
                when (type) {
                    "depart" -> "ابدأ السير"; "arrive" -> "وصلت إلى وجهتك"
                    "turn" -> when (modifier) { "left", "sharp left", "slight left" -> "انعطف يساراً"; "right", "sharp right", "slight right" -> "انعطف يميناً"; "uturn" -> "استدر عند نقطة الدوران"; else -> "غيّر اتجاهك" }
                    "roundabout", "rotary" -> "ادخل الدوار"; "merge" -> "اندَمِج مع الطريق"
                    "fork" -> if (modifier.contains("left")) "التزم بالفرع الأيسر" else "التزم بالفرع الأيمن"
                    "on ramp" -> "اسلك المنحدر"; "off ramp" -> "اسلك المخرج"; else -> "واصل السير"
                }
            }
            val instruction = if (road != null && type != "arrive") "$phrase ${if (english) "toward" else "باتجاه"} $road" else phrase
            result += NavManeuver(instruction, coordinate, snap.alongMeters, type)
        }
        return result.sortedBy { it.distanceFromStartMeters }
    }
}

/** Independent route-follow controller: monotonic progress, bounded snap, hysteretic off-route. */
class NavigationSession {
    private var route: NavRoute? = null
    private var cumulative = doubleArrayOf()
    private var progressMeters = 0.0
    private var lastFix: NavFix? = null
    private var speed = 0.0
    private var heading = 0.0
    private var anchorElapsed = 0L
    private var anchorProgress = 0.0
    private var correction = 0.0
    private var offRouteSamples = 0
    private var onRouteSamples = 0
    private var phase = NavPhase.IDLE

    @Synchronized fun begin(newRoute: NavRoute, fix: NavFix) {
        route = newRoute
        cumulative = NavigationGeometry.cumulative(newRoute.geometry)
        val snap = NavigationGeometry.snap(newRoute.geometry, fix.coordinate, cumulative)
            ?: error("المسار لا يحتوي هندسة كافية")
        progressMeters = snap.alongMeters
        speed = fix.speedMetersPerSecond.coerceIn(0f, 45f).toDouble()
        heading = fix.bearingDegrees.toDouble()
        anchorElapsed = fix.elapsedRealtimeMillis
        anchorProgress = progressMeters
        correction = 0.0
        lastFix = fix
        offRouteSamples = 0; onRouteSamples = 0
        phase = NavPhase.NAVIGATING
    }

    @Synchronized fun update(fix: NavFix): NavState {
        val active = route ?: return NavState(message = "لا يوجد مسار نشط")
        val snap = NavigationGeometry.snap(active.geometry, fix.coordinate, cumulative, progressMeters - 12.0)
            ?: return NavState(phase = NavPhase.FAILED, route = active, message = "تعذر مطابقة موقعك مع الطريق")
        val threshold = max(32.0, fix.accuracyMeters.coerceAtLeast(0f) * 1.8)
        if (snap.offsetMeters > threshold) { offRouteSamples++; onRouteSamples = 0 }
        else { onRouteSamples++; offRouteSamples = 0 }
        if (offRouteSamples >= 3) phase = NavPhase.OFF_ROUTE
        if (onRouteSamples >= 3 && phase == NavPhase.OFF_ROUTE) phase = NavPhase.NAVIGATING

        val observed = snap.alongMeters.coerceAtLeast(progressMeters - 1.5)
        val now = fix.elapsedRealtimeMillis
        val predicted = frame(now).distanceAlongMeters
        anchorProgress = predicted
        anchorElapsed = now
        speed = fix.speedMetersPerSecond.coerceIn(0f, 45f).toDouble()
        if (fix.bearingReliable && fix.accuracyMeters <= 35f) heading = smoothAngle(heading, fix.bearingDegrees.toDouble(), 0.28)
        correction = (observed - predicted).coerceIn(-min(5.0, speed * 0.5), max(4.0, speed * 1.1 + 2.0))
        progressMeters = max(progressMeters, observed)
        lastFix = fix
        val display = frame(now)
        val next = active.maneuvers.firstOrNull { it.distanceFromStartMeters >= display.distanceAlongMeters + 3.0 }
        val remaining = (cumulative.last() - display.distanceAlongMeters).coerceAtLeast(0.0)
        if (remaining < 12.0 && snap.offsetMeters < 30.0) phase = NavPhase.ARRIVED
        return NavState(phase, active, display, next, remaining,
            when (phase) { NavPhase.OFF_ROUTE -> "خارج المسار؛ جارٍ طلب مسار بديل"; NavPhase.ARRIVED -> "وصلت إلى الوجهة"; else -> "" })
    }

    @Synchronized fun frame(elapsedRealtimeMillis: Long): NavFrame {
        val active = route ?: return NavFrame(lastFix?.coordinate ?: NavCoordinate(0.0, 0.0), heading.toFloat(), speed.toFloat(), 0.0)
        val elapsed = ((elapsedRealtimeMillis - anchorElapsed).coerceAtLeast(0L) / 1000.0).coerceAtMost(1.2)
        val t = (elapsed / 0.7).coerceIn(0.0, 1.0)
        val eased = t * t * (3 - 2 * t)
        val d = (anchorProgress + speed * elapsed + correction * eased).coerceIn(progressMeters, cumulative.last())
        val coordinate = NavigationGeometry.interpolate(active.geometry, cumulative, d)
        val index = cumulative.indexOfLast { it <= d }.coerceIn(0, active.geometry.lastIndex - 1)
        val routeBearing = NavigationGeometry.bearing(active.geometry[index], active.geometry[index + 1])
        val displayHeading = smoothAngle(heading, routeBearing, 0.22)
        return NavFrame(coordinate, displayHeading.toFloat(), speed.toFloat(), d)
    }

    @Synchronized fun clear() {
        route = null; cumulative = doubleArrayOf(); progressMeters = 0.0
        lastFix = null; phase = NavPhase.IDLE; offRouteSamples = 0; onRouteSamples = 0
    }

    private fun smoothAngle(from: Double, to: Double, amount: Double): Double {
        val delta = (to - from + 540.0) % 360.0 - 180.0
        return (from + delta * amount + 360.0) % 360.0
    }
}
