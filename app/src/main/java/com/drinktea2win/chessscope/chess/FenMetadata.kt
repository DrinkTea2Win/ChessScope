package com.drinktea2win.chessscope.chess

/**
 * FEN fields that cannot safely be inferred from a single board image.
 * Callers must supply them from a trusted game state or explicit user input.
 */
data class FenMetadata(
    val sideToMove: SideToMove,
    val castlingRights: Set<CastlingRight> = emptySet(),
    val enPassantSquare: String? = null,
    val halfmoveClock: Int = 0,
    val fullmoveNumber: Int = 1
) {
    init {
        require(enPassantSquare == null ||
            (enPassantSquare.length == 2 &&
                enPassantSquare[0] in 'a'..'h' &&
                enPassantSquare[1] in setOf('3', '6')))
        require(halfmoveClock >= 0)
        require(fullmoveNumber >= 1)
    }

    internal fun toFenFields(): String {
        val castling = CastlingRight.entries
            .filter { it in castlingRights }
            .joinToString("") { it.symbol.toString() }
            .ifEmpty { "-" }
        return listOf(
            sideToMove.symbol.toString(),
            castling,
            enPassantSquare ?: "-",
            halfmoveClock.toString(),
            fullmoveNumber.toString()
        ).joinToString(" ")
    }
}

enum class SideToMove(val symbol: Char) {
    WHITE('w'),
    BLACK('b')
}

enum class CastlingRight(val symbol: Char) {
    WHITE_KINGSIDE('K'),
    WHITE_QUEENSIDE('Q'),
    BLACK_KINGSIDE('k'),
    BLACK_QUEENSIDE('q')
}
