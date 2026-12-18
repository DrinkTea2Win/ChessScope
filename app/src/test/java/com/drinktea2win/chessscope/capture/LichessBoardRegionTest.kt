package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Synthetic portrait-layout regression tests based on the geometry and
 * appearance of the supplied Lichess Android screenshots.
 *
 * These tests validate localization only; they do not contain screenshots
 * or perform piece recognition.
 */
class LichessBoardRegionTest {
    @Test
    fun detectsWidePortraitBoardWithLargeUiMargins() {
        val columns = 64
        val rows = 142
        val boardTop = 44
        val boardSide = 64
        val pixels = IntArray(columns * rows) { 18 }

        paintBoard(
            pixels = pixels,
            columns = columns,
            top = boardTop,
            side = boardSide
        )

        val detection = BoardRegionDetector().detect(
            LumaGrid(691, 1536, columns, rows, pixels)
        )

        assertNotNull(detection)
        detection!!
        assertEquals(0.0, detection.region.left, 0.04)
        assertEquals(boardTop.toDouble() / rows, detection.region.top, 0.04)
        assertEquals(1.0, detection.region.right, 0.04)
        assertEquals((boardTop + boardSide).toDouble() / rows, detection.region.bottom, 0.04)
        assertEquals(true, detection.confidence >= 0.30)
    }

    @Test
    fun detectsBoardDespiteLastMoveHighlightsAndPieceLikePatches() {
        val columns = 64
        val rows = 142
        val boardTop = 44
        val boardSide = 64
        val pixels = IntArray(columns * rows) { 18 }

        paintBoard(pixels, columns, boardTop, boardSide)

        // Simulate two tinted last-move squares without changing the
        // underlying checkerboard geometry.
        paintSquare(pixels, columns, boardTop, boardSide, file = 4, rank = 4, value = 118)
        paintSquare(pixels, columns, boardTop, boardSide, file = 6, rank = 7, value = 132)

        // Simulate compact dark/light piece silhouettes in several cells.
        paintPiecePatch(pixels, columns, boardTop, boardSide, file = 0, rank = 0, value = 12)
        paintPiecePatch(pixels, columns, boardTop, boardSide, file = 4, rank = 3, value = 245)
        paintPiecePatch(pixels, columns, boardTop, boardSide, file = 2, rank = 5, value = 12)

        val detection = BoardRegionDetector().detect(
            LumaGrid(691, 1536, columns, rows, pixels)
        )

        assertNotNull(detection)
        detection!!
        assertEquals(0.0, detection.region.left, 0.04)
        assertEquals(boardTop.toDouble() / rows, detection.region.top, 0.04)
        assertEquals(1.0, detection.region.right, 0.04)
        assertEquals((boardTop + boardSide).toDouble() / rows, detection.region.bottom, 0.04)
    }

    private fun paintBoard(
        pixels: IntArray,
        columns: Int,
        top: Int,
        side: Int
    ) {
        for (y in top until top + side) {
            for (x in 0 until columns) {
                val file = (x * 8 / columns).coerceIn(0, 7)
                val rank = ((y - top) * 8 / side).coerceIn(0, 7)
                // Approximate Lichess' muted blue-grey and pale-grey squares.
                pixels[y * columns + x] =
                    if ((file + rank) % 2 == 0) 188 else 112
            }
        }
    }

    private fun paintSquare(
        pixels: IntArray,
        columns: Int,
        top: Int,
        side: Int,
        file: Int,
        rank: Int,
        value: Int
    ) {
        val left = file * columns / 8
        val right = (file + 1) * columns / 8
        val squareTop = top + rank * side / 8
        val squareBottom = top + (rank + 1) * side / 8
        for (y in squareTop until squareBottom) {
            for (x in left until right) {
                pixels[y * columns + x] = value
            }
        }
    }

    private fun paintPiecePatch(
        pixels: IntArray,
        columns: Int,
        top: Int,
        side: Int,
        file: Int,
        rank: Int,
        value: Int
    ) {
        val centerX = (file + 0.5) * columns / 8.0
        val centerY = top + (rank + 0.5) * side / 8.0
        for (y in (centerY - 2).toInt()..(centerY + 2).toInt()) {
            for (x in (centerX - 2).toInt()..(centerX + 2).toInt()) {
                if (x in 0 until columns && y in top until top + side) {
                    pixels[y * columns + x] = value
                }
            }
        }
    }
}
