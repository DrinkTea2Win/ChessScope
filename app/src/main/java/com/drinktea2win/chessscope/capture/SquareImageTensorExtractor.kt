package com.drinktea2win.chessscope.capture

/**
 * A normalized RGB image patch for one board square.
 *
 * Values are channel-last floats in [0, 1], suitable as input to a future
 * on-device image classifier. This class does not classify chess pieces.
 */
data class SquareImageTensor(
    val file: Int,
    val rank: Int,
    val width: Int,
    val height: Int,
    val rgb: FloatArray
) {
    init {
        require(file in 0..7 && rank in 0..7)
        require(width > 0 && height > 0)
        require(rgb.size == width * height * 3)
        require(rgb.all { it.isFinite() && it in 0.0f..1.0f })
    }

    fun channel(x: Int, y: Int, channel: Int): Float {
        require(x in 0 until width && y in 0 until height && channel in 0..2)
        return rgb[(y * width + x) * 3 + channel]
    }
}

/**
 * Converts each detected board cell into a fixed-size RGB patch.
 *
 * A small configurable inner margin excludes grid lines and coordinate
 * borders. Bilinear sampling makes the tensor independent of the source
 * board's pixel dimensions. Output order is rank-major, file-minor.
 */
class SquareImageTensorExtractor(
    private val outputWidth: Int = 32,
    private val outputHeight: Int = 32,
    private val innerMargin: Double = 0.06
) {
    init {
        require(outputWidth > 0 && outputHeight > 0)
        require(innerMargin in 0.0..0.25)
    }

    fun extract(grid: RgbGrid, region: BoardRegion): List<SquareImageTensor>? {
        val boardLeft = region.left * grid.columns
        val boardTop = region.top * grid.rows
        val boardWidth = (region.right - region.left) * grid.columns
        val boardHeight = (region.bottom - region.top) * grid.rows
        if (boardWidth / 8.0 < 2.0 || boardHeight / 8.0 < 2.0) return null

        val tensors = ArrayList<SquareImageTensor>(64)
        for (rank in 0..7) {
            for (file in 0..7) {
                val squareLeft = boardLeft + file * boardWidth / 8.0
                val squareTop = boardTop + rank * boardHeight / 8.0
                val squareWidth = boardWidth / 8.0
                val squareHeight = boardHeight / 8.0
                val sampleLeft = squareLeft + innerMargin * squareWidth
                val sampleTop = squareTop + innerMargin * squareHeight
                val sampleWidth = squareWidth * (1.0 - 2.0 * innerMargin)
                val sampleHeight = squareHeight * (1.0 - 2.0 * innerMargin)
                val values = FloatArray(outputWidth * outputHeight * 3)

                for (y in 0 until outputHeight) {
                    val sourceY = sampleTop +
                        (y + 0.5) * sampleHeight / outputHeight - 0.5
                    for (x in 0 until outputWidth) {
                        val sourceX = sampleLeft +
                            (x + 0.5) * sampleWidth / outputWidth - 0.5
                        val color = sampleBilinear(grid, sourceX, sourceY)
                        val offset = (y * outputWidth + x) * 3
                        values[offset] = color.red / 255.0f
                        values[offset + 1] = color.green / 255.0f
                        values[offset + 2] = color.blue / 255.0f
                    }
                }
                tensors += SquareImageTensor(file, rank, outputWidth, outputHeight, values)
            }
        }
        return tensors
    }

    private fun sampleBilinear(grid: RgbGrid, x: Double, y: Double): SquareColor {
        val safeX = x.coerceIn(0.0, (grid.columns - 1).toDouble())
        val safeY = y.coerceIn(0.0, (grid.rows - 1).toDouble())
        val x0 = safeX.toInt()
        val y0 = safeY.toInt()
        val x1 = (x0 + 1).coerceAtMost(grid.columns - 1)
        val y1 = (y0 + 1).coerceAtMost(grid.rows - 1)
        val fx = safeX - x0
        val fy = safeY - y0

        fun interpolate(channel: (SquareColor) -> Int): Int {
            val topLeft = channel(grid.color(x0, y0))
            val topRight = channel(grid.color(x1, y0))
            val bottomLeft = channel(grid.color(x0, y1))
            val bottomRight = channel(grid.color(x1, y1))
            val top = topLeft * (1.0 - fx) + topRight * fx
            val bottom = bottomLeft * (1.0 - fx) + bottomRight * fx
            return (top * (1.0 - fy) + bottom * fy).toInt().coerceIn(0, 255)
        }

        return SquareColor(
            interpolate { it.red },
            interpolate { it.green },
            interpolate { it.blue }
        )
    }
}
