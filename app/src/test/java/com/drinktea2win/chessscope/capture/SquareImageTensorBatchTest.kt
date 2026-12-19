package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SquareImageTensorBatchTest {
    private fun tensors(): List<SquareImageTensor> =
        (0..7).flatMap { rank ->
            (0..7).map { file ->
                SquareImageTensor(
                    file = file,
                    rank = rank,
                    width = 2,
                    height = 1,
                    rgb = floatArrayOf(
                        file / 7.0f, rank / 7.0f, 0.25f,
                        0.5f, 0.75f, (file + rank) / 14.0f
                    )
                )
            }
        }

    @Test
    fun createsDeterministicNhwcBatch() {
        val batch = SquareImageTensorBatch.from(
            tensors().reversed(),
            ImageTensorLayout.NHWC
        )!!

        assertEquals(64, batch.batchSize)
        assertEquals(2, batch.width)
        assertEquals(1, batch.height)
        assertEquals(64 * 2 * 1 * 3, batch.values.size)
        assertEquals(0 to 0, batch.screenCoordinates.first())
        assertEquals(7 to 7, batch.screenCoordinates.last())
        assertEquals(0.0f, batch.values[0], 0.0f)
        assertEquals(1.0f / 7.0f, batch.values[6], 0.0001f)
    }

    @Test
    fun convertsInterleavedRgbToNchwPlanes() {
        val batch = SquareImageTensorBatch.from(
            tensors(),
            ImageTensorLayout.NCHW
        )!!

        // First square: R plane, then G plane, then B plane.
        assertEquals(0.0f, batch.values[0], 0.0f)
        assertEquals(0.5f, batch.values[1], 0.0f)
        assertEquals(0.0f, batch.values[2], 0.0f)
        assertEquals(0.75f, batch.values[3], 0.0f)
        assertEquals(0.25f, batch.values[4], 0.0f)
        assertEquals(0.0f, batch.values[5], 0.0f)
    }

    @Test
    fun rejectsIncompleteDuplicateAndMismatchedInputs() {
        val all = tensors()
        assertNull(SquareImageTensorBatch.from(all.dropLast(1)))
        assertNull(SquareImageTensorBatch.from(all.dropLast(1) + all.first()))
        val mismatched = all.toMutableList()
        mismatched[10] = SquareImageTensor(2, 1, 1, 1, floatArrayOf(0f, 0f, 0f))
        assertNull(SquareImageTensorBatch.from(mismatched))
    }
}
