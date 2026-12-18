package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SquareFeatureExtractorTest {
    @Test
    fun extracts64FeaturesInRankMajorOrder() {
        val columns = 64
        val rows = 64
        val pixels = IntArray(columns * rows) { 20 }
        for (y in 12 until 44) {
            for (x in 16 until 48) {
                pixels[y * columns + x] = 120
            }
        }
        val grid = LumaGrid(1280, 720, columns, rows, pixels)

        val features = SquareFeatureExtractor().extract(
            grid,
            BoardRegion(0.25, 0.1875, 0.75, 0.6875)
        )

        assertNotNull(features)
        assertEquals(64, features!!.size)
        assertEquals(0, features.first().file)
        assertEquals(0, features.first().rank)
        assertEquals(7, features.last().file)
        assertEquals(7, features.last().rank)
        assertEquals(120.0, features.first().meanLuma, 0.001)
        assertEquals(0.0, features.first().standardDeviation, 0.001)
    }

    @Test
    fun returnsNullWhenBoardIsTooSmallForSampling() {
        val grid = LumaGrid(100, 100, 64, 64, IntArray(64 * 64) { 100 })
        val tinyRegion = BoardRegion(0.1, 0.1, 0.2, 0.2)

        assertEquals(null, SquareFeatureExtractor().extract(grid, tinyRegion))
    }
}
