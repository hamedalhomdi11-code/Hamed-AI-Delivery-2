package com.hamed.delivery2

import org.json.JSONObject

/**
 * Applies signed remote ranking rules to the real nearby-cluster list.
 *
 * Only measured inputs are populated from the database/device. Signals that this
 * host does not currently receive (live demand, customer popularity, menu variety,
 * road accessibility and time-of-day fit) remain neutral at 0.5 rather than being
 * fabricated. Existing database order is the stable tie-breaker.
 */
object RemoteClusterRanking {
    private data class Ranked(
        val originalIndex: Int,
        val cluster: RestaurantCluster,
        val score: Double
    )

    fun rank(
        clusters: List<RestaurantCluster>,
        latitude: Double,
        longitude: Double,
        rules: JSONObject?
    ): List<RestaurantCluster> {
        if (rules == null || clusters.size < 2) return clusters
        val ranked = ArrayList<Ranked>(clusters.size)
        for ((index, cluster) in clusters.withIndex()) {
            val distance = ClusterEngine.distance(latitude, longitude, cluster.latitude, cluster.longitude)
            if (!distance.isFinite()) return clusters
            val preference = ((ClusterLearningStore.adjustment(cluster.id) - 0.8) / 0.4).coerceIn(0.0, 1.0)
            val input = RemoteScoreInput(
                distanceMeters = distance,
                demand = 0.5,
                popularity = 0.5,
                variety = 0.5,
                accessibility = 0.5,
                timeFit = 0.5,
                restaurantCount = cluster.count.toDouble(),
                localPreference = preference
            )
            val result = RemoteRuleEngine.evaluate(rules, input) ?: return clusters
            ranked += Ranked(index, cluster, result.score)
        }
        return ranked.sortedWith(
            compareByDescending<Ranked> { it.score }.thenBy { it.originalIndex }
        ).map { it.cluster }
    }
}
