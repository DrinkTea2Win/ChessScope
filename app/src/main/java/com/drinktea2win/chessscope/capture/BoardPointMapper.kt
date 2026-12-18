package com.drinktea2win.chessscope.capture

import kotlin.math.floor

/**
 * Converts normalized display coordinates into a chess square inside a detected board.
 *
 * The board rectangle includes its left/top edges and excludes its right/bottom
 * edges, matching the usual half-open pixel-coordinate convention.
 */
object BoardPointMapper {
    fun toChessSquare(
        normalizedX: Double,
        normalizedY: Double,
        region: BoardRegion,
        orientation: BoardOrientation
    ): ChessSquare? {
        if (!normalizedX.isFinite() || !normalizedY.isFinite()) return null
        if (normalizedX < region.left || normalizedX >= region.right) return null
        if (normalizedY < region.top || normalizedY >= region.bottom) return null

        val relativeX = (normalizedized(normalizedX, region.left, region.right) * 8.0)
        val relativeY = (normalizedized(normalizedY, region.top, region.bottom) * 8.0)
        val screenFile = floor(relativeX).toInt().coerceIn(0, 7)
        val screenRank = floor(relativeY).toInt().coerceIn(0, 7)
        return BoardCoordinateMapper.toChessSquare(screenFile, screenRank, orientation)
    }

    private fun normalizedized(value: Double, start: Double, end: Double): Double =
        (value - start) / (end - start)
}
