package com.drinktea2win.chessscope.capture

/**
 * A semantic chess-piece label. These labels deliberately contain no visual
 * assumptions about piece shape, color theme, or chess-set artwork.
 */
enum class RecognizedPiece(val fenSymbol: Char) {
    WHITE_KING('K'),
    WHITE_QUEEN('Q'),
    WHITE_ROOK('R'),
    WHITE_BISHOP('B'),
    WHITE_KNIGHT('N'),
    WHITE_PAWN('P'),
    BLACK_KING('k'),
    BLACK_QUEEN('q'),
    BLACK_ROOK('r'),
    BLACK_BISHOP('b'),
    BLACK_KNIGHT('n'),
    BLACK_PAWN('p');

    companion object {
        fun fromFenSymbol(symbol: Char): RecognizedPiece? =
            entries.firstOrNull { it.fenSymbol == symbol }
    }
}

/**
 * UNKNOWN is different from EMPTY: it means the vision system could not make
 * a reliable decision and the board must not be converted into a FEN yet.
 */
sealed interface SquareClassification {
    data object Empty : SquareClassification
    data class Piece(val piece: RecognizedPiece) : SquareClassification
    data object Unknown : SquareClassification
}

data class RecognizedSquare(
    val file: Int,
    val rank: Int,
    val classification: SquareClassification,
    val confidence: Double
) {
    init {
        require(file in 0..7 && rank in 0..7)
        require(confidence.isFinite() && confidence in 0.0..1.0)
    }
}

data class RecognizedBoardPosition(
    val squares: List<RecognizedSquare>
) {
    init {
        require(squares.size == 64)
        require(squares.map { it.file to it.rank }.toSet().size == 64)
    }

    /**
     * Encodes only a fully classified board. Returns null rather than
     * inventing empty squares or pieces when any cell is uncertain.
     */
    fun toPlacementFen(minimumConfidence: Double = 0.85): String? {
        require(minimumConfidence.isFinite() && minimumConfidence in 0.0..1.0)
        val byCoordinate = squares.associateBy { it.file to it.rank }
        val ranks = (7 downTo 0).map { rank ->
            val encoded = StringBuilder()
            var emptyCount = 0
            for (file in 0..7) {
                val square = byCoordinate[file to rank] ?: return null
                if (square.confidence < minimumConfidence) return null
                when (val classification = square.classification) {
                    SquareClassification.Empty -> emptyCount++
                    SquareClassification.Unknown -> return null
                    is SquareClassification.Piece -> {
                        if (emptyCount > 0) {
                            encoded.append(emptyCount)
                            emptyCount = 0
                        }
                        encoded.append(classification.piece.fenSymbol)
                    }
                }
            }
            if (emptyCount > 0) encoded.append(emptyCount)
            encoded.toString()
        }
        return ranks.joinToString("/")
    }
    /**
     * Encodes a board only when its piece inventory is structurally plausible.
     * This is not a full chess-legality check and does not infer FEN metadata.
     */
    fun toValidatedPlacementFen(minimumConfidence: Double = 0.85): String? {
        val placement = toPlacementFen(minimumConfidence) ?: return null
        val pieces = squares.mapNotNull {
            (it.classification as? SquareClassification.Piece)?.piece
        }
        if (pieces.count { it == RecognizedPiece.WHITE_KING } != 1) return null
        if (pieces.count { it == RecognizedPiece.BLACK_KING } != 1) return null
        if (pieces.count { it.fenSymbol.isUpperCase() } > 16) return null
        if (pieces.count { it.fenSymbol.isLowerCase() } > 16) return null
        if (pieces.count { it == RecognizedPiece.WHITE_PAWN } > 8) return null
        if (pieces.count { it == RecognizedPiece.BLACK_PAWN } > 8) return null

        val pawnsOnBackRank = squares.any { square ->
            (square.rank == 0 || square.rank == 7) &&
                (square.classification == SquareClassification.Piece(RecognizedPiece.WHITE_PAWN) ||
                 square.classification == SquareClassification.Piece(RecognizedPiece.BLACK_PAWN))
        }
        if (pawnsOnBackRank) return null
        return placement
    }

}
