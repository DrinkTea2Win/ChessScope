package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardOrientationTrackerTest {
    private fun estimate(orientation: BoardOrientation) = BoardOrientationEstimate(
        orientation = orientation,
        confidence = 0.8,
        topWhiteHints = 4,
        bottomWhiteHints = 0,
        topBlackHints = 0,
        bottomBlackHints = 4
    )

    @Test
    fun requiresTwoMatchingSamplesByDefault() {
        val tracker = BoardOrientationTracker()
        assertNull(tracker.update(estimate(BoardOrientation.WHITE_AT_TOP)))
        assertEquals(
            BoardOrientation.WHITE_AT_TOP,
            tracker.update(estimate(BoardOrientation.WHITE_AT_TOP))
        )
    }

    @Test
    fun conflictingSampleStartsNewConfirmation() {
        val tracker = BoardOrientationTracker()
        tracker.update(estimate(BoardOrientation.WHITE_AT_TOP))
        assertNull(tracker.update(estimate(BoardOrientation.WHITE_AT_BOTTOM)))
        assertEquals(
            BoardOrientation.WHITE_AT_BOTTOM,
            tracker.update(estimate(BoardOrientation.WHITE_AT_BOTTOM))
        )
    }

    @Test
    fun unknownEstimateClearsPendingAndConfirmedState() {
        val tracker = BoardOrientationTracker()
        tracker.update(estimate(BoardOrientation.WHITE_AT_TOP))
        assertNull(tracker.update(null))
        assertNull(tracker.update(estimate(BoardOrientation.WHITE_AT_TOP)))
    }

    @Test
    fun resetRequiresFreshConfirmation() {
        val tracker = BoardOrientationTracker()
        tracker.update(estimate(BoardOrientation.WHITE_AT_BOTTOM))
        tracker.reset()
        assertNull(tracker.update(estimate(BoardOrientation.WHITE_AT_BOTTOM)))
    }
}
