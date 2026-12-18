package com.drinktea2win.chessscope.capture

/**
 * The 13 mutually-exclusive labels expected from a future trained classifier.
 * EMPTY is a real class; UNKNOWN is assigned by the confidence policy.
 */
enum class PieceClass {
    EMPTY,
    WHITE_KING, WHITE_QUEEN, WHITE_ROOK, WHITE_BISHOP, WHITE_KNIGHT, WHITE_PAWN,
    BLACK_KING, BLACK_QUEEN, BLACK_ROOK, BLACK_BISHOP, BLACK_KNIGHT, BLACK_PAWN;

    fun toSquareClassification(): SquareClassification = when (this) {
        EMPTY -> SquareClassification.Empty
        WHITE_KING -> SquareClassification.Piece(RecognizedPiece.WHITE_KING)
        WHITE_QUEEN -> SquareClassification.Piece(RecognizedPiece.WHITE_QUEEN)
        WHITE_ROOK -> SquareClassification.Piece(RecognizedPiece.WHITE_ROOK)
        WHITE_BISHOP -> SquareClassification.Piece(RecognizedPiece.WHITE_BISHOP)
        WHITE_KNIGHT -> SquareClassification.Piece(RecognizedPiece.WHITE_KNIGHT)
        WHITE_PAWN -> SquareClassification.Piece(RecognizedPiece.WHITE_PAWN)
        BLACK_KING -> SquareClassification.Piece(RecognizedPiece.BLACK_KING)
        BLACK_QUEEN -> SquareClassification.Piece(RecognizedPiece.BLACK_QUEEN)
        BLACK_ROOK -> SquareClassification.Piece(RecognizedPiece.BLACK_ROOK)
        BLACK_BISHOP -> SquareClassification.Piece(RecognizedPiece.BLACK_BISHOP)
        BLACK_KNIGHT -> SquareClassification.Piece(RecognizedPiece.BLACK_KNIGHT)
        BLACK_PAWN -> SquareClassification.Piece(RecognizedPiece.BLACK_PAWN)
    }
}

data class PieceClassScore(
    val label: PieceClass,
    val probability: Double
) {
    init {
        require(probability.isFinite() && probability in 0.0..1.0)
    }
}

/** Probabilities for one square, as emitted by a classifier backend. */
data class SquareClassifierOutput(
    val file: Int,
    val rank: Int,
    val scores: List<PieceClassScore>
) {
    init {
        require(file in 0..7 && rank in 0..7)
        require(scores.size == PieceClass.entries.size)
        require(scores.map { it.label }.toSet().size == PieceClass.entries.size)
        require(kotlin.math.abs(scores.sumOf { it.probability } - 1.0) <= 0.02)
    }
}

/**
 * Converts classifier probabilities into a conservative semantic board.
 * Coordinates must already be converted to chess file/rank orientation.
 * Low confidence or a small top-two margin becomes UNKNOWN, never EMPTY.
 */
class PieceClassifierOutputAdapter(
    private val minimumProbability: Double = 0.85,
    private val minimumMargin: Double = 0.20
) {
    init {
        require(minimumProbability.isFinite() && minimumProbability in 0.0..1.0)
        require(minimumMargin.isFinite() && minimumMargin in 0.0..1.0)
    }

    fun toPosition(outputs: List<SquareClassifierOutput>): RecognizedBoardPosition? {
        if (outputs.size != 64) return null
        if (outputs.map { it.file to it.rank }.toSet().size != 64) return null

        val squares = outputs.map { output ->
            val ranked = output.scores.sortedByDescending { it.probability }
            val best = ranked[0]
            val margin = best.probability - ranked[1].probability
            val classification = if (
                best.probability >= minimumProbability && margin >= minimumMargin
            ) {
                best.label.toSquareClassification()
            } else {
                SquareClassification.Unknown
            }
            RecognizedSquare(
                file = output.file,
                rank = output.rank,
                classification = classification,
                confidence = best.probability
            )
        }
        return RecognizedBoardPosition(squares)
    }
}
