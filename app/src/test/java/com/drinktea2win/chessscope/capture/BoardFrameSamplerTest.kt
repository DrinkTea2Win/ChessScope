package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardFrameSamplerTest {
    @Test
    fun keepsGridSamplesApproximatelySquareOnPortraitDisplay() {
        assertEquals(142, BoardFrameSampler.recommendedRows(1080, 2400, 64))
    }

    @Test
    fun keepsGridSamplesApproximatelySquareOnLandscapeDisplay() {
        assertEquals(36, BoardFrameSampler.recommendedRows(1920, 1080, 64))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidSourceDimensions() {
        BoardFrameSampler.recommendedRows(0, 1080, 64)
    }
}
