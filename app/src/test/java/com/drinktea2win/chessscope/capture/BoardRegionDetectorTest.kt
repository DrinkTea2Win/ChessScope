package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BoardRegionDetectorTest {
    @Test
    fun findsAlternatingEightByEightBoardInsideFrame() {
        val columns = 64
        val rows = 64
        val pixels = IntArray(columns * rows) { 90 }

        for (y in 12 until 44) {
            for (x in 16 until 48) {
                val file = (x - 16) / 4
                val rank = (y - 12) / 4
                pixels[y * columns + x] =
                    if ((file + rank) % 2 == 0) 210 else 35
            }
        }

        val grid = LumaGrid(1280, 720, columns, rows, pixels)
        val detection = BoardRegionDetector().detect(grid)

        assertNotNull(detection)
        assertEquals(0.25, detection!!.region.left, 0.04)
        assertEquals(0.1875, detection.region.top, 0.04)
        assertEquals(0.75, detection.region.right, 0.04)
        assertEquals(0.6875, detection.region.bottom, 0.04)
        assertEquals(1.0, detection.confidence, 0.0001)
    }

    @Test
    fun rejectsUniformImage() {
        val grid = LumaGrid(800, 600, 64, 64, IntArray(64 * 64) { 120 })

        assertNull(BoardRegionDetector().detect(grid))
    }

    @Test
    fun rejectsAlternatingVerticalStripesWithoutCheckerPattern() {
        val columns = 64
        val rows = 64
        val pixels = IntArray(columns * rows) { index ->
            val x = index % columns
            if (x in 16 until 48 && ((x - 16) / 4) % 2 == 0) 210 else 35
        }
        val grid = LumaGrid(1080, 1920, columns, rows, pixels)

        assertNull(BoardRegionDetector().detect(grid))
    }

    @Test
    fun toleratesSmallPixelNoiseInsideCheckerboardCells() {
        val columns = 64
        val rows = 64
        val pixels = IntArray(columns * rows) { 90 }
        for (y in 12 until 44) {
            for (x in 16 until 48) {
                val file = (x - 16) / 4
                val rank = (y - 12) / 4
                val base = if ((file + rank) % 2 == 0) 210 else 35
                pixels[y * columns + x] = if (x % 4 == 0 && y % 4 == 0) 255 else base
            }
        }
        val grid = LumaGrid(1080, 1920, columns, rows, pixels)

        assertNotNull(BoardRegionDetector().detect(grid))
    }

}
