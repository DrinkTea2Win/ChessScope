package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardChangeDetectorTest {
    private fun features(): MutableList<RgbSquareFeature> =
        MutableList(64) { index ->
            val file = index % 8
            val rank = index / 8
            val value = if ((file + rank) % 2 == 0) 190.0 else 60.0
            RgbSquareFeature(file, rank, value, value, value, 0.0, 0.0, 0.0, 9)
        }

    @Test
    fun reportsOnlySquaresWithMeaningfulBrightnessChanges() {
        val previous = features()
        val current = features()
        current[10] = current[10].copy(meanRed = 225.0, meanGreen = 225.0, meanBlue = 225.0)
        current[20] = current[20].copy(meanRed = 20.0, meanGreen = 20.0, meanBlue = 20.0)

        val change = BoardChangeDetector().detect(previous, current)

        assertEquals(listOf(2 to 1, 4 to 2), change!!.changedSquares)
        assertEquals(130.0, change.maximumBrightnessDelta, 0.001)
    }

    @Test
    fun ignoresSmallVisualNoise() {
        val previous = features()
        val current = features()
        current[0] = current[0].copy(meanRed = 200.0, meanGreen = 200.0, meanBlue = 200.0)

        val change = BoardChangeDetector().detect(previous, current)

        assertEquals(emptyList<Pair<Int, Int>>(), change!!.changedSquares)
    }

    @Test
    fun rejectsIncompleteOrDuplicateBoards() {
        assertNull(BoardChangeDetector().detect(features().dropLast(1), features()))
        val duplicate = features().also { it[1] = it[1].copy(file = 0, rank = 0) }
        assertNull(BoardChangeDetector().detect(features(), duplicate))
    }
}
