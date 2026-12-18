package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardCoordinateLabelEstimatorTest {
    private val estimator = BoardCoordinateLabelEstimator()

    private fun rankLabels(top: Int, bottom: Int) = listOf(
        BoardCoordinateLabel(top.toString(), BoardLabelEdge.LEFT, 0.05),
        BoardCoordinateLabel("6", BoardLabelEdge.LEFT, 0.30),
        BoardCoordinateLabel("4", BoardLabelEdge.LEFT, 0.60),
        BoardCoordinateLabel(bottom.toString(), BoardLabelEdge.LEFT, 0.95)
    )

    @Test
    fun detectsWhiteAtTopFromRankLabels() {
        assertEquals(
            BoardOrientation.WHITE_AT_TOP,
            estimator.estimate(rankLabels(1, 8))
        )
    }

    @Test
    fun detectsWhiteAtBottomFromRankLabels() {
        assertEquals(
            BoardOrientation.WHITE_AT_BOTTOM,
            estimator.estimate(rankLabels(8, 1))
        )
    }

    @Test
    fun fileLabelsConfirmOrientation() {
        val labels = rankLabels(1, 8) + listOf(
            BoardCoordinateLabel("h", BoardLabelEdge.BOTTOM, 0.05),
            BoardCoordinateLabel("f", BoardLabelEdge.BOTTOM, 0.30),
            BoardCoordinateLabel("c", BoardLabelEdge.BOTTOM, 0.70),
            BoardCoordinateLabel("a", BoardLabelEdge.BOTTOM, 0.95)
        )
        assertEquals(BoardOrientation.WHITE_AT_TOP, estimator.estimate(labels))
    }

    @Test
    fun conflictingFileLabelsRejectRankGuess() {
        val labels = rankLabels(1, 8) + listOf(
            BoardCoordinateLabel("a", BoardLabelEdge.BOTTOM, 0.05),
            BoardCoordinateLabel("c", BoardLabelEdge.BOTTOM, 0.30),
            BoardCoordinateLabel("f", BoardLabelEdge.BOTTOM, 0.70),
            BoardCoordinateLabel("h", BoardLabelEdge.BOTTOM, 0.95)
        )
        assertNull(estimator.estimate(labels))
    }

    @Test
    fun rejectsInsufficientOrUnorderedRankLabels() {
        assertNull(
            estimator.estimate(
                listOf(
                    BoardCoordinateLabel("1", BoardLabelEdge.LEFT, 0.05),
                    BoardCoordinateLabel("8", BoardLabelEdge.LEFT, 0.95)
                )
            )
        )
        assertNull(
            estimator.estimate(
                rankLabels(1, 8).map { it.copy(position = 0.5) }
            )
        )
    }

    @Test
    fun rejectsInvalidPositionsAndUnexpectedRankSequence() {
        assertNull(
            estimator.estimate(rankLabels(2, 7))
        )
        assertNull(
            estimator.estimate(rankLabels(1, 8) + BoardCoordinateLabel("a", BoardLabelEdge.TOP, Double.NaN))
        )
    }
}
