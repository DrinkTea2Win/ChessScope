package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardPointMapperTest {
    private val region = BoardRegion(0.1, 0.2, 0.9, 0.8)

    @Test
    fun mapsBoardCornersForBothOrientations() {
        assertEquals(
            ChessSquare('a', 8),
            BoardPointMapper.toChessSquare(0.1, 0.2, region, BoardOrientation.WHITE_AT_BOTTOM)
        )
        assertEquals(
            ChessSquare('h', 1),
            BoardPointMapper.toChessSquare(0.899, 0.799, region, BoardOrientation.WHITE_AT_BOTTOM)
        )
        assertEquals(
            ChessSquare('h', 1),
            BoardPointMapper.toChessSquare(0.1, 0.2, region, BoardOrientation.BLACK_AT_BOTTOM)
        )
        assertEquals(
            ChessSquare('a', 8),
            BoardPointMapper.toChessSquare(0.899, 0.799, region, BoardOrientation.BLACK_AT_BOTTOM)
        )
    }

    @Test
    fun mapsInteriorPointToExpectedCell() {
        // 4th file and 5th rank from the image's top-left corner.
        assertEquals(
            ChessSquare('d', 5),
            BoardPointMapper.toChessSquare(0.45, 0.5375, region, BoardOrientation.WHITE_AT_BOTTOM)
        )
    }

    @Test
    fun rejectsPointsOutsideAndOnExcludedEdges() {
        assertNull(BoardPointMapper.toChessSquare(0.099, 0.5, region, BoardOrientation.WHITE_AT_BOTTOM))
        assertNull(BoardPointMapper.toChessSquare(0.5, 0.801, region, BoardOrientation.WHITE_AT_BOTTOM))
        assertNull(BoardPointMapper.toChessSquare(0.9, 0.5, region, BoardOrientation.WHITE_AT_BOTTOM))
        assertNull(BoardPointMapper.toChessSquare(0.5, 0.8, region, BoardOrientation.WHITE_AT_BOTTOM))
    }

    @Test
    fun rejectsNonFiniteCoordinates() {
        assertNull(BoardPointMapper.toChessSquare(Double.NaN, 0.5, region, BoardOrientation.WHITE_AT_BOTTOM))
        assertNull(BoardPointMapper.toChessSquare(0.5, Double.POSITIVE_INFINITY, region, BoardOrientation.BLACK_AT_BOTTOM))
    }
}
