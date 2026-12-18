package com.drinktea2win.chessscope.capture

/** A text token recognized near one edge of the detected board. */
enum class BoardLabelEdge { LEFT, RIGHT, TOP, BOTTOM }

data class BoardCoordinateLabel(
    val text: String,
    val edge: BoardLabelEdge,
    /** Position along the edge, normalized from its start to its end (0.0..1.0). */
    val position: Double
)

/**
 * Interprets OCR output from the board's coordinate labels.
 *
 * Rank labels on the left/right edges are the primary signal:
 * 1 at the top means White is at the top; 8 at the top means White is at the bottom.
 * File labels are used as a cross-check when enough are available.
 *
 * This class does not perform OCR; it only interprets already-recognized tokens.
 */
class BoardCoordinateLabelEstimator(
    private val minimumRankLabels: Int = 3,
    private val minimumFileLabels: Int = 3,
    private val minimumPositionSeparation: Double = 0.35
) {
    init {
        require(minimumRankLabels in 2..8)
        require(minimumFileLabels in 2..8)
        require(minimumPositionSeparation in 0.0..1.0)
    }

    fun estimate(labels: List<BoardCoordinateLabel>): BoardOrientation? {
        if (labels.any { !it.position.isFinite() || it.position !in 0.0..1.0 }) return null

        val ranks = labels.filter {
            it.edge == BoardLabelEdge.LEFT || it.edge == BoardLabelEdge.RIGHT
        }.mapNotNull { label ->
            label.text.trim().toIntOrNull()
                ?.takeIf { it in 1..8 }
                ?.let { it to label.position }
        }
        val rankByValue = ranks.groupBy { it.first }
        val topRank = ranks.minByOrNull { it.second } ?: return null
        val bottomRank = ranks.maxByOrNull { it.second } ?: return null
        if (topRank.second == bottomRank.second ||
            topRank.second > bottomRank.second ||
            topRank.second - bottomRank.second > -minimumPositionSeparation
        ) return null
        if (rankByValue[topRank.first].orEmpty().size != 1 ||
            rankByValue[bottomRank.first].orEmpty().size != 1
        ) return null
        if (ranks.map { it.first }.distinct().size < minimumRankLabels) return null

        val rankOrientation = when {
            topRank.first == 1 && bottomRank.first == 8 -> BoardOrientation.WHITE_AT_TOP
            topRank.first == 8 && bottomRank.first == 1 -> BoardOrientation.WHITE_AT_BOTTOM
            else -> return null
        }

        val files = labels.filter {
            it.edge == BoardLabelEdge.TOP || it.edge == BoardLabelEdge.BOTTOM
        }.mapNotNull { label ->
            label.text.trim().lowercase().singleOrNull()
                ?.takeIf { it in 'a'..'h' }
                ?.let { it to label.position }
        }
        if (files.map { it.first }.distinct().size >= minimumFileLabels) {
            val leftFile = files.minByOrNull { it.second } ?: return null
            val rightFile = files.maxByOrNull { it.second } ?: return null
            if (rightFile.second - leftFile.second < minimumPositionSeparation) return null
            val filesAgree = when (rankOrientation) {
                BoardOrientation.WHITE_AT_TOP -> leftFile.first == 'h' && rightFile.first == 'a'
                BoardOrientation.WHITE_AT_BOTTOM -> leftFile.first == 'a' && rightFile.first == 'h'
            }
            if (!filesAgree) return null
        }

        return rankOrientation
    }
}
