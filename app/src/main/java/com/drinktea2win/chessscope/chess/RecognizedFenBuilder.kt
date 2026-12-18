package com.drinktea2win.chessscope.chess

import com.drinktea2win.chessscope.capture.RecognizedBoardPosition

/**
 * Builds a six-field FEN only when both the board and its non-visual metadata
 * are available. No game-state metadata is guessed from pixels.
 */
object RecognizedFenBuilder {
    fun build(
        position: RecognizedBoardPosition,
        metadata: FenMetadata,
        minimumConfidence: Double = 0.85
    ): FenValidator.Result {
        val placement = position.toValidatedPlacementFen(minimumConfidence)
            ?: return FenValidator.Result.Invalid(
                "Board recognition is incomplete, uncertain, or structurally implausible"
            )
        return FenValidator.validate("$placement ${metadata.toFenFields()}")
    }
}
