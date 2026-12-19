package com.drinktea2win.chessscope.capture

import android.media.Image
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Prepares full-resolution screen-capture squares for ChessTal.
 *
 * Unlike RgbGrid-based feature extraction, this reads pixels directly from
 * the MediaProjection Image plane so the 64x64 model patches retain piece
 * detail. The image is sampled synchronously and never retained.
 */
class ChessTalImagePreprocessor {
    fun createBatch(image: Image, region: BoardRegion): SquareImageTensorBatch? {
        if (image.width <= 0 || image.height <= 0 || image.planes.isEmpty()) return null
        val plane = image.planes[0]
        if (plane.pixelStride < 4 || plane.rowStride <= 0) return null
        val buffer = plane.buffer
        val baseOffset = buffer.position()
        val squares = ArrayList<SquareImageTensor>(64)

        val boardLeft = (region.left * image.width).roundToInt()
        val boardTop = (region.top * image.height).roundToInt()
        val boardRight = (region.right * image.width).roundToInt()
        val boardBottom = (region.bottom * image.height).roundToInt()
        val boardWidth = boardRight - boardLeft
        val boardHeight = boardBottom - boardTop
        if (boardWidth < 8 || boardHeight < 8) return null

        for (rank in 0..7) {
            for (file in 0..7) {
                val left = boardLeft + file * boardWidth / 8
                val right = boardLeft + (file + 1) * boardWidth / 8
                val top = boardTop + rank * boardHeight / 8
                val bottom = boardTop + (rank + 1) * boardHeight / 8
                val sourceWidth = right - left
                val sourceHeight = bottom - top
                if (sourceWidth <= 0 || sourceHeight <= 0) return null

                val sourcePixelCount = sourceWidth.toLong() * sourceHeight.toLong()
                if (sourcePixelCount <= 0L || sourcePixelCount > Int.MAX_VALUE) return null
                val gray = IntArray(sourcePixelCount.toInt())
                for (y in 0 until sourceHeight) {
                    for (x in 0 until sourceWidth) {
                        val offset = OcrBitmapPlan.byteOffset(
                            baseOffset, top + y, plane.rowStride, left + x,
                            plane.pixelStride, buffer.limit()
                        ) ?: return null
                        val argb = OcrBitmapPlan.readArgb(buffer, offset) ?: return null
                        val red = (argb ushr 16) and 0xff
                        val green = (argb ushr 8) and 0xff
                        val blue = argb and 0xff
                        // Equivalent channel weighting to OpenCV BGR2GRAY.
                        gray[y * sourceWidth + x] =
                            (0.299 * red + 0.587 * green + 0.114 * blue).roundToInt()
                    }
                }

                val resized = if (sourceWidth >= 64 && sourceHeight >= 64) {
                    resizeArea(gray, sourceWidth, sourceHeight, 64, 64)
                } else {
                    resizeLanczos4(gray, sourceWidth, sourceHeight, 64, 64)
                }
                // SquareImageTensor is the existing normalized patch carrier.
                // Replicate gray into RGB; batch packing collapses it to one channel.
                val rgb = FloatArray(64 * 64 * 3)
                for (i in resized.indices) {
                    val value = resized[i] / 255.0f
                    val offset = i * 3
                    rgb[offset] = value
                    rgb[offset + 1] = value
                    rgb[offset + 2] = value
                }
                squares += SquareImageTensor(file, rank, 64, 64, rgb)
            }
        }
        return ChessTalModelProfile.createInputBatch(squares)
    }

    companion object {
        internal fun resizeArea(
            source: IntArray,
            sourceWidth: Int,
            sourceHeight: Int,
            targetWidth: Int,
            targetHeight: Int
        ): IntArray {
            require(sourceWidth >= targetWidth && sourceHeight >= targetHeight)
            require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
            require(source.size.toLong() == sourceWidth.toLong() * sourceHeight.toLong())
            val output = IntArray(outputSize.toInt())
            for (ty in 0 until targetHeight) {
                val y0 = ty.toDouble() * sourceHeight / targetHeight
                val y1 = (ty + 1).toDouble() * sourceHeight / targetHeight
                for (tx in 0 until targetWidth) {
                    val x0 = tx.toDouble() * sourceWidth / targetWidth
                    val x1 = (tx + 1).toDouble() * sourceWidth / targetWidth
                    var weighted = 0.0
                    var area = 0.0
                    for (sy in floor(y0).toInt() until ceil(y1).toInt()) {
                        val wy = (minOf(y1, sy + 1.0) - maxOf(y0, sy.toDouble())).coerceAtLeast(0.0)
                        for (sx in floor(x0).toInt() until ceil(x1).toInt()) {
                            val wx = (minOf(x1, sx + 1.0) - maxOf(x0, sx.toDouble())).coerceAtLeast(0.0)
                            val weight = wx * wy
                            weighted += source[sy * sourceWidth + sx] * weight
                            area += weight
                        }
                    }
                    output[ty * targetWidth + tx] =
                        (weighted / area).roundToInt().coerceIn(0, 255)
                }
            }
            return output
        }

        internal fun resizeLanczos4(
            source: IntArray,
            sourceWidth: Int,
            sourceHeight: Int,
            targetWidth: Int,
            targetHeight: Int
        ): IntArray {
            require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
            require(source.size.toLong() == sourceWidth.toLong() * sourceHeight.toLong())
            val horizontalSize = targetWidth.toLong() * sourceHeight.toLong()
            val outputSize = targetWidth.toLong() * targetHeight.toLong()
            require(horizontalSize <= Int.MAX_VALUE && outputSize <= Int.MAX_VALUE)
            val horizontal = DoubleArray(horizontalSize.toInt())
            val scaleX = sourceWidth.toDouble() / targetWidth
            for (y in 0 until sourceHeight) {
                for (x in 0 until targetWidth) {
                    val center = (x + 0.5) * scaleX - 0.5
                    val first = floor(center - 4.0).toInt() + 1
                    var total = 0.0
                    var weightTotal = 0.0
                    for (sample in first..(first + 7)) {
                        val weight = lanczos(center - sample)
                        val clamped = sample.coerceIn(0, sourceWidth - 1)
                        total += source[y * sourceWidth + clamped] * weight
                        weightTotal += weight
                    }
                    horizontal[y * targetWidth + x] =
                        if (abs(weightTotal) < 1e-12) 0.0 else total / weightTotal
                }
            }

            val output = IntArray(targetWidth * targetHeight)
            val scaleY = sourceHeight.toDouble() / targetHeight
            for (y in 0 until targetHeight) {
                val center = (y + 0.5) * scaleY - 0.5
                val first = floor(center - 4.0).toInt() + 1
                for (x in 0 until targetWidth) {
                    var total = 0.0
                    var weightTotal = 0.0
                    for (sample in first..(first + 7)) {
                        val weight = lanczos(center - sample)
                        val clamped = sample.coerceIn(0, sourceHeight - 1)
                        total += horizontal[clamped * targetWidth + x] * weight
                        weightTotal += weight
                    }
                    output[y * targetWidth + x] =
                        (if (abs(weightTotal) < 1e-12) 0.0 else total / weightTotal)
                            .roundToInt().coerceIn(0, 255)
                }
            }
            return output
        }

        private fun lanczos(value: Double): Double {
            if (value == 0.0) return 1.0
            if (abs(value) >= 4.0) return 0.0
            val pix = PI * value
            return (sin(pix) / pix) * (sin(pix / 4.0) / (pix / 4.0))
        }
    }
}
