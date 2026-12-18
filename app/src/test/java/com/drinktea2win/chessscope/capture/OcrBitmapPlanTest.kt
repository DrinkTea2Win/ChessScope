package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrBitmapPlanTest {
    @Test
    fun capsLongestSideAndPreservesAspectRatio() {
        val plan = OcrBitmapPlan.create(2400, 1080, 800, 640_000L)!!
        assertEquals(800, plan.width)
        assertEquals(360, plan.height)
        assertEquals(288_000, plan.pixelCount)
    }

    @Test
    fun doesNotUpscaleSmallImages() {
        val plan = OcrBitmapPlan.create(640, 480, 800, 640_000L)!!
        assertEquals(640, plan.width)
        assertEquals(480, plan.height)
    }

    @Test
    fun rejectsInvalidOrOverBudgetDimensions() {
        assertNull(OcrBitmapPlan.create(0, 100, 800, 640_000L))
        assertNull(OcrBitmapPlan.create(100, 100, 0, 640_000L))
        assertNull(OcrBitmapPlan.create(1000, 1000, 800, 10_000L))
    }

    @Test
    fun mapsTargetCoordinatesToSourceWithoutExceedingBounds() {
        val plan = OcrBitmapPlan.create(1600, 800, 800, 640_000L)!!
        assertEquals(0, plan.sourceCoordinate(0, plan.width, 1600))
        assertEquals(1598, plan.sourceCoordinate(799, plan.width, 1600))
        assertEquals(798, plan.sourceCoordinate(399, plan.height, 800))
    }

    @Test
    fun computesOffsetsUsingRowAndPixelStrideAndBufferPosition() {
        assertEquals(
            37,
            OcrBitmapPlan.byteOffset(
                baseOffset = 5,
                y = 2,
                rowStride = 12,
                x = 1,
                pixelStride = 8,
                bufferLimit = 64
            )
        )
    }

    @Test
    fun rejectsOffsetsOutsideBufferOrInvalidStrides() {
        assertNull(OcrBitmapPlan.byteOffset(0, 5, 16, 0, 4, 80))
        assertNull(OcrBitmapPlan.byteOffset(0, 0, 16, 0, 3, 80))
        assertNull(OcrBitmapPlan.byteOffset(0, -1, 16, 0, 4, 80))
        assertNull(OcrBitmapPlan.byteOffset(0, 0, 16, 0, 4, 3))
    }
}
