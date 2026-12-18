package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PieceSideEstimatorTest {
    private fun boardFeatures(): MutableList<RgbSquareFeature> =
        MutableList(64) { index ->
            val file = index % 8
            val rank = index / 8
            val base = if ((file + rank) % 2 == 0) 190.0 else 60.0
            RgbSquareFeature(file, rank, base, base, base, 0.0, 0.0, 0.0, 9)
        }

    private fun occupiedBoard(): MutableList<SquareOccupancyResult> =
        MutableList(64) { index ->
            SquareOccupancyResult(
                index % 8, index / 8,
                SquareOccupancy.LIKELY_EMPTY, 0.0
            )
        }.also {
            it[0] = it[0].copy(occupancy = SquareOccupancy.LIKELY_OCCUPIED)
            it[1] = it[1].copy(occupancy = SquareOccupancy.LIKELY_OCCUPIED)
        }

    @Test
    fun suggestsLightSideForBrighterOccupiedSquare() {
        val features = boardFeatures()
        features[0] = features[0].copy(meanRed = 225.0, meanGreen = 225.0, meanBlue = 225.0)

        val results = PieceSideEstimator().estimate(features, occupiedBoard())

        assertNotNull(results)
        assertEquals(PieceSideCandidate.LIGHT_SIDE, results!![0].candidate)
    }

    @Test
    fun suggestsDarkSideForDarkerOccupiedSquare() {
        val features = boardFeatures()
        features[1] = features[1].copy(meanRed = 25.0, meanGreen = 25.0, meanBlue = 25.0)

        val results = PieceSideEstimator().estimate(features, occupiedBoard())

        assertEquals(PieceSideCandidate.DARK_SIDE, results!![1].candidate)
    }

    @Test
    fun leavesUnoccupiedAndWeakSignalsUnknown() {
        val features = boardFeatures()
        val results = PieceSideEstimator().estimate(features, occupiedBoard())

        assertEquals(PieceSideCandidate.UNKNOWN, results!![0].candidate)
        assertEquals(PieceSideCandidate.UNKNOWN, results[2].candidate)
    }

    @Test
    fun occupiedSquaresDoNotInfluenceBackgroundBaseline() {
        val features = boardFeatures()
        features[0] = features[0].copy(meanRed = 230.0, meanGreen = 230.0, meanBlue = 230.0)
        features[2] = features[2].copy(meanRed = 220.0, meanGreen = 220.0, meanBlue = 220.0)

        val occupancy = occupiedBoard().also {
            it[2] = it[2].copy(occupancy = SquareOccupancy.LIKELY_OCCUPIED)
        }

        val results = PieceSideEstimator().estimate(features, occupancy)

        assertEquals(PieceSideCandidate.LIGHT_SIDE, results!![0].candidate)
        assertEquals(PieceSideCandidate.LIGHT_SIDE, results[2].candidate)
    }

    @Test
    fun returnsUnknownWhenThereAreTooFewEmptyBackgroundSquares() {
        val features = boardFeatures()
        val occupancy = occupiedBoard()
        for (index in 2 until 64) {
            occupancy[index] = occupancy[index].copy(occupancy = SquareOccupancy.LIKELY_OCCUPIED)
        }

        val results = PieceSideEstimator().estimate(features, occupancy)

        assertNotNull(results)
        assertEquals(64, results!!.size)
        assertEquals(PieceSideCandidate.UNKNOWN, results[0].candidate)
    }

    @Test
    fun rejectsIncompleteInputs() {
        assertNull(PieceSideEstimator().estimate(boardFeatures().dropLast(1), occupiedBoard()))
    }
}
