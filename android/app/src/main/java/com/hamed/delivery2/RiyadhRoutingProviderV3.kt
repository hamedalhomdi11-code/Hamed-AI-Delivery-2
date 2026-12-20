package com.hamed.delivery2

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.*

data class NavigationRouteBundleV3(
    val roadRoute: RoadRouteV3,
    val alternatives: List<RouteAlternative>,
    val displayPlan: RoutePlan
)

/**
 * Independent OSRM adapter for the V3 routing contract.
 * OSRM's OSM-derived car profile applies mapped one-way and turn restrictions;
 * completeness depends on the upstream map data and is not a legal guarantee.
 */
object RiyadhRoutingProviderV3 : RoutingProviderV3 {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun buildRoute(
        origin: LocationFixV3,
        destination: GeoPointV3,
        english: Boolean,
        economyMode: Boolean = false
    ): NavigationRouteBundleV3 = withContext(Dispatchers.IO) {
        val heading = origin.bearingDeg?.takeIf { origin.speedMps >= 3.0 && origin.accuracyM <= 25.0 }
        val bearingQuery = heading?.let { "&bearings=${it.toInt().coerceIn(0,359)},45;" } ?: ""
        val url = "https://router.project-osrm.org/route/v1/driving/" +
            "${origin.point.lon},${origin.point.lat};${destination.lon},${destination.lat}" +
            "?overview=full&geometries=geojson&steps=true&alternatives=${routeAlternativesForEconomyMode(economyMode)}&continue_straight=false${bearingQuery}"
        val request = Request.Builder().url(url)
            .header("User-Agent", "Hamed-AI-Delivery-2/3.0")
            .build()
        val root = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("مزود الطرق غير متاح حالياً (HTTP ${response.code})")
            JSONObject(response.body?.string() ?: error("استجابة مزود الطرق فارغة"))
        }
        val routes = root.optJSONArray("routes") ?: error("لم يعثر مزود الطرق على مسار")
        val candidates = (0 until routes.length()).mapNotNull { index ->
            val item = routes.optJSONObject(index) ?: return@mapNotNull null
            val geometry = item.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            val points = (0 until geometry.length()).mapNotNull { i ->
                val pair = geometry.optJSONArray(i) ?: return@mapNotNull null
                if (pair.length() < 2) return@mapNotNull null
                val lon = pair.optDouble(0, Double.NaN)
                val lat = pair.optDouble(1, Double.NaN)
                if (lat.isFinite() && lon.isFinite()) GeoPointV3(lat, lon) else null
            }
            if (points.size < 2) null else Triple(item, points, NavigationMathV3.cumulative(points))
        }
        if (candidates.isEmpty()) error("لم يرجع مزود الطرق هندسة طريق صالحة")
        // Duration alone can prefer a faster route that initially points against the
        // driver's measured direction on divided/parallel carriageways. Keep duration
        // primary, but score the snapped origin and first road heading when GPS quality
        // is good enough to trust the direction.
        val selected = candidates.minBy { candidate ->
            routeCandidateScore(origin, candidate.second, candidate.first.optDouble("duration", Double.MAX_VALUE))
        }
        val item = selected.first
        val points = selected.second
        val cumulative = selected.third
        val instructions = mutableListOf<RouteInstruction>()
        val maneuvers = mutableListOf<ManeuverV3>()
        val steps = item.optJSONArray("legs")?.optJSONObject(0)?.optJSONArray("steps")
        if (steps != null) for (i in 0 until steps.length()) {
            val step = steps.optJSONObject(i) ?: continue
            val maneuver = step.optJSONObject("maneuver") ?: continue
            val location = maneuver.optJSONArray("location") ?: continue
            val lon = location.optDouble(0, Double.NaN)
            val lat = location.optDouble(1, Double.NaN)
            if (!lat.isFinite() || !lon.isFinite()) continue
            val type = maneuver.optString("type")
            val modifier = maneuver.optString("modifier")
            val road = step.optString("name").takeIf { it.isNotBlank() }
            val phrase = if (english) when (type) {
                "depart" -> "Head out"
                "arrive" -> "You have arrived"
                "turn" -> when (modifier) {
                    "left", "sharp left", "slight left" -> "Turn left"
                    "right", "sharp right", "slight right" -> "Turn right"
                    "uturn" -> "Make a U-turn"
                    else -> "Change direction"
                }
                "roundabout", "rotary" -> "Enter the roundabout"
                "merge" -> "Merge onto the road"
                "fork" -> if (modifier.contains("left")) "Keep left at the fork" else "Keep right at the fork"
                "on ramp" -> "Take the ramp"
                "off ramp" -> "Take the exit ramp"
                "end of road" -> if (modifier.contains("left")) "Turn left at the end of the road" else "Turn right at the end of the road"
                else -> "Continue straight"
            } else when (type) {
                "depart" -> "ابدأ السير"
                "arrive" -> "وصلت إلى وجهتك"
                "turn" -> when (modifier) {
                    "left", "sharp left", "slight left" -> "انعطف يساراً"
                    "right", "sharp right", "slight right" -> "انعطف يميناً"
                    "uturn" -> "استدر للخلف"
                    else -> "غيّر اتجاهك"
                }
                "roundabout", "rotary" -> "ادخل الدوار"
                "merge" -> "اندمج مع الطريق"
                "fork" -> if (modifier.contains("left")) "التزم بالفرع الأيسر" else "التزم بالفرع الأيمن"
                "on ramp" -> "اسلك المنحدر"
                "off ramp" -> "اخرج من المنحدر"
                "end of road" -> if (modifier.contains("left")) "عند نهاية الطريق انعطف يساراً" else "عند نهاية الطريق انعطف يميناً"
                else -> "واصل السير"
            }
            val text = if (road != null && type != "arrive") phrase + (if (english) " toward " else " باتجاه ") + road else phrase
            val index = nearestIndex(points, lat, lon)
            val along = cumulative[index]
            instructions += RouteInstruction(text, lat, lon, index)
            maneuvers += ManeuverV3(GeoPointV3(lat, lon), text, type + if (modifier.isBlank()) "" else "/$modifier", along)
        }
        val roadRoute = RoadRouteV3(
            points = points,
            distanceM = item.optDouble("distance", cumulative.last()).coerceAtLeast(1.0),
            durationS = item.optDouble("duration", 0.0).coerceAtLeast(0.0),
            maneuvers = maneuvers,
            provider = "OSRM / OpenStreetMap"
        )
        val alternatives = candidates.drop(1).map { candidate ->
            RouteAlternative(candidate.second.map { it.lat to it.lon },
                candidate.first.optDouble("distance", 0.0),
                candidate.first.optDouble("duration", 0.0))
        }
        val displayPlan = RoutePlan(points.map { it.lat to it.lon }, roadRoute.distanceM, roadRoute.durationS, instructions, alternatives)
        NavigationRouteBundleV3(roadRoute, alternatives, displayPlan)
    }

    override suspend fun calculate(
        origin: LocationFixV3,
        destination: GeoPointV3,
        alternatives: Int
    ): List<RoadRouteV3> = listOf(buildRoute(origin, destination, english = false).roadRoute)

    private fun nearestIndex(points: List<GeoPointV3>, lat: Double, lon: Double): Int {
        var best = 0
        var distance = Double.MAX_VALUE
        for (i in points.indices) {
            val d = NavigationMathV3.distance(points[i], GeoPointV3(lat, lon))
            if (d < distance) { distance = d; best = i }
        }
        return best
    }
}


/** Lower is better. Direction is ignored when speed/accuracy make course unreliable. */
internal fun routeAlternativesForEconomyMode(economyMode:Boolean):Int = if(economyMode) 1 else 3

internal fun routeCandidateScore(
    origin: LocationFixV3,
    routePoints: List<GeoPointV3>,
    durationSeconds: Double
): Double {
    if (routePoints.size < 2 || !durationSeconds.isFinite()) return Double.MAX_VALUE
    val startGap = NavigationMathV3.distance(origin.point, routePoints.first())
    val headingPenalty = if (origin.bearingDeg != null && origin.speedMps >= 3.0 && origin.accuracyM <= 25.0) {
        NavigationMathV3.angle(origin.bearingDeg, NavigationMathV3.bearing(routePoints[0], routePoints[1])) * 1.2
    } else 0.0
    return durationSeconds + startGap.coerceAtMost(1500.0) * 0.35 + headingPenalty
}
