package com.drinktea2win.chessscope.capture

import kotlin.math.abs

data class BoardChange(
    val changedSquares: List<Pair<Int, Int>>,
    val maximumBrightnessDelta: Double
)

/**
 * Compares compact per-square RGB means between consecutive board samples.
 * This only signals visual changes; it does not identify moves or pieces.
 */
class BoardChangeDetector(
    private val minimumBrightnessDelta: Double = 18.0
) {
    init {
        require(minimumBrightnessDelta >= 0.0)
    }

    fun detect(
        previous: List<RgbSquareFeature>,
        current: List<RgbSquareFeature>
    ): BoardChange? {
        if (!isComplete(previous) || !isComplete(current)) return null

        val previousBySquare = previous.associateBy { it.file to it.rank }
        val changed = ArrayList<Pair<Int, Int>>()
        var maximumDelta = 0.0

        for (feature in current) {
            val old = previousBySquare[feature.file to feature.rank] ?: return null
            val oldBrightness = brightness(old)
            val newBrightness = brightness(feature)
            val delta = abs(newBrightness - oldBrightness)
            if (delta >= minimumBrightnessDelta) {
                changed += feature.file to feature.rank
                maximumDelta = maxOf(maximumDelta, delta)
            }
        }
        return BoardChange(changed, maximumDelta)
    }

    private fun isComplete(features: List<RgbSquareFeature>): Boolean =
        features.size == 64 &&
            features.map { it.file to it.rank }.toSet().size == 64 &&
            features.all {
                it.file in 0..7 && it.rank in 0..7 && it.sampleCount > 0
            }

    private fun brightness(feature: RgbSquareFeature): Double =
        (feature.meanRed * 299.0 + feature.meanGreen * 587.0 + feature.meanBlue * 114.0) / 1000.0
}
