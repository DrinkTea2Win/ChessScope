package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardRegionTest {
    @Test
    fun fullFrameSquareCentersCoverEightByEightGrid() {
        val region = BoardRegion.FULL_FRAME

        assertEquals(0.0625, region.squareCenter(0, 0).first, 0.000001)
        assertEquals(0.0625, region.squareCenter(0, 0).second, 0.000001)
        assertEquals(0.9375, region.squareCenter(7, 7).first, 0.000001)
        assertEquals(0.9375, region.squareCenter(7, 7).second, 0.000001)
    }

    @Test
    fun calibratedRegionMapsSquareCentersInsideItsBounds() {
        val region = BoardRegion(0.1, 0.2, 0.9, 0.8)

        assertEquals(0.15, region.squareCenter(0, 0).first, 0.000001)
        assertEquals(0.2375, region.squareCenter(0, 0).second, 0.000001)
        assertEquals(0.85, region.squareCenter(7, 7).first, 0.000001)
        assertEquals(0.7625, region.squareCenter(7, 7).second, 0.000001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyRegion() {
        BoardRegion(0.5, 0.2, 0.5, 0.8)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsCoordinatesOutsideDisplay() {
        BoardRegion(-0.1, 0.0, 0.9, 1.0)
    }
}
