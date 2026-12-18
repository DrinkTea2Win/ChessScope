package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RgbSquareFeatureExtractorTest {
    @Test
    fun extractsRgbStatisticsForAll64Squares() {
        val columns = 64
        val rows = 64
        val red = IntArray(columns * rows) { 40 }
        val green = IntArray(columns * rows) { 80 }
        val blue = IntArray(columns * rows) { 120 }
        for (y in 16 until 48) {
            for (x in 16 until 48) {
                val index = y * columns + x
                red[index] = 200
                green[index] = 100
                blue[index] = 50
            }
        }
        val grid = RgbGrid(640, 640, columns, rows, red, green, blue)

        val features = RgbSquareFeatureExtractor().extract(grid, BoardRegion(0.0, 0.0, 1.0, 1.0))

        assertNotNull(features)
        assertEquals(64, features!!.size)
        assertEquals(200.0, features[9].meanRed, 0.001)
        assertEquals(100.0, features[9].meanGreen, 0.001)
        assertEquals(50.0, features[9].meanBlue, 0.001)
        assertEquals(150.0, features[9].meanChroma, 0.001)
        assertEquals(0.0, features[9].averageChannelDeviation, 0.001)
    }

    @Test
    fun preservesRankMajorOrdering() {
        val grid = RgbGrid(
            640, 640, 64, 64,
            IntArray(4096) { 10 },
            IntArray(4096) { 20 },
            IntArray(4096) { 30 }
        )

        val features = RgbSquareFeatureExtractor().extract(grid, BoardRegion(0.0, 0.0, 1.0, 1.0))

        assertEquals(0, features!!.first().file)
        assertEquals(0, features.first().rank)
        assertEquals(7, features.last().file)
        assertEquals(7, features.last().rank)
    }
}
