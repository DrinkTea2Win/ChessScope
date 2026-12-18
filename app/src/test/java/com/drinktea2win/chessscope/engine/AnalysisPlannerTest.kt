package com.drinktea2win.chessscope.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisPlannerTest {
    @Test
    fun fastModeHasOneStage() {
        assertEquals(1, AnalysisPlanner.plan(AnalysisMode.FAST, false).size)
    }

    @Test
    fun fastThenDeepHasTwoStages() {
        assertEquals(2, AnalysisPlanner.plan(AnalysisMode.FAST_THEN_DEEP, false).size)
    }

    @Test
    fun deepModeUsesMoreTimeOnNormalDevice() {
        val normal = AnalysisPlanner.plan(AnalysisMode.DEEP, false).single()
        val lowEnd = AnalysisPlanner.plan(AnalysisMode.DEEP, true).single()
        assertTrue(normal.timeLimitMs > lowEnd.timeLimitMs)
    }

    @Test
    fun everyStageHasValidLimits() {
        AnalysisMode.values().forEach { mode ->
            AnalysisPlanner.plan(mode, true).forEach { stage ->
                assertTrue(stage.depth in 1..40)
                assertTrue(stage.timeLimitMs >= 50)
            }
        }
    }
}
