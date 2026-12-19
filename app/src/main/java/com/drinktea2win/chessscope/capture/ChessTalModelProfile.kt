package com.drinktea2win.chessscope.capture

/**
 * Metadata for the public ChessTal ONNX square classifier.
 *
 * The class order is taken from its published model card. This profile does
 * not download, bundle, or execute the model.
 */
object ChessTalModelProfile {
    val classOrder: List<PieceClass> = listOf(
        PieceClass.BLACK_BISHOP,
        PieceClass.BLACK_KING,
        PieceClass.BLACK_KNIGHT,
        PieceClass.BLACK_PAWN,
        PieceClass.BLACK_QUEEN,
        PieceClass.BLACK_ROOK,
        PieceClass.EMPTY,
        PieceClass.WHITE_BISHOP,
        PieceClass.WHITE_KING,
        PieceClass.WHITE_KNIGHT,
        PieceClass.WHITE_PAWN,
        PieceClass.WHITE_QUEEN,
        PieceClass.WHITE_ROOK
    )

    val spec = PieceClassifierModelSpec(
        inputWidth = 64,
        inputHeight = 64,
        inputLayout = ImageTensorLayout.NHWC,
        classOrder = classOrder,
        inputChannels = 1
    )

    /**
     * Converts one raw model output vector into labelled probabilities.
     * Returns null for a malformed vector; confidence policy is applied later.
     */
    fun toScores(probabilities: List<Double>): List<PieceClassScore>? {
        if (probabilities.size != classOrder.size) return null
        if (probabilities.any { !it.isFinite() || it !in 0.0..1.0 }) return null
        if (kotlin.math.abs(probabilities.sum() - 1.0) > 0.02) return null
        return classOrder.mapIndexed { index, label ->
            PieceClassScore(label, probabilities[index])
        }
    }

    /**
     * Creates the square extractor with the model's documented patch dimensions.
     * This keeps the generic extractor's smaller default from silently producing
     * an incompatible 32x32 input.
     */
    fun createExtractor(innerMargin: Double = 0.06): SquareImageTensorExtractor =
        SquareImageTensorExtractor(
            outputWidth = spec.inputWidth,
            outputHeight = spec.inputHeight,
            innerMargin = innerMargin
        )

    /** Extracts and packs a board directly using this model profile's dimensions. */
    fun createInputBatch(
        grid: RgbGrid,
        region: BoardRegion,
        innerMargin: Double = 0.06
    ): SquareImageTensorBatch? {
        val tensors = createExtractor(innerMargin).extract(grid, region) ?: return null
        return createInputBatch(tensors)
    }

    /**
     * Packs 64 already-resized RGB patches as a one-channel grayscale batch.
     * The caller must use the model's documented patch dimensions.
     */
    fun createInputBatch(tensors: List<SquareImageTensor>): SquareImageTensorBatch? {
        if (tensors.size != 64 || tensors.any { it.width != 64 || it.height != 64 }) {
            return null
        }
        return SquareImageTensorBatch.from(
            tensors = tensors,
            layout = ImageTensorLayout.NHWC,
            grayscale = true
        )
    }
}
