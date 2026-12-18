package com.drinktea2win.chessscope.capture

import android.media.Image
import kotlin.math.roundToInt

/**
 * Samples the centre of each square in a calibrated board rectangle.
 * Coordinates are normalized to the captured display (0.0..1.0).
 * Pixel data is read directly from the Image buffer and is never retained.
 */
data class BoardRegion(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double
) {
    init {
        require(left >= 0.0 && top >= 0.0 && right <= 1.0 && bottom <= 1.0)
        require(right > left && bottom > top)
    }

    fun squareCenter(file: Int, rank: Int): Pair<Double, Double> {
        require(file in 0..7 && rank in 0..7)
        return Pair(
            left + (file + 0.5) * (right - left) / 8.0,
            top + (rank + 0.5) * (bottom - top) / 8.0
        )
    }

    companion object {
        val FULL_FRAME = BoardRegion(0.0, 0.0, 1.0, 1.0)
    }
}

data class SquareColor(val red: Int, val green: Int, val blue: Int) {
    val brightness: Int get() = (red * 299 + green * 587 + blue * 114) / 1000
}

data class LumaGrid(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val columns: Int,
    val rows: Int,
    val values: IntArray
) {
    init {
        require(columns > 0 && rows > 0)
        require(values.size == columns * rows)
    }

    operator fun get(x: Int, y: Int): Int = values[y * columns + x]
}

data class RgbGrid(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val columns: Int,
    val rows: Int,
    val red: IntArray,
    val green: IntArray,
    val blue: IntArray
) {
    init {
        require(columns > 0 && rows > 0)
        require(red.size == columns * rows)
        require(green.size == columns * rows)
        require(blue.size == columns * rows)
    }

    fun color(x: Int, y: Int): SquareColor {
        val index = y * columns + x
        return SquareColor(red[index], green[index], blue[index])
    }
}

data class BoardFrameSample(
    val width: Int,
    val height: Int,
    val squares: List<SquareColor>
) {
    init {
        require(squares.size == 64)
    }

    val averageBrightness: Int
        get() = squares.map { it.brightness }.average().roundToInt()
}

class BoardFrameSampler {
    private fun checkedGridSize(columns: Int, rows: Int): Int? {
        if (columns <= 0 || rows <= 0) return null
        val size = columns.toLong() * rows.toLong()
        return size.takeIf { it <= Int.MAX_VALUE }?.toInt()
    }

    /**
     * Creates a compact grayscale preview for board localization.
     * The returned array contains luminance only, not a retained screenshot.
     */
    fun sampleLumaGrid(image: Image, columns: Int = 64, rows: Int? = null): LumaGrid? {
        if (image.planes.isEmpty() || image.width <= 0 || image.height <= 0) return null
        if (columns <= 0 || (rows != null && rows <= 0)) return null
        // Keep grid samples at approximately equal source-pixel spacing so a
        // physical square remains square on portrait and landscape displays.
        val actualRows = rows ?: recommendedRows(image.width, image.height, columns)
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        if (pixelStride < 4 || rowStride <= 0) return null

        val size = checkedGridSize(columns, actualRows) ?: return null
        val baseOffset = buffer.position()
        val values = IntArray(size)
        for (gy in 0 until actualRows) {
            val y = ((gy + 0.5) * image.height / actualRows).toInt().coerceIn(0, image.height - 1)
            for (gx in 0 until columns) {
                val x = ((gx + 0.5) * image.width / columns).toInt().coerceIn(0, image.width - 1)
                val offset = OcrBitmapPlan.byteOffset(
                    baseOffset, y, rowStride, x, pixelStride, buffer.limit()
                ) ?: return null
                val argb = OcrBitmapPlan.readArgb(buffer, offset) ?: return null
                val red = (argb ushr 16) and 0xff
                val green = (argb ushr 8) and 0xff
                val blue = argb and 0xff
                values[gy * columns + gx] = (red * 299 + green * 587 + blue * 114) / 1000
            }
        }
        return LumaGrid(image.width, image.height, columns, actualRows, values)
    }

    companion object {
        /** Calculates an aspect-preserving grid height for a fixed width. */
        fun recommendedRows(sourceWidth: Int, sourceHeight: Int, columns: Int = 64): Int {
            require(sourceWidth > 0 && sourceHeight > 0 && columns > 0)
            return (columns.toDouble() * sourceHeight / sourceWidth)
                .roundToInt()
                .coerceAtLeast(1)
        }
    }

    /**
     * Samples a compact RGB grid for local color-feature extraction.
     * Pixel buffers are copied only into small channel arrays and never retained.
     */
    fun sampleRgbGrid(image: Image, columns: Int = 128, rows: Int? = null): RgbGrid? {
        if (image.planes.isEmpty() || image.width <= 0 || image.height <= 0) return null
        if (columns <= 0 || (rows != null && rows <= 0)) return null
        val actualRows = rows ?: recommendedRows(image.width, image.height, columns)
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        if (pixelStride < 4 || rowStride <= 0) return null

        val size = checkedGridSize(columns, actualRows) ?: return null
        val baseOffset = buffer.position()
        val red = IntArray(size)
        val green = IntArray(size)
        val blue = IntArray(size)
        for (gy in 0 until actualRows) {
            val y = ((gy + 0.5) * image.height / actualRows).toInt().coerceIn(0, image.height - 1)
            for (gx in 0 until columns) {
                val x = ((gx + 0.5) * image.width / columns).toInt().coerceIn(0, image.width - 1)
                val offset = OcrBitmapPlan.byteOffset(
                    baseOffset, y, rowStride, x, pixelStride, buffer.limit()
                ) ?: return null
                val argb = OcrBitmapPlan.readArgb(buffer, offset) ?: return null
                val index = gy * columns + gx
                red[index] = (argb ushr 16) and 0xff
                green[index] = (argb ushr 8) and 0xff
                blue[index] = argb and 0xff
            }
        }
        return RgbGrid(image.width, image.height, columns, actualRows, red, green, blue)
    }

    /**
     * Returns 64 RGB samples in rank-major order. This is only a sampling
     * foundation; it does not identify pieces or infer a FEN.
     */
    fun sample(image: Image, region: BoardRegion): BoardFrameSample? {
        if (image.planes.isEmpty() || image.width <= 0 || image.height <= 0) return null
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        if (pixelStride < 4 || rowStride <= 0) return null

        val baseOffset = buffer.position()
        val colors = ArrayList<SquareColor>(64)
        for (rank in 0..7) {
            for (file in 0..7) {
                val (nx, ny) = region.squareCenter(file, rank)
                val x = (nx * image.width).toInt().coerceIn(0, image.width - 1)
                val y = (ny * image.height).toInt().coerceIn(0, image.height - 1)
                val offset = OcrBitmapPlan.byteOffset(
                    baseOffset, y, rowStride, x, pixelStride, buffer.limit()
                ) ?: return null
                val argb = OcrBitmapPlan.readArgb(buffer, offset) ?: return null
                colors += SquareColor(
                    (argb ushr 16) and 0xff,
                    (argb ushr 8) and 0xff,
                    argb and 0xff
                )
            }
        }
        return BoardFrameSample(image.width, image.height, colors)
    }
}
