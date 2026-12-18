package com.drinktea2win.chessscope.capture

/**
 * Pure sizing and byte-offset helpers for bounded OCR frame conversion.
 * Coordinates are nearest-neighbour samples from the original image.
 */
data class OcrBitmapPlan private constructor(
    val width: Int,
    val height: Int,
    val pixelCount: Int
) {
    fun sourceCoordinate(targetCoordinate: Int, targetSize: Int, sourceSize: Int): Int {
        require(targetCoordinate in 0 until targetSize)
        require(targetSize > 0 && sourceSize > 0)
        return (targetCoordinate.toLong() * sourceSize / targetSize).toInt()
            .coerceIn(0, sourceSize - 1)
    }

    companion object {
        fun create(
            sourceWidth: Int,
            sourceHeight: Int,
            maxDimension: Int,
            maxPixels: Long
        ): OcrBitmapPlan? {
            if (sourceWidth <= 0 || sourceHeight <= 0 || maxDimension <= 0 || maxPixels <= 0L) {
                return null
            }
            val scale = minOf(1.0, maxDimension.toDouble() / maxOf(sourceWidth, sourceHeight))
            val width = (sourceWidth * scale).toInt().coerceAtLeast(1)
            val height = (sourceHeight * scale).toInt().coerceAtLeast(1)
            val count = width.toLong() * height.toLong()
            if (count <= 0L || count > maxPixels || count > Int.MAX_VALUE) return null
            return OcrBitmapPlan(width, height, count.toInt())
        }

        fun byteOffset(
            baseOffset: Int,
            y: Int,
            rowStride: Int,
            x: Int,
            pixelStride: Int,
            bufferLimit: Int
        ): Int? {
            if (baseOffset < 0 || y < 0 || rowStride <= 0 || x < 0 || pixelStride < 4) {
                return null
            }
            val offset = baseOffset.toLong() +
                y.toLong() * rowStride.toLong() +
                x.toLong() * pixelStride.toLong()
            if (offset < baseOffset.toLong() || offset + 3L >= bufferLimit.toLong() ||
                offset > Int.MAX_VALUE
            ) return null
            return offset.toInt()
        }
    }
}
