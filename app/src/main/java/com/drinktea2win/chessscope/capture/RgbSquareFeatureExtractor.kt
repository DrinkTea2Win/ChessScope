package com.drinktea2win.chessscope.capture

import kotlin.math.sqrt

data class RgbSquareFeature(
    val file: Int,
    val rank: Int,
    val meanRed: Double,
    val meanGreen: Double,
    val meanBlue: Double,
    val redDeviation: Double,
    val greenDeviation: Double,
    val blueDeviation: Double,
    val sampleCount: Int
) {
    val meanChroma: Double
        get() = maxOf(meanRed, meanGreen, meanBlue) - minOf(meanRed, meanGreen, meanBlue)

    val averageChannelDeviation: Double
        get() = (redDeviation + greenDeviation + blueDeviation) / 3.0
}

/**
 * Extracts per-square RGB statistics from a compact grid.
 * Features are descriptive only; they are not piece labels or a FEN source.
 */
class RgbSquareFeatureExtractor(
    private val innerMargin: Double = 0.15
) {
    init {
        require(innerMargin in 0.0..0.4)
    }

    fun extract(grid: RgbGrid, region: BoardRegion): List<RgbSquareFeature>? {
        val left = region.left * grid.columns
        val top = region.top * grid.rows
        val width = (region.right - region.left) * grid.columns
        val height = (region.bottom - region.top) * grid.rows
        if (width / 8.0 < 2.0 || height / 8.0 < 2.0) return null

        val result = ArrayList<RgbSquareFeature>(64)
        for (rank in 0..7) {
            for (file in 0..7) {
                val squareLeft = left + file * width / 8.0
                val squareTop = top + rank * height / 8.0
                val squareWidth = width / 8.0
                val squareHeight = height / 8.0
                val xStart = (squareLeft + innerMargin * squareWidth).toInt().coerceAtLeast(0)
                val xEnd = (squareLeft + (1.0 - innerMargin) * squareWidth).toInt().coerceAtMost(grid.columns)
                val yStart = (squareTop + innerMargin * squareHeight).toInt().coerceAtLeast(0)
                val yEnd = (squareTop + (1.0 - innerMargin) * squareHeight).toInt().coerceAtMost(grid.rows)

                var redTotal = 0.0
                var greenTotal = 0.0
                var blueTotal = 0.0
                var redSquares = 0.0
                var greenSquares = 0.0
                var blueSquares = 0.0
                var count = 0
                for (y in yStart until yEnd) {
                    for (x in xStart until xEnd) {
                        val color = grid.color(x, y)
                        redTotal += color.red
                        greenTotal += color.green
                        blueTotal += color.blue
                        redSquares += color.red * color.red
                        greenSquares += color.green * color.green
                        blueSquares += color.blue * color.blue
                        count++
                    }
                }
                if (count == 0) return null
                val meanRed = redTotal / count
                val meanGreen = greenTotal / count
                val meanBlue = blueTotal / count
                result += RgbSquareFeature(
                    file, rank, meanRed, meanGreen, meanBlue,
                    sqrt((redSquares / count - meanRed * meanRed).coerceAtLeast(0.0)),
                    sqrt((greenSquares / count - meanGreen * meanGreen).coerceAtLeast(0.0)),
                    sqrt((blueSquares / count - meanBlue * meanBlue).coerceAtLeast(0.0)),
                    count
                )
            }
        }
        return result
    }
}
