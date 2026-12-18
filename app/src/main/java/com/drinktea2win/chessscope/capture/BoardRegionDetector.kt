package com.drinktea2win.chessscope.capture

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class BoardDetection(
    val region: BoardRegion,
    val confidence: Double,
    val lightSquareMean: Double,
    val darkSquareMean: Double,
    val withinSquareNoise: Double
)

/**
 * Finds square regions whose 8x8 cells form an alternating light/dark pattern.
 * This is a lightweight locator, not a full computer-vision model.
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
        val sideCandidates = (minSide..maxSide step 2).toMutableList()
        // Include the exact maximum as well: portrait Lichess layouts can
        // place the board edge-to-edge across the entire 64-column grid.
        if (sideCandidates.lastOrNull() != maxSide) sideCandidates += maxSide
        for (side in sideCandidates) {
            val step = max(1, side / 32)
            for (top in 0..(grid.rows - side) step step) {
                for (left in 0..(grid.columns - side) step step) {
                    val candidate = scoreCandidate(grid, left, top, side) ?: continue
                    val contrast = abs(candidate.lightSquareMean - candidate.darkSquareMean)
                    // Prefer a stable checker pattern over isolated bright/dark noise.
                    val score = contrast - candidate.withinSquareNoise * 0.35
                    if (score > bestScore) {
                        bestScore = score
                        val quality = (1.0 - candidate.withinSquareNoise / 80.0).coerceIn(0.0, 1.0)
                        best = candidate.copy(
                            confidence = ((contrast / 36.0) * quality).coerceIn(0.0, 1.0)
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
        var noiseTotal = 0.0

        for (rank in 0..7) {
            for (file in 0..7) {
                val cellLeft = left + file * side / 8.0
                val cellTop = top + rank * side / 8.0
                val cellWidth = side / 8.0
                val cellHeight = side / 8.0
                val samples = ArrayList<Int>(9)

                // A 3x3 sample and its median are less sensitive to a single
                // piece detail or highlight than one pixel at the cell centre.
                for (sampleY in 1..3) {
                    for (sampleX in 1..3) {
                        val x = (cellLeft + sampleX * cellWidth / 4.0).toInt()
                            .coerceIn(0, grid.columns - 1)
                        val y = (cellTop + sampleY * cellHeight / 4.0).toInt()
                            .coerceIn(0, grid.rows - 1)
                        samples += grid[x, y]
                    }
                }
                samples.sort()
                val median = samples[samples.size / 2].toDouble()
                noiseTotal += samples.map { abs(it - median) }.average()

                if ((file + rank) % 2 == 0) {
                    lightTotal += median
                    lightCount++
                } else {
                    darkTotal += median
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
        return BoardDetection(
            region = region,
            confidence = 0.0,
            lightSquareMean = lightMean,
            darkSquareMean = darkMean,
            withinSquareNoise = noiseTotal / 64.0
        )
    }
}
