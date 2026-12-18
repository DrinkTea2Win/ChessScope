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

        val colors = ArrayList<SquareColor>(64)
        for (rank in 0..7) {
            for (file in 0..7) {
                val (nx, ny) = region.squareCenter(file, rank)
                val x = (nx * image.width).toInt().coerceIn(0, image.width - 1)
                val y = (ny * image.height).toInt().coerceIn(0, image.height - 1)
                val offset = y * rowStride + x * pixelStride
                if (offset < 0 || offset + 2 >= buffer.limit()) return null
                colors += SquareColor(
                    buffer.get(offset).toInt() and 0xff,
                    buffer.get(offset + 1).toInt() and 0xff,
                    buffer.get(offset + 2).toInt() and 0xff
                )
            }
        }
        return BoardFrameSample(image.width, image.height, colors)
    }
}
