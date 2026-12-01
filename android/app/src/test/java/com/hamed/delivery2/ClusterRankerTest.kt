package com.hamed.delivery2

import com.hamed.delivery2.core.ClusterRanker
import com.hamed.delivery2.core.RestaurantCluster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClusterRankerTest {
    @Test fun excludesClustersOutsideRadiusAndInvalidRows() {
        val result = ClusterRanker.rank(
            24.7136, 46.6753,
            listOf(
                RestaurantCluster("near", 24.7140, 46.6753, 8, 100.0),
                RestaurantCluster("far", 25.0, 46.6753, 30, 80.0),
                RestaurantCluster("bad", 24.71, 46.67, 0, 40.0)
            ),
            maxDistanceMeters = 2_000.0
        )
        assertEquals(listOf("near"), result.map { it.cluster.id })
    }

    @Test fun nearbyDenseCompactClusterRanksAboveSparseDistantCluster() {
        val result = ClusterRanker.rank(
            24.7136, 46.6753,
            listOf(
                RestaurantCluster("dense-near", 24.7140, 46.6753, 24, 90.0),
                RestaurantCluster("sparse-far", 24.7350, 46.6753, 4, 240.0)
            )
        )
        assertEquals("dense-near", result.first().cluster.id)
        assertTrue(result.first().score > result.last().score)
    }

    @Test fun haversineReturnsZeroForSamePoint() {
        assertEquals(0.0, ClusterRanker.haversineMeters(24.7, 46.6, 24.7, 46.6), 0.001)
    }
}
