package com.drinktea2win.chessscope.capture

import kotlin.math.sqrt

/**
 * Computes lightweight visual descriptors for each board square.
 *
 * These descriptors are preparation for piece recognition, not a piece
 * classifier: themes, coordinates, highlights and anti-aliasing can all
 * change the values. No source frame or pixel buffer is retained.
 */
data class BoardSquareFeature(
    val file: Int,
    val rank: Int,
    val meanLuma: Double,
    val standardDeviation: Double,
    val centerToEdgeContrast: Double,
    val sampleCount: Int
)

class SquareFeatureExtractor(
    private val innerMargin: Double = 0.15,
    private val centerHalfWidth: Double = 0.15
) {
    init {
        require(innerMargin in 0.0..0.4)
        require(centerHalfWidth > 0.0 && centerHalfWidth < 0.5 - innerMargin)
    }

    /**
     * Returns features in rank-major order (rank 0 first, then file 0..7).
     * Returns null when the detected region is too small for stable sampling.
     */
    fun extract(grid: LumaGrid, region: BoardRegion): List<BoardSquareFeature>? {
        val left = region.left * grid.columns
        val top = region.top * grid.rows
        val width = (region.right - region.left) * grid.columns
        val height = (region.bottom - region.top) * grid.rows
        if (width / 8.0 < 2.0 || height / 8.0 < 2.0) return null

        val features = ArrayList<BoardSquareFeature>(64)
        for (rank in 0..7) {
            for (file in 0..7) {
                val squareLeft = left + file * width / 8.0
                val squareTop = top + rank * height / 8.0
                val squareWidth = width / 8.0
                val squareHeight = height / 8.0
                val values = ArrayList<Int>()
                var centerTotal = 0.0
                var centerCount = 0
                var edgeTotal = 0.0
                var edgeCount = 0

                val xStart = (squareLeft + innerMargin * squareWidth).toInt().coerceAtLeast(0)
                val xEnd = (squareLeft + (1.0 - innerMargin) * squareWidth).toInt()
                    .coerceAtMost(grid.columns)
                val yStart = (squareTop + innerMargin * squareHeight).toInt().coerceAtLeast(0)
                val yEnd = (squareTop + (1.0 - innerMargin) * squareHeight).toInt()
                    .coerceAtMost(grid.rows)

                for (y in yStart until yEnd) {
                    for (x in xStart until xEnd) {
                        val value = grid[x, y]
                        values += value
                        val relativeX = (x + 0.5 - squareLeft) / squareWidth
                        val relativeY = (y + 0.5 - squareTop) / squareHeight
                        val inCenter = kotlin.math.abs(relativeX - 0.5) <= centerHalfWidth &&
                            kotlin.math.abs(relativeY - 0.5) <= centerHalfWidth
                        if (inCenter) {
                            centerTotal += value
                            centerCount++
                        } else {
                            edgeTotal += value
                            edgeCount++
                        }
                    }
                }

                if (values.isEmpty() || centerCount == 0 || edgeCount == 0) return null
                val mean = values.average()
                val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
                features += BoardSquareFeature(
                    file = file,
                    rank = rank,
                    meanLuma = mean,
                    standardDeviation = sqrt(variance),
                    centerToEdgeContrast = centerTotal / centerCount - edgeTotal / edgeCount,
                    sampleCount = values.size
                )
            }
        }
        return features
    }
}
