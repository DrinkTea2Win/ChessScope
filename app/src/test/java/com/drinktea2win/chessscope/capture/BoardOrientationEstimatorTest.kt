package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardOrientationEstimatorTest {
    private val estimator = BoardOrientationEstimator()

    private fun hints(
        top: PieceSideCandidate,
        bottom: PieceSideCandidate,
        middle: PieceSideCandidate = PieceSideCandidate.UNKNOWN
    ): List<PieceSideResult> = (0..7).flatMap { rank ->
        (0..7).map { file ->
            val candidate = when (rank) {
                0 -> top
                7 -> bottom
                else -> middle
            }
            PieceSideResult(file, rank, candidate, 20.0)
        }
    }

    @Test
    fun detectsWhiteAtTop() {
        val result = estimator.estimate(
            hints(PieceSideCandidate.LIGHT_SIDE, PieceSideCandidate.DARK_SIDE)
        )
        assertEquals(BoardOrientation.WHITE_AT_TOP, result?.orientation)
    }

    @Test
    fun detectsWhiteAtBottom() {
        val result = estimator.estimate(
            hints(PieceSideCandidate.DARK_SIDE, PieceSideCandidate.LIGHT_SIDE)
        )
        assertEquals(BoardOrientation.WHITE_AT_BOTTOM, result?.orientation)
    }

    @Test
    fun refusesAmbiguousOrSparseEvidence() {
        assertNull(
            estimator.estimate(
                hints(PieceSideCandidate.UNKNOWN, PieceSideCandidate.UNKNOWN)
            )
        )
        assertNull(
            estimator.estimate(
                hints(PieceSideCandidate.LIGHT_SIDE, PieceSideCandidate.UNKNOWN)
            )
        )
    }

    @Test
    fun rejectsIncompleteAndDuplicateBoards() {
        val complete = hints(PieceSideCandidate.LIGHT_SIDE, PieceSideCandidate.DARK_SIDE)
        assertNull(estimator.estimate(complete.dropLast(1)))
        assertNull(estimator.estimate(complete.dropLast(1) + complete.first()))
    }
}
