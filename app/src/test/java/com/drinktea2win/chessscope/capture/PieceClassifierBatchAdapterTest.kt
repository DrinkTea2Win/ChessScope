package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PieceClassifierBatchAdapterTest {
    private fun batch(): SquareImageTensorBatch {
        val tensors = (0..7).flatMap { rank ->
            (0..7).map { file ->
                SquareImageTensor(file, rank, 1, 1, floatArrayOf(0.2f, 0.3f, 0.4f))
            }
        }
        return SquareImageTensorBatch.from(tensors)!!
    }

    private fun predictions(label: PieceClass = PieceClass.EMPTY): List<List<PieceClassScore>> {
        return List(64) {
            PieceClass.entries.map { current ->
                PieceClassScore(current, if (current == label) 0.99 else 0.01 / 12.0)
            }
        }
    }

    @Test
    fun mapsTopLeftScreenCellToA8WhenWhiteIsAtBottom() {
        val position = PieceClassifierBatchAdapter().toPosition(
            batch(), predictions(), BoardOrientation.WHITE_AT_BOTTOM
        )
        assertNotNull(position)
        assertEquals(
            SquareClassification.Empty,
            position!!.squares.single { it.file == 0 && it.rank == 7 }.classification
        )
    }

    @Test
    fun mapsTopLeftScreenCellToH1WhenWhiteIsAtTop() {
        val position = PieceClassifierBatchAdapter().toPosition(
            batch(), predictions(), BoardOrientation.WHITE_AT_TOP
        )
        assertNotNull(position)
        assertEquals(
            64,
            position!!.squares.map { it.file to it.rank }.toSet().size
        )
        assertNotNull(position.squares.singleOrNull { it.file == 7 && it.rank == 0 })
    }

    @Test
    fun preservesPredictionsForTheCorrespondingScreenCell() {
        val modelOutput = predictions().toMutableList()
        modelOutput[0] = PieceClass.entries.map { current ->
            PieceClassScore(current, if (current == PieceClass.WHITE_ROOK) 0.99 else 0.01 / 12.0)
        }
        val position = PieceClassifierBatchAdapter().toPosition(
            batch(), modelOutput, BoardOrientation.WHITE_AT_BOTTOM
        )!!
        assertEquals(
            SquareClassification.Piece(RecognizedPiece.WHITE_ROOK),
            position.squares.single { it.file == 0 && it.rank == 7 }.classification
        )
    }

    @Test
    fun rejectsWrongPredictionCount() {
        assertNull(
            PieceClassifierBatchAdapter().toPosition(
                batch(), predictions().dropLast(1), BoardOrientation.WHITE_AT_BOTTOM
            )
        )
    }
}
