package com.drinktea2win.chessscope.capture

/**
 * Joins per-square model probabilities with the coordinate order retained by
 * SquareImageTensorBatch, then converts screen cells into algebraic squares.
 *
 * The adapter accepts model output only; it does not load a model or run
 * inference. It refuses mismatched or incomplete batches.
 */
class PieceClassifierBatchAdapter(
    private val outputAdapter: PieceClassifierOutputAdapter = PieceClassifierOutputAdapter()
) {
    fun toPosition(
        batch: SquareImageTensorBatch,
        predictions: List<List<PieceClassScore>>,
        orientation: BoardOrientation
    ): RecognizedBoardPosition? {
        if (batch.batchSize != 64 || predictions.size != batch.batchSize) return null
        if (batch.screenCoordinates.size != batch.batchSize) return null

        val outputs = ArrayList<SquareClassifierOutput>(64)
        for (index in 0 until batch.batchSize) {
            val (screenFile, screenRank) = batch.screenCoordinates[index]
            val square = BoardCoordinateMapper.toChessSquare(
                screenFile,
                screenRank,
                orientation
            ) ?: return null
            val file = square.file - 'a'
            val rank = square.rank - 1
            val scores = try {
                predictions[index].map { it }
            } catch (_: RuntimeException) {
                return null
            }
            outputs += SquareClassifierOutput(file, rank, scores)
        }
        return outputAdapter.toPosition(outputs)
    }
}
