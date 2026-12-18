package com.drinktea2win.chessscope.capture

/**
 * Estimates which side of the captured board contains White by comparing
 * conservative piece-side hints on the two back ranks (top and bottom image rows).
 *
 * This is a fallback heuristic, not OCR and not a piece-type recognizer.
 * It returns null when evidence is sparse or contradictory.
 */
data class BoardOrientationEstimate(
    val orientation: BoardOrientation,
    val confidence: Double,
    val topWhiteHints: Int,
    val bottomWhiteHints: Int,
    val topBlackHints: Int,
    val bottomBlackHints: Int
)

class BoardOrientationEstimator(
    private val minimumHintsPerEdge: Int = 2,
    private val minimumScoreMargin: Int = 2
) {
    init {
        require(minimumHintsPerEdge in 1..8)
        require(minimumScoreMargin >= 1)
    }

    fun estimate(hints: List<PieceSideResult>): BoardOrientationEstimate? {
        if (hints.size != 64) return null
        if (hints.map { it.file to it.rank }.toSet().size != 64) return null
        if (hints.any { it.file !in 0..7 || it.rank !in 0..7 }) return null

        val top = hints.filter { it.rank == 0 }
        val bottom = hints.filter { it.rank == 7 }
        val topWhite = top.count { it.candidate == PieceSideCandidate.LIGHT_SIDE }
        val topBlack = top.count { it.candidate == PieceSideCandidate.DARK_SIDE }
        val bottomWhite = bottom.count { it.candidate == PieceSideCandidate.LIGHT_SIDE }
        val bottomBlack = bottom.count { it.candidate == PieceSideCandidate.DARK_SIDE }

        val whiteAtTopScore = topWhite + bottomBlack
        val whiteAtBottomScore = bottomWhite + topBlack
        val margin = kotlin.math.abs(whiteAtTopScore - whiteAtBottomScore)
        if (margin < minimumScoreMargin) return null

        val chosenWhiteHints: Int
        val chosenBlackHints: Int
        val orientation: BoardOrientation
        if (whiteAtTopScore > whiteAtBottomScore) {
            orientation = BoardOrientation.WHITE_AT_TOP
            chosenWhiteHints = topWhite
            chosenBlackHints = bottomBlack
        } else {
            orientation = BoardOrientation.WHITE_AT_BOTTOM
            chosenWhiteHints = bottomWhite
            chosenBlackHints = topBlack
        }

        if (chosenWhiteHints < minimumHintsPerEdge || chosenBlackHints < minimumHintsPerEdge) {
            return null
        }

        val total = whiteAtTopScore + whiteAtBottomScore
        val confidence = if (total == 0) 0.0 else margin.toDouble() / total
        return BoardOrientationEstimate(
            orientation = orientation,
            confidence = confidence.coerceIn(0.0, 1.0),
            topWhiteHints = topWhite,
            bottomWhiteHints = bottomWhite,
            topBlackHints = topBlack,
            bottomBlackHints = bottomBlack
        )
    }
}
