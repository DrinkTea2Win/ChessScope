package com.drinktea2win.chessscope.capture

/**
 * Maps screen-relative board cells to chess coordinates.
 *
 * The input file/rank indices are always measured from the captured image's
 * top-left corner. Orientation determines which player is shown at the bottom.
 */
enum class BoardOrientation {
    WHITE_AT_BOTTOM,
    BLACK_AT_BOTTOM
}

data class ChessSquare(val file: Char, val rank: Int) {
    init {
        require(file in 'a'..'h')
        require(rank in 1..8)
    }

    override fun toString(): String = "$file$rank"
}

object BoardCoordinateMapper {
    /**
     * Converts a cell index (0..7, top-left origin) into algebraic notation.
     * Returns null for indices outside the 8x8 board.
     */
    fun toChessSquare(
        screenFile: Int,
        screenRank: Int,
        orientation: BoardOrientation
    ): ChessSquare? {
        if (screenFile !in 0..7 || screenRank !in 0..7) return null

        return when (orientation) {
            BoardOrientation.WHITE_AT_BOTTOM ->
                ChessSquare(('a'.code + screenFile).toChar(), 8 - screenRank)
            BoardOrientation.BLACK_AT_BOTTOM ->
                ChessSquare(('h'.code - screenFile).toChar(), screenRank + 1)
        }
    }
}
