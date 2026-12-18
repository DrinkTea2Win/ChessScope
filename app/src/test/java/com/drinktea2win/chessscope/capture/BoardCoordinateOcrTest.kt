package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardCoordinateOcrTest {
    @Test
    fun edgePositionMappingUsesBoardRelativeCoordinates() {
        val region = BoardRegion(0.1, 0.2, 0.9, 0.8)
        val y = 0.2 + 0.75 * (0.8 - 0.2)
        val x = 0.1 + 0.125 * (0.9 - 0.1)
        assertEquals(0.65, (y - region.top) / (region.bottom - region.top), 0.0001)
        assertEquals(0.125, (x - region.left) / (region.right - region.left), 0.0001)
    }
}
