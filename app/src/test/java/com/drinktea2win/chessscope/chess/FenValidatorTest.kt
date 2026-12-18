package com.drinktea2win.chessscope.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FenValidatorTest {
    @Test
    fun acceptsStandardStartingPosition() {
        val result = FenValidator.validate(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        )
        assertTrue(result is FenValidator.Result.Valid)
    }

    @Test
    fun rejectsBoardWithWrongRankCount() {
        val result = FenValidator.validate("8/8/8/8/8/8/8 w - - 0 1")
        assertTrue(result is FenValidator.Result.Invalid)
    }

    @Test
    fun rejectsPositionWithoutBothKings() {
        val result = FenValidator.validate("8/8/8/8/8/8/8/4K3 w - - 0 1")
        assertTrue(result is FenValidator.Result.Invalid)
    }

    @Test
    fun normalizesWhitespace() {
        val result = FenValidator.validate(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR   w KQkq - 0 1"
        )
        assertEquals(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            (result as FenValidator.Result.Valid).normalizedFen
        )
    }
}
