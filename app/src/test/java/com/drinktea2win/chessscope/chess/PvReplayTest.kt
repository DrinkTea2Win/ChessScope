package com.drinktea2win.chessscope.chess

import org.junit.Assert.assertEquals
import org.junit.Test

class PvReplayTest {
    @Test
    fun replaysAlternatingMovesAndUpdatesFenCounters() {
        val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        val steps = PvReplay.replay(start, listOf("e2e4", "e7e5", "g1f3"))

        assertEquals(4, steps.size)
        assertEquals("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1", steps[1].fen)
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", steps[2].fen)
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2", steps[3].fen)
    }

    @Test
    fun replaysKingsideCastlingAndMovesTheRook() {
        val start = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"
        val steps = PvReplay.replay(start, listOf("e1g1"))

        assertEquals("r3k2r/8/8/8/8/8/8/R4RK1 b kq - 1 1", steps.last().fen)
    }

    @Test
    fun replaysEnPassantCapture() {
        val start = "8/8/8/3pP3/8/8/8/4K2k w - d6 0 1"
        val steps = PvReplay.replay(start, listOf("e5d6"))

        assertEquals("8/8/3P4/8/8/8/8/4K2k b - - 0 1", steps.last().fen)
    }
}