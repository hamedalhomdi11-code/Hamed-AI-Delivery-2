package com.hamed.delivery2

data class RouteOverviewBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
) {
    init {
        require(south in -90.0..90.0 && north in -90.0..90.0 && south <= north)
        require(west in -180.0..180.0 && east in -180.0..180.0 && west <= east)
    }
}

object RouteOverviewBoundsCalculator {
    /**
     * Returns geographic bounds for the active route and optionally the latest
     * driver position. Invalid route coordinates fail closed instead of producing
     * a misleading camera update.
     */
    fun calculate(
        routePoints: List<Pair<Double, Double>>,
        currentPosition: Pair<Double, Double>? = null
    ): RouteOverviewBounds? {
        if (routePoints.size < 2) return null
        val points = if (currentPosition == null) routePoints else routePoints + currentPosition
        if (points.any { (lat, lon) -> !lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0 }) return null
        return RouteOverviewBounds(
            south = points.minOf { it.first },
            west = points.minOf { it.second },
            north = points.maxOf { it.first },
            east = points.maxOf { it.second }
        )
    }
}
