package com.drinktea2win.chessscope.capture

import kotlin.math.abs

enum class PieceSideCandidate {
    LIGHT_SIDE,
    DARK_SIDE,
    UNKNOWN
}

data class PieceSideResult(
    val file: Int,
    val rank: Int,
    val candidate: PieceSideCandidate,
    val brightnessDelta: Double
)

/**
 * Very conservative side-color hint based on a square's RGB brightness
 * relative to the median background estimate for squares of the same parity.
 *
 * This is not piece recognition: occupied-square detection can be wrong,
 * decorative board themes can invalidate the baseline, and piece artwork may
 * use arbitrary colors. UNKNOWN is preferred whenever evidence is weak.
 */
class PieceSideEstimator(
    private val minimumBrightnessDelta: Double = 10.0
) {
    init {
        require(minimumBrightnessDelta >= 0.0)
    }

    fun estimate(
        features: List<RgbSquareFeature>,
        occupancy: List<SquareOccupancyResult>
    ): List<PieceSideResult>? {
        if (!hasCompleteBoard(features) || !hasCompleteOccupancy(occupancy)) return null

        val occupancyBySquare = occupancy.associateBy { it.file to it.rank }
        val parityBaselines = (0..1).associateWith { parity ->
            median(
                features.filter { (it.file + it.rank) % 2 == parity }
                    .map { brightness(it) }
            )
        }

        return features.map { feature ->
            val squareOccupancy = occupancyBySquare[feature.file to feature.rank]!!
            val baseline = parityBaselines[(feature.file + feature.rank) % 2]!!
            val delta = brightness(feature) - baseline
            val candidate = if (squareOccupancy.occupancy != SquareOccupancy.LIKELY_OCCUPIED ||
                abs(delta) < minimumBrightnessDelta
            ) {
                PieceSideCandidate.UNKNOWN
            } else if (delta > 0.0) {
                PieceSideCandidate.LIGHT_SIDE
            } else {
                PieceSideCandidate.DARK_SIDE
            }
            PieceSideResult(feature.file, feature.rank, candidate, delta)
        }
    }

    private fun hasCompleteBoard(features: List<RgbSquareFeature>): Boolean =
        features.size == 64 &&
            features.map { it.file to it.rank }.toSet().size == 64 &&
            features.all { it.file in 0..7 && it.rank in 0..7 && it.sampleCount > 0 }

    private fun hasCompleteOccupancy(occupancy: List<SquareOccupancyResult>): Boolean =
        occupancy.size == 64 &&
            occupancy.map { it.file to it.rank }.toSet().size == 64 &&
            occupancy.all { it.file in 0..7 && it.rank in 0..7 }

    private fun brightness(feature: RgbSquareFeature): Double =\n        (feature.meanRed * 299.0 + feature.meanGreen * 587.0 + feature.meanBlue * 114.0) / 1000.0\n\n    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return (sorted[middle - 1] + sorted[middle]) / 2.0
    }
}
