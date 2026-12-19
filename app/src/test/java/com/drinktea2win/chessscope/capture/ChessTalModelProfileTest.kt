package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChessTalModelProfileTest {
    private fun tensors(): List<SquareImageTensor> =
        (0..7).flatMap { rank ->
            (0..7).map { file ->
                SquareImageTensor(
                    file, rank, 64, 64,
                    FloatArray(64 * 64 * 3) { index ->
                        when (index % 3) {
                            0 -> 1.0f
                            1 -> 0.5f
                            else -> 0.0f
                        }
                    }
                )
            }
        }

    @Test
    fun declaresPublishedSingleChannelInputContract() {
        assertEquals(64, ChessTalModelProfile.spec.inputWidth)
        assertEquals(64, ChessTalModelProfile.spec.inputHeight)
        assertEquals(1, ChessTalModelProfile.spec.inputChannels)
        assertEquals(ImageTensorLayout.NHWC, ChessTalModelProfile.spec.inputLayout)
        assertEquals(13, ChessTalModelProfile.classOrder.size)
    }

    @Test
    fun createsExtractorWithModelPatchDimensions() {
        val extractor = ChessTalModelProfile.createExtractor()
        assertEquals(64, extractor.outputWidth)
        assertEquals(64, extractor.outputHeight)
    }

    @Test
    fun packsRgbPatchesIntoNormalizedGrayscaleInput() {
        val batch = ChessTalModelProfile.createInputBatch(tensors())!!
        assertEquals(1, batch.channels)
        assertEquals(64 * 64 * 64, batch.values.size)
        assertEquals(0.5925f, batch.values[0], 0.0001f)
    }

    @Test
    fun mapsPublishedOutputOrderToNamedClasses() {
        val probabilities = List(13) { index -> if (index == 6) 1.0 else 0.0 }
        val scores = ChessTalModelProfile.toScores(probabilities)
        assertNotNull(scores)
        assertEquals(PieceClass.EMPTY, scores!![6].label)
    }

    @Test
    fun rejectsMalformedOutputVectors() {
        assertNull(ChessTalModelProfile.toScores(List(12) { 1.0 / 12.0 }))
        assertNull(ChessTalModelProfile.toScores(List(13) { 0.1 }))
        assertNull(ChessTalModelProfile.toScores(List(13) { Double.NaN }))
    }

    @Test
    fun rejectsWrongPatchDimensions() {
        val wrong = tensors().map {
            SquareImageTensor(it.file, it.rank, 32, 32, FloatArray(32 * 32 * 3))
        }
        assertNull(ChessTalModelProfile.createInputBatch(wrong))
    }
}
