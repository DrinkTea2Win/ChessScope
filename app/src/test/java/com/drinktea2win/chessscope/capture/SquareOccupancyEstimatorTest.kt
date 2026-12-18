package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SquareOccupancyEstimatorTest {
    private fun emptyBoardFeatures(): MutableList<BoardSquareFeature> =
        MutableList(64) { index ->
            val file = index % 8
            val rank = index / 8
            val base = if ((file + rank) % 2 == 0) 190.0 else 60.0
            BoardSquareFeature(file, rank, base, 1.0, 0.0, 9)
        }

    @Test
    fun marksUniformSquaresAsLikelyEmpty() {
        val results = SquareOccupancyEstimator().estimate(emptyBoardFeatures())

        assertNotNull(results)
        assertEquals(64, results!!.size)
        assertEquals(SquareOccupancy.LIKELY_EMPTY, results.first().occupancy)
    }

    @Test
    fun flagsSquareWithStrongTextureAsLikelyOccupied() {
        val features = emptyBoardFeatures()
        features[27] = features[27].copy(standardDeviation = 35.0)

        val results = SquareOccupancyEstimator().estimate(features)

        assertEquals(SquareOccupancy.LIKELY_OCCUPIED, results!![27].occupancy)
    }

    @Test
    fun rejectsIncompleteFeatureSet() {
        assertNull(SquareOccupancyEstimator().estimate(emptyBoardFeatures().dropLast(1)))
    }

    @Test
    fun rejectsDuplicateSquareCoordinates() {
        val features = emptyBoardFeatures()
        features[63] = features[0]

        assertNull(SquareOccupancyEstimator().estimate(features))
    }
}
