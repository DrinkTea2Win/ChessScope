package com.drinktea2win.chessscope.capture

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class BoardDetection(
    val region: BoardRegion,
    val confidence: Double,
    val lightSquareMean: Double,
    val darkSquareMean: Double
)

/**
 * Finds square regions whose 8x8 cell centres form an alternating light/dark
 * pattern. This is a lightweight locator, not a full computer-vision model.
 */
class BoardRegionDetector(
    private val minimumContrast: Double = 9.0
) {
    fun detect(grid: LumaGrid): BoardDetection? {
        val maxSide = min(grid.columns, grid.rows)
        if (maxSide < 20) return null

        var best: BoardDetection? = null
        var bestScore = minimumContrast

        val minSide = max(20, maxSide / 3)
        val sideStep = 2
        for (side in minSide..maxSide step sideStep) {
            val step = max(1, side / 32)
            for (top in 0..(grid.rows - side) step step) {
                for (left in 0..(grid.columns - side) step step) {
                    val detection = scoreCandidate(grid, left, top, side) ?: continue
                    val contrast = abs(detection.lightSquareMean - detection.darkSquareMean)
                    if (contrast > bestScore) {
                        bestScore = contrast
                        best = detection.copy(
                            confidence = (contrast / 36.0).coerceIn(0.0, 1.0)
                        )
                    }
                }
            }
        }
        return best
    }

    private fun scoreCandidate(
        grid: LumaGrid,
        left: Int,
        top: Int,
        side: Int
    ): BoardDetection? {
        var lightTotal = 0.0
        var darkTotal = 0.0
        var lightCount = 0
        var darkCount = 0

        for (rank in 0..7) {
            for (file in 0..7) {
                val x = left + ((file + 0.5) * side / 8.0).toInt()
                val y = top + ((rank + 0.5) * side / 8.0).toInt()
                val value = grid[x.coerceIn(0, grid.columns - 1), y.coerceIn(0, grid.rows - 1)].toDouble()
                if ((file + rank) % 2 == 0) {
                    lightTotal += value
                    lightCount++
                } else {
                    darkTotal += value
                    darkCount++
                }
            }
        }

        if (lightCount == 0 || darkCount == 0) return null
        val lightMean = lightTotal / lightCount
        val darkMean = darkTotal / darkCount
        val contrast = abs(lightMean - darkMean)
        if (contrast < minimumContrast) return null

        val region = BoardRegion(
            left.toDouble() / grid.columns,
            top.toDouble() / grid.rows,
            (left + side).toDouble() / grid.columns,
            (top + side).toDouble() / grid.rows
        )
        return BoardDetection(region, 0.0, lightMean, darkMean)
    }
}
