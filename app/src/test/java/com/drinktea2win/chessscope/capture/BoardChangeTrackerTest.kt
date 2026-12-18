package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardChangeTrackerTest {
    private fun features(): MutableList<RgbSquareFeature> =
        MutableList(64) { index ->
            val file = index % 8
            val rank = index / 8
            val value = if ((file + rank) % 2 == 0) 190.0 else 60.0
            RgbSquareFeature(file, rank, value, value, value, 0.0, 0.0, 0.0, 9)
        }

    private fun movedFeatures(): MutableList<RgbSquareFeature> =
        features().also {
            it[10] = it[10].copy(meanRed = 225.0, meanGreen = 225.0, meanBlue = 225.0)
            it[20] = it[20].copy(meanRed = 20.0, meanGreen = 20.0, meanBlue = 20.0)
        }

    @Test
    fun confirmsOnlyAfterSameChangePersistsAcrossSamples() {
        val tracker = BoardChangeTracker()
        assertNull(tracker.update(features()))
        assertNull(tracker.update(movedFeatures()))

        val confirmed = tracker.update(movedFeatures())

        assertEquals(listOf(2 to 1, 4 to 2), confirmed!!.changedSquares)
        assertNull(tracker.update(movedFeatures()))
    }

    @Test
    fun cancelsPendingChangeWhenBoardReturnsToBaseline() {
        val tracker = BoardChangeTracker()
        tracker.update(features())
        assertNull(tracker.update(movedFeatures()))

        assertNull(tracker.update(features()))
        assertNull(tracker.update(movedFeatures()))
    }

    @Test
    fun resetRequiresFreshBaseline() {
        val tracker = BoardChangeTracker()
        tracker.update(features())
        tracker.reset()

        assertNull(tracker.update(movedFeatures()))
    }
}
