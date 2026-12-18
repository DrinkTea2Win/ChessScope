package com.drinktea2win.chessscope.chess

import com.drinktea2win.chessscope.capture.RecognizedBoardPosition
import com.drinktea2win.chessscope.capture.RecognizedPiece
import com.drinktea2win.chessscope.capture.RecognizedSquare
import com.drinktea2win.chessscope.capture.SquareClassification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognizedFenBuilderTest {
    private fun kingsOnlyPosition() = RecognizedBoardPosition(
        (0..7).flatMap { rank ->
            (0..7).map { file ->
                val classification = when {
                    file == 4 && rank == 0 ->
                        SquareClassification.Piece(RecognizedPiece.WHITE_KING)
                    file == 4 && rank == 7 ->
                        SquareClassification.Piece(RecognizedPiece.BLACK_KING)
                    else -> SquareClassification.Empty
                }
                RecognizedSquare(file, rank, classification, 1.0)
            }
        }
    )

    @Test
    fun buildsSixFieldFenFromExplicitMetadata() {
        val result = RecognizedFenBuilder.build(
            kingsOnlyPosition(),
            FenMetadata(
                sideToMove = SideToMove.BLACK,
                castlingRights = setOf(
                    CastlingRight.BLACK_QUEENSIDE,
                    CastlingRight.WHITE_KINGSIDE
                ),
                enPassantSquare = "e3",
                halfmoveClock = 7,
                fullmoveNumber = 12
            )
        )
        assertEquals(
            FenValidator.Result.Valid("4k3/8/8/8/8/8/8/4K3 b Kq e3 7 12"),
            result
        )
    }

    @Test
    fun usesDashWhenNoCastlingRightsOrEnPassantSquareExist() {
        val result = RecognizedFenBuilder.build(
            kingsOnlyPosition(),
            FenMetadata(sideToMove = SideToMove.WHITE)
        )
        assertEquals(
            FenValidator.Result.Valid("4k3/8/8/8/8/8/8/4K3 w - - 0 1"),
            result
        )
    }

    @Test
    fun refusesUncertainBoardInsteadOfProducingFen() {
        val position = RecognizedBoardPosition(
            kingsOnlyPosition().squares.mapIndexed { index, square ->
                if (index == 27) square.copy(classification = SquareClassification.Unknown)
                else square
            }
        )
        val result = RecognizedFenBuilder.build(
            position,
            FenMetadata(sideToMove = SideToMove.WHITE)
        )
        assertTrue(result is FenValidator.Result.Invalid)
    }

    @Test
    fun metadataRejectsInvalidCountersAndEnPassantSquares() {
        assertTrue(runCatching {
            FenMetadata(SideToMove.WHITE, halfmoveClock = -1)
        }.isFailure)
        assertTrue(runCatching {
            FenMetadata(SideToMove.WHITE, enPassantSquare = "z9")
        }.isFailure)
        assertTrue(runCatching {
            FenMetadata(SideToMove.WHITE, fullmoveNumber = 0)
        }.isFailure)
    }
}
