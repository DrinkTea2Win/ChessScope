package com.drinktea2win.chessscope.engine

/**
 * Converts a user-facing analysis mode into concrete engine search stages.
 * Time budgets are upper bounds for a stage, not guarantees of completion.
 */
object AnalysisPlanner {
    fun plan(mode: AnalysisMode, isLowEndDevice: Boolean): List<SearchStage> {
        return when (mode) {
            AnalysisMode.FAST -> listOf(
                SearchStage(depth = if (isLowEndDevice) 8 else 12, timeLimitMs = 700)
            )
            AnalysisMode.FAST_THEN_DEEP -> listOf(
                SearchStage(depth = if (isLowEndDevice) 8 else 12, timeLimitMs = 700),
                SearchStage(depth = if (isLowEndDevice) 14 else 20, timeLimitMs = if (isLowEndDevice) 2500 else 6000)
            )
            AnalysisMode.DEEP -> listOf(
                SearchStage(depth = if (isLowEndDevice) 14 else 22, timeLimitMs = if (isLowEndDevice) 4000 else 12000)
            )
        }
    }
}

data class SearchStage(
    val depth: Int,
    val timeLimitMs: Int
) {
    init {
        require(depth in 1..40)
        require(timeLimitMs in 50..120000)
    }
}
