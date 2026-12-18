package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SquareImageTensorExtractorTest {
    private fun boardGrid(): RgbGrid {
        val size = 256
        val red = IntArray(size * size)
        val green = IntArray(size * size)
        val blue = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val file = x / 32
                val rank = y / 32
                val index = y * size + x
                val light = (file + rank) % 2 == 0
                red[index] = if (light) 220 else 90
                green[index] = if (light) 210 else 100
                blue[index] = if (light) 195 else 115
            }
        }
        return RgbGrid(size, size, size, size, red, green, blue)
    }

    @Test
    fun extractsExactly64FixedSizeNormalizedPatches() {
        val tensors = SquareImageTensorExtractor().extract(
            boardGrid(),
            BoardRegion.FULL_FRAME
        )

        assertNotNull(tensors)
        assertEquals(64, tensors!!.size)
        assertEquals(0, tensors.first().file)
        assertEquals(0, tensors.first().rank)
        assertEquals(7, tensors.last().file)
        assertEquals(7, tensors.last().rank)
        tensors.forEach {
            assertEquals(32 * 32 * 3, it.rgb.size)
            assertEquals(true, it.rgb.all { value -> value in 0.0f..1.0f })
        }
    }

    @Test
    fun mapsAlternatingSquareColorsToCorrectRankAndFile() {
        val tensors = SquareImageTensorExtractor(
            outputWidth = 8,
            outputHeight = 8,
            innerMargin = 0.0
        ).extract(boardGrid(), BoardRegion.FULL_FRAME)!!

        val a8 = tensors.single { it.file == 0 && it.rank == 0 }
        val b8 = tensors.single { it.file == 1 && it.rank == 0 }
        assertEquals(true, a8.channel(4, 4, 0) > b8.channel(4, 4, 0))
        assertEquals(true, a8.channel(4, 4, 1) > b8.channel(4, 4, 1))
    }

    @Test
    fun supportsOffsetBoardRegionAndExcludesOutsidePixels() {
        val grid = boardGrid()
        val region = BoardRegion(0.125, 0.125, 0.875, 0.875)
        val tensors = SquareImageTensorExtractor(
            outputWidth = 4,
            outputHeight = 4,
            innerMargin = 0.0
        ).extract(grid, region)

        assertNotNull(tensors)
        assertEquals(64, tensors!!.size)
    }

    @Test
    fun rejectsBoardTooSmallForSampling() {
        val grid = RgbGrid(16, 16, 16, 16, IntArray(256), IntArray(256), IntArray(256))
        assertNull(
            SquareImageTensorExtractor().extract(
                grid,
                BoardRegion(0.0, 0.0, 0.5, 0.5)
            )
        )
    }
}
