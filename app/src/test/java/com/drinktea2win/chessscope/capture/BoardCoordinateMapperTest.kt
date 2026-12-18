package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardCoordinateMapperTest {
    @Test
    fun mapsCornersWhenWhiteIsAtBottom() {
        assertEquals(
            ChessSquare('a', 8),
            BoardCoordinateMapper.toChessSquare(0, 0, BoardOrientation.WHITE_AT_BOTTOM)
        )
        assertEquals(
            ChessSquare('h', 1),
            BoardCoordinateMapper.toChessSquare(7, 7, BoardOrientation.WHITE_AT_BOTTOM)
        )
    }

    @Test
    fun mapsCornersWhenBlackIsAtBottom() {
        assertEquals(
            ChessSquare('h', 1),
            BoardCoordinateMapper.toChessSquare(0, 0, BoardOrientation.BLACK_AT_BOTTOM)
        )
        assertEquals(
            ChessSquare('a', 8),
            BoardCoordinateMapper.toChessSquare(7, 7, BoardOrientation.BLACK_AT_BOTTOM)
        )
    }

    @Test
    fun mapsMiddleCellsAndRejectsOutOfRangeIndices() {
        assertEquals(
            ChessSquare('d', 5),
            BoardCoordinateMapper.toChessSquare(3, 3, BoardOrientation.WHITE_AT_BOTTOM)
        )
        assertNull(BoardCoordinateMapper.toChessSquare(-1, 0, BoardOrientation.WHITE_AT_BOTTOM))
        assertNull(BoardCoordinateMapper.toChessSquare(0, 8, BoardOrientation.BLACK_AT_BOTTOM))
    }
}
