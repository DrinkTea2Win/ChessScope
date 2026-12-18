package com.drinktea2win.chessscope.engine

/**
 * User-configurable Stockfish search settings.
 *
 * These values are deliberately conservative by default so the engine can
 * run on a wide range of Android devices.
 */
data class EngineConfig(
    val threads: Int = 1,
    val hashMegabytes: Int = 64,
    val multiPv: Int = 1,
    val mode: AnalysisMode = AnalysisMode.FAST
) {
    init {
        require(threads in 1..16) { "Threads must be between 1 and 16" }
        require(hashMegabytes in 16..2048) { "Hash must be between 16 and 2048 MB" }
        require(multiPv in ALLOWED_MULTI_PV) { "Unsupported MultiPV value" }
    }

    companion object {
        val ALLOWED_MULTI_PV = setOf(1, 2, 3, 5, 10)
    }
}

enum class AnalysisMode {
    FAST,
    FAST_THEN_DEEP,
    DEEP
}

/** A parsed UCI analysis update. Score is from the side-to-move perspective. */
data class EngineAnalysis(
    val depth: Int?,
    val scoreCentipawns: Int?,
    val mateIn: Int?,
    val principalVariation: List<String>,
    val requestId: Long = 0L,
    val multiPv: Int = 1
)

data class EngineBestMove(
    val move: String,
    val ponder: String?,
    val requestId: Long = 0L
)
