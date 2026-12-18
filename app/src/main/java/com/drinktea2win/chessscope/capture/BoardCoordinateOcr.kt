package com.drinktea2win.chessscope.capture

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Runs on-device text recognition and extracts coordinate-like labels around
 * the detected board. The caller owns the Bitmap and may recycle it after
 * the returned task completes.
 */
class BoardCoordinateOcr {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun recognize(
        bitmap: Bitmap,
        boardRegion: BoardRegion,
        edgeBandFraction: Double = 0.12
    ): Task<List<BoardCoordinateLabel>> {
        require(edgeBandFraction in 0.01..0.5)
        val image = InputImage.fromBitmap(bitmap, 0)
        return recognizer.process(image).continueWith { task ->
            if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Text recognition failed")
            extractLabels(task.result, bitmap.width, bitmap.height, boardRegion, edgeBandFraction)
        }
    }

    fun close() {
        recognizer.close()
    }

    internal fun extractLabels(
        result: Text,
        imageWidth: Int,
        imageHeight: Int,
        boardRegion: BoardRegion,
        edgeBandFraction: Double = 0.12
    ): List<BoardCoordinateLabel> {
        if (imageWidth <= 0 || imageHeight <= 0) return emptyList()
        val left = boardRegion.left * imageWidth
        val top = boardRegion.top * imageHeight
        val right = boardRegion.right * imageWidth
        val bottom = boardRegion.bottom * imageHeight
        val bandX = (right - left) * edgeBandFraction
        val bandY = (bottom - top) * edgeBandFraction
        val output = mutableListOf<BoardCoordinateLabel>()

        for (block in result.textBlocks) {
            for (line in block.lines) {
                val bounds = line.boundingBox ?: continue
                val token = line.text.trim()
                val centerX = (bounds.left + bounds.right) / 2.0
                val centerY = (bounds.top + bounds.bottom) / 2.0

                val rank = token.toIntOrNull()?.takeIf { it in 1..8 }
                val file = token.lowercase().singleOrNull()?.takeIf { it in 'a'..'h' }
                when {
                    rank != null && centerX in (left - bandX)..(left + bandX) ->
                        output += BoardCoordinateLabel(rank.toString(), BoardLabelEdge.LEFT,
                            ((centerY - top) / (bottom - top)).coerceIn(0.0, 1.0))
                    rank != null && centerX in (right - bandX)..(right + bandX) ->
                        output += BoardCoordinateLabel(rank.toString(), BoardLabelEdge.RIGHT,
                            ((centerY - top) / (bottom - top)).coerceIn(0.0, 1.0))
                    file != null && centerY in (top - bandY)..(top + bandY) ->
                        output += BoardCoordinateLabel(file.toString(), BoardLabelEdge.TOP,
                            ((centerX - left) / (right - left)).coerceIn(0.0, 1.0))
                    file != null && centerY in (bottom - bandY)..(bottom + bandY) ->
                        output += BoardCoordinateLabel(file.toString(), BoardLabelEdge.BOTTOM,
                            ((centerX - left) / (right - left)).coerceIn(0.0, 1.0))
                }
            }
        }
        return output
    }
}
