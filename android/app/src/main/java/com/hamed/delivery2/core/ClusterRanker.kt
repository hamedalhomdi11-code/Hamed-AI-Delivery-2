package com.hamed.delivery2.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class RestaurantCluster(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val restaurantCount: Int,
    val radiusMeters: Double
)

data class RankedCluster(
    val cluster: RestaurantCluster,
    val distanceMeters: Double,
    val score: Double
)

/**
 * Deterministic density/proximity ranking for mapped restaurant clusters.
 * It deliberately does not claim to predict live orders or courier demand.
 */
object ClusterRanker {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun rank(
        latitude: Double,
        longitude: Double,
        clusters: List<RestaurantCluster>,
        maxDistanceMeters: Double = 10_000.0
    ): List<RankedCluster> {
        require(latitude in -90.0..90.0)
        require(longitude in -180.0..180.0)
        require(maxDistanceMeters > 0.0)

        val candidates = clusters.mapNotNull { cluster ->
            if (cluster.restaurantCount <= 0 || cluster.radiusMeters < 0.0 ||
                cluster.latitude !in -90.0..90.0 || cluster.longitude !in -180.0..180.0
            ) return@mapNotNull null
            val distance = haversineMeters(latitude, longitude, cluster.latitude, cluster.longitude)
            if (distance > maxDistanceMeters) null else cluster to distance
        }
        if (candidates.isEmpty()) return emptyList()

        val maxCount = candidates.maxOf { it.first.restaurantCount }.coerceAtLeast(1)
        return candidates.map { (cluster, distance) ->
            val proximity = 1.0 / (1.0 + distance / 1_000.0)
            val density = ln(1.0 + cluster.restaurantCount) / ln(1.0 + maxCount)
            val compactness = 1.0 / (1.0 + cluster.radiusMeters / 250.0)
            val score = 0.55 * proximity + 0.30 * density + 0.15 * compactness
            RankedCluster(cluster, distance, score)
        }.sortedWith(compareByDescending<RankedCluster> { it.score }.thenBy { it.distanceMeters })
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = Math.toRadians(lat2 - lat1)
        val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2) * sin(dp / 2) +
            cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        val bounded = min(1.0, max(0.0, a))
        return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(bounded), sqrt(1.0 - bounded))
    }
}
