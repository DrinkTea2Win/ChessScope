package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PieceClassifierOutputAdapterTest {
    private fun scores(best: PieceClass, probability: Double = 0.98): List<PieceClassScore> {
        val remaining = (1.0 - probability) / (PieceClass.entries.size - 1)
        return PieceClass.entries.map {
            PieceClassScore(it, if (it == best) probability else remaining)
        }
    }

    private fun board(
        override: (Int, Int) -> List<PieceClassScore> = { _, _ -> scores(PieceClass.EMPTY) }
    ) = (0..7).flatMap { rank ->
        (0..7).map { file ->
            SquareClassifierOutput(file, rank, override(file, rank))
        }
    }

    @Test
    fun convertsHighConfidenceLabelsToSemanticSquares() {
        val output = board { file, rank ->
            when {
                file == 4 && rank == 0 -> scores(PieceClass.WHITE_KING)
                file == 4 && rank == 7 -> scores(PieceClass.BLACK_KING)
                else -> scores(PieceClass.EMPTY)
            }
        }
        val position = PieceClassifierOutputAdapter().toPosition(output)!!
        assertEquals(
            SquareClassification.Piece(RecognizedPiece.WHITE_KING),
            position.squares.single { it.file == 4 && it.rank == 0 }.classification
        )
        assertEquals(SquareClassification.Empty, position.squares.first().classification)
    }

    @Test
    fun lowConfidenceOrAmbiguousScoresBecomeUnknown() {
        val lowConfidence = scores(PieceClass.WHITE_QUEEN, 0.60)
        val ambiguous = PieceClass.entries.map {
            PieceClassScore(it, if (it == PieceClass.WHITE_QUEEN || it == PieceClass.BLACK_QUEEN) {
                0.49
            } else {
                0.02 / (PieceClass.entries.size - 2)
            })
        }
        val output = board { file, rank ->
            when {
                file == 0 && rank == 0 -> lowConfidence
                file == 1 && rank == 0 -> ambiguous
                else -> scores(PieceClass.EMPTY)
            }
        }
        val position = PieceClassifierOutputAdapter().toPosition(output)!!
        assertEquals(
            SquareClassification.Unknown,
            position.squares.single { it.file == 0 && it.rank == 0 }.classification
        )
        assertEquals(
            SquareClassification.Unknown,
            position.squares.single { it.file == 1 && it.rank == 0 }.classification
        )
    }

    @Test
    fun rejectsMissingAndDuplicateSquareOutputs() {
        val outputs = board()
        assertNull(PieceClassifierOutputAdapter().toPosition(outputs.dropLast(1)))
        assertNull(PieceClassifierOutputAdapter().toPosition(outputs.dropLast(1) + outputs.first()))
    }

    @Test
    fun rejectsMalformedProbabilityVectors() {
        val invalidSum = PieceClass.entries.map { PieceClassScore(it, 0.5) }
        val duplicateLabel = scores(PieceClass.EMPTY).dropLast(1) +
            PieceClassScore(PieceClass.EMPTY, 0.01)
        val invalidCoordinates = runCatching {
            SquareClassifierOutput(8, 0, scores(PieceClass.EMPTY))
        }
        val invalidProbabilities = runCatching {
            SquareClassifierOutput(0, 0, invalidSum)
        }
        val duplicateLabels = runCatching {
            SquareClassifierOutput(0, 0, duplicateLabel)
        }
        assertEquals(true, invalidCoordinates.isFailure)
        assertEquals(true, invalidProbabilities.isFailure)
        assertEquals(true, duplicateLabels.isFailure)
    }
}
