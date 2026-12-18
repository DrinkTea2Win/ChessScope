package com.drinktea2win.chessscope.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SquareImageTensorMapperTest {
    private fun tensors() = (0..7).flatMap { rank ->
        (0..7).map { file ->
            SquareImageTensor(file, rank, 1, 1, floatArrayOf(0.1f, 0.2f, 0.3f))
        }
    }

    @Test
    fun mapsLichessWhiteAtBottomCoordinates() {
        val mapped = SquareImageTensorMapper.toChessCoordinates(
            tensors(),
            BoardOrientation.WHITE_AT_BOTTOM
        )!!

        assertEquals(ChessSquare('a', 8), mapped.single { it.tensor.file == 0 && it.tensor.rank == 0 }.square)
        assertEquals(ChessSquare('h', 1), mapped.single { it.tensor.file == 7 && it.tensor.rank == 7 }.square)
        assertEquals(64, mapped.map { it.square }.toSet().size)
    }

    @Test
    fun reversesBothAxesWhenWhiteIsAtTop() {
        val mapped = SquareImageTensorMapper.toChessCoordinates(
            tensors(),
            BoardOrientation.WHITE_AT_TOP
        )!!

        assertEquals(ChessSquare('h', 1), mapped.single { it.tensor.file == 0 && it.tensor.rank == 0 }.square)
        assertEquals(ChessSquare('a', 8), mapped.single { it.tensor.file == 7 && it.tensor.rank == 7 }.square)
    }

    @Test
    fun rejectsIncompleteOrDuplicateTensorCoordinates() {
        val all = tensors()
        assertNull(SquareImageTensorMapper.toChessCoordinates(all.dropLast(1), BoardOrientation.WHITE_AT_BOTTOM))
        assertNull(
            SquareImageTensorMapper.toChessCoordinates(
                all.dropLast(1) + all.first(),
                BoardOrientation.WHITE_AT_BOTTOM
            )
        )
    }
}
