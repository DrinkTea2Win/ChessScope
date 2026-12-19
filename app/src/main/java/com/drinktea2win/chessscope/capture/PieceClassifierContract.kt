package com.drinktea2win.chessscope.capture

/**
 * Explicit input/output contract for a future on-device piece classifier.
 *
 * The current project does not ship a model or inference runtime. A backend
 * must declare this contract before its output can be mapped to a position.
 */
data class PieceClassifierModelSpec(
    val inputWidth: Int,
    val inputHeight: Int,
    val inputLayout: ImageTensorLayout,
    val classOrder: List<PieceClass>,
    val inputChannels: Int = 3,
    val inputMinimum: Float = 0f,
    val inputMaximum: Float = 1f
) {
    init {
        require(inputWidth > 0 && inputHeight > 0)
        require(inputChannels in 1..3)
        require(classOrder.size == PieceClass.entries.size)
        require(classOrder.toSet().size == PieceClass.entries.size)
        require(classOrder.toSet() == PieceClass.entries.toSet())
        require(inputMinimum.isFinite() && inputMaximum.isFinite())
        require(inputMinimum < inputMaximum)
    }

    fun accepts(batch: SquareImageTensorBatch): Boolean =
        batch.batchSize == 64 &&
            batch.width == inputWidth &&
            batch.height == inputHeight &&
            batch.layout == inputLayout &&
            batch.channels == inputChannels &&
            batch.values.all { it.isFinite() && it in inputMinimum..inputMaximum }
}

/**
 * Backend boundary for a model that returns one 13-class probability vector
 * for each of the 64 input squares, in the same order as the input batch.
 */
interface PieceClassifier {
    val spec: PieceClassifierModelSpec

    /** Returns null when inference cannot produce a complete 64-square result. */
    fun classify(batch: SquareImageTensorBatch): List<List<PieceClassScore>>?
}

/** Validates the model contract before allowing predictions into the adapter. */
class PieceClassifierRunner(
    private val classifier: PieceClassifier,
    private val batchAdapter: PieceClassifierBatchAdapter = PieceClassifierBatchAdapter()
) {
    fun classify(
        batch: SquareImageTensorBatch,
        orientation: BoardOrientation
    ): RecognizedBoardPosition? {
        if (!classifier.spec.accepts(batch)) return null
        val predictions = try {
            classifier.classify(batch)
        } catch (_: RuntimeException) {
            null
        } ?: return null
        return try {
            batchAdapter.toPosition(batch, predictions, orientation)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
