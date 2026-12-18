package com.drinktea2win.chessscope.capture

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

enum class SquareOccupancy {
    LIKELY_EMPTY,
    LIKELY_OCCUPIED,
    UNCERTAIN
}

data class SquareOccupancyResult(
    val file: Int,
    val rank: Int,
    val occupancy: SquareOccupancy,
    val score: Double
)

/**
 * Experimental occupancy estimate based on visual texture relative to the
 * board's own square-color baselines. It does not identify piece types.
 *
 * Highlights, coordinates, board themes, low resolution and piece colors can
 * produce false positives. Callers must not treat this as a FEN source.
 */
class SquareOccupancyEstimator(
    private val minimumTexture: Double = 8.0,
    private val minimumCenterContrast: Double = 7.0,
    private val uncertaintyBand: Double = 2.0
) {
    init {
        require(minimumTexture >= 0.0)
        require(minimumCenterContrast >= 0.0)
        require(uncertaintyBand >= 0.0)
    }

    fun estimate(features: List<BoardSquareFeature>): List<SquareOccupancyResult>? {
        if (features.size != 64) return null
        if (features.map { it.file to it.rank }.toSet().size != 64) return null
        if (features.any { it.file !in 0..7 || it.rank !in 0..7 || it.sampleCount <= 0 }) return null

        val lightMeans = features.filter { (it.file + it.rank) % 2 == 0 }.map { it.meanLuma }
        val darkMeans = features.filter { (it.file + it.rank) % 2 == 1 }.map { it.meanLuma }
        val lightBaseline = median(lightMeans)
        val darkBaseline = median(darkMeans)

        return features.map { feature ->
            val baseline = if ((feature.file + feature.rank) % 2 == 0) {
                lightBaseline
            } else {
                darkBaseline
            }
            val colorDeviation = abs(feature.meanLuma - baseline)
            val textureSignal = max(
                feature.standardDeviation - minimumTexture,
                abs(feature.centerToEdgeContrast) - minimumCenterContrast
            )
            val score = max(colorDeviation * 0.35, textureSignal)
            val occupancy = when {
                score >= uncertaintyBand + 6.0 -> SquareOccupancy.LIKELY_OCCUPIED
                score <= max(0.0, uncertaintyBand) -> SquareOccupancy.LIKELY_EMPTY
                else -> SquareOccupancy.UNCERTAIN
            }
            SquareOccupancyResult(feature.file, feature.rank, occupancy, score)
        }
    }

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[middle - 1] + sorted[middle]) / 2.0
        } else {
            sorted[middle]
        }
    }
}
