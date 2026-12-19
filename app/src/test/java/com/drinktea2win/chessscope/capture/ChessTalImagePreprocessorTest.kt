package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChessTalImagePreprocessorTest {
    @Test
    fun areaResizePreservesConstantImage() {
        val source = IntArray(96 * 80) { 137 }
        val resized = ChessTalImagePreprocessor.resizeArea(
            source, 96, 80, 64, 64
        )
        assertEquals(64 * 64, resized.size)
        assertEquals(setOf(137), resized.toSet())
    }

    @Test
    fun areaResizeAveragesCoveredSourcePixels() {
        val source = intArrayOf(
            0, 100,
            200, 255
        )
        val resized = ChessTalImagePreprocessor.resizeArea(
            source, 2, 2, 1, 1
        )
        assertEquals(139, resized.single())
    }

    @Test
    fun lanczosResizePreservesConstantImage() {
        val source = IntArray(24 * 20) { 91 }
        val resized = ChessTalImagePreprocessor.resizeLanczos4(
            source, 24, 20, 64, 64
        )
        assertEquals(64 * 64, resized.size)
        assertEquals(setOf(91), resized.toSet())
    }

    @Test
    fun lanczosResizeKeepsOutputInByteRange() {
        val source = IntArray(12 * 10) { index ->
            if ((index / 12 + index % 12) % 2 == 0) 0 else 255
        }
        val resized = ChessTalImagePreprocessor.resizeLanczos4(
            source, 12, 10, 64, 64
        )
        assertEquals(64 * 64, resized.size)
        assert(resized.all { it in 0..255 })
    }
}
