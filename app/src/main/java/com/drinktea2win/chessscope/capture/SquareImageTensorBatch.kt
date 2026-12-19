package com.drinktea2win.chessscope.capture

/**
 * Memory layout expected by an image-model input tensor.
 *
 * NHWC: [batch, height, width, channels]
 * NCHW: [batch, channels, height, width]
 */
enum class ImageTensorLayout {
    NHWC,
    NCHW
}

/**
 * A deterministic batch of the 64 square patches, ordered from the top-left
 * screen square to the bottom-right screen square (rank-major, file-minor).
 *
 * The coordinate list must be retained alongside model output so predictions
 * can be mapped back to board cells. No inference is performed here.
 */
data class SquareImageTensorBatch(
    val batchSize: Int,
    val width: Int,
    val height: Int,
    val layout: ImageTensorLayout,
    val channels: Int,
    val screenCoordinates: List<Pair<Int, Int>>,
    val values: FloatArray
) {
    init {
        require(batchSize == 64)
        require(width > 0 && height > 0)
        require(channels in 1..3)
        require(screenCoordinates.size == batchSize)
        require(screenCoordinates.toSet().size == batchSize)
        require(screenCoordinates.all { (file, rank) -> file in 0..7 && rank in 0..7 })
        require(values.size.toLong() == batchSize.toLong() * width * height * channels)
    }

    companion object {
        fun from(
            tensors: List<SquareImageTensor>,
            layout: ImageTensorLayout = ImageTensorLayout.NHWC,
            grayscale: Boolean = false
        ): SquareImageTensorBatch? {
            if (tensors.size != 64) return null
            val first = tensors.first()
            if (tensors.any { it.width != first.width || it.height != first.height }) return null
            if (tensors.map { it.file to it.rank }.toSet().size != 64) return null

            val ordered = tensors.sortedWith(
                compareBy<SquareImageTensor> { it.rank }.thenBy { it.file }
            )
            val pixelsPerSquare = first.width.toLong() * first.height
            val channels = if (grayscale) 1 else 3
            val totalValues = pixelsPerSquare * channels.toLong() * 64L
            if (totalValues > Int.MAX_VALUE) return null
            val output = FloatArray(totalValues.toInt())

            var target = 0
            for (tensor in ordered) {
                when (layout) {
                    ImageTensorLayout.NHWC -> {
                        if (grayscale) {
                            for (pixel in 0 until pixelsPerSquare.toInt()) {
                                val offset = pixel * 3
                                output[target++] = 0.299f * tensor.rgb[offset] +
                                    0.587f * tensor.rgb[offset + 1] +
                                    0.114f * tensor.rgb[offset + 2]
                            }
                        } else {
                            tensor.rgb.copyInto(output, target)
                            target += tensor.rgb.size
                        }
                    }
                    ImageTensorLayout.NCHW -> {
                        val planeSize = first.width * first.height
                        if (grayscale) {
                            for (pixel in 0 until planeSize) {
                                val offset = pixel * 3
                                output[target++] = 0.299f * tensor.rgb[offset] +
                                    0.587f * tensor.rgb[offset + 1] +
                                    0.114f * tensor.rgb[offset + 2]
                            }
                        } else {
                            for (channel in 0..2) {
                                for (pixel in 0 until planeSize) {
                                    output[target++] = tensor.rgb[pixel * 3 + channel]
                                }
                            }
                        }
                    }
                }
            }

            return SquareImageTensorBatch(
                batchSize = 64,
                width = first.width,
                height = first.height,
                layout = layout,
                channels = channels,
                screenCoordinates = ordered.map { it.file to it.rank },
                values = output
            )
        }
    }
}
