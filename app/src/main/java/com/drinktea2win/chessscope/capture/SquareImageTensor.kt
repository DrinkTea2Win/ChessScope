package com.drinktea2win.chessscope.capture

/**
 * Associates a sampled screen cell with its algebraic chess coordinate.
 * The tensor itself remains unchanged; only its board coordinates are mapped.
 */
data class ChessSquareImageTensor(
    val square: ChessSquare,
    val tensor: SquareImageTensor
)

object SquareImageTensorMapper {
    /**
     * Maps all 64 rank-major screen tensors into chess coordinates.
     * Returns null for incomplete, duplicate, or out-of-range screen cells.
     */
    fun toChessCoordinates(
        tensors: List<SquareImageTensor>,
        orientation: BoardOrientation
    ): List<ChessSquareImageTensor>? {
        if (tensors.size != 64) return null
        if (tensors.map { it.file to it.rank }.toSet().size != 64) return null

        val mapped = tensors.map { tensor ->
            val square = BoardCoordinateMapper.toChessSquare(
                tensor.file,
                tensor.rank,
                orientation
            ) ?: return null
            ChessSquareImageTensor(square, tensor)
        }
        if (mapped.map { it.square }.toSet().size != 64) return null
        return mapped
    }
}
