package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PieceClassifierContractTest {
    private fun batch(
        width: Int = 2,
        height: Int = 2,
        layout: ImageTensorLayout = ImageTensorLayout.NHWC,
        value: Float = 0.5f
    ): SquareImageTensorBatch {
        val tensors = (0..7).flatMap { rank ->
            (0..7).map { file ->
                SquareImageTensor(
                    file, rank, width, height,
                    FloatArray(width * height * 3) { value }
                )
            }
        }
        return SquareImageTensorBatch.from(tensors, layout)!!
    }

    private fun predictions(): List<List<PieceClassScore>> = List(64) {
        PieceClass.entries.map { label ->
            PieceClassScore(label, if (label == PieceClass.EMPTY) 0.99 else 0.01 / 12.0)
        }
    }

    private fun classifier(
        spec: PieceClassifierModelSpec = PieceClassifierModelSpec(
            2, 2, ImageTensorLayout.NHWC, PieceClass.entries.toList()
        ),
        output: List<List<PieceClassScore>>? = predictions()
    ) = object : PieceClassifier {
        override val spec = spec
        override fun classify(batch: SquareImageTensorBatch) = output
    }

    @Test
    fun acceptsMatchingBatchAndClassOrder() {
        val spec = PieceClassifierModelSpec(
            2, 2, ImageTensorLayout.NHWC, PieceClass.entries.toList()
        )
        assertNotNull(PieceClassifierRunner(classifier(spec)).classify(
            batch(), BoardOrientation.WHITE_AT_BOTTOM
        ))
    }

    @Test
    fun rejectsWrongInputDimensionsBeforeInference() {
        val spec = PieceClassifierModelSpec(
            3, 3, ImageTensorLayout.NHWC, PieceClass.entries.toList()
        )
        assertNull(PieceClassifierRunner(classifier(spec)).classify(
            batch(), BoardOrientation.WHITE_AT_BOTTOM
        ))
    }

    @Test
    fun rejectsWrongTensorLayout() {
        val spec = PieceClassifierModelSpec(
            2, 2, ImageTensorLayout.NCHW, PieceClass.entries.toList()
        )
        assertNull(PieceClassifierRunner(classifier(spec)).classify(
            batch(), BoardOrientation.WHITE_AT_BOTTOM
        ))
    }

    @Test
    fun rejectsIncompleteModelOutput() {
        assertNull(PieceClassifierRunner(classifier(output = predictions().dropLast(1))).classify(
            batch(), BoardOrientation.WHITE_AT_BOTTOM
        ))
    }

    @Test
    fun rejectsOutOfRangeInputValues() {
        val spec = PieceClassifierModelSpec(
            2, 2, ImageTensorLayout.NHWC, PieceClass.entries.toList()
        )
        assertNull(PieceClassifierRunner(classifier(spec)).classify(
            batch(value = 1.5f), BoardOrientation.WHITE_AT_BOTTOM
        ))
    }
}
