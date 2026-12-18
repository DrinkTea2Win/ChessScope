package com.drinktea2win.chessscope.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import com.drinktea2win.chessscope.chess.FenValidator

class ChessBoardView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private val glyphs = mapOf(
        'K' to "♔", 'Q' to "♕", 'R' to "♖", 'B' to "♗", 'N' to "♘", 'P' to "♙",
        'k' to "♚", 'q' to "♛", 'r' to "♜", 'b' to "♝", 'n' to "♞", 'p' to "♟"
    )

    fun setFen(value: String) {
        val result = FenValidator.validate(value)
        if (result is FenValidator.Result.Valid) {
            fen = result.normalizedFen
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        val left = (width - size) / 2f
        val top = (height - size) / 2f
        val cell = size / 8f
        val ranks = fen.substringBefore(' ').split("/")
        paint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)

        for (row in 0..7) {
            var column = 0
            for (symbol in ranks[row]) {
                val count = if (symbol in '1'..'8') symbol.digitToInt() else 1
                repeat(count) {
                    val x = left + column * cell
                    val y = top + row * cell
                    paint.color = if ((row + column) % 2 == 0) {
                        0xFFE8DCC5.toInt()
                    } else {
                        0xFF78936A.toInt()
                    }
                    canvas.drawRect(x, y, x + cell, y + cell, paint)

                    if (symbol !in '1'..'8') {
                        paint.color = if (symbol.isUpperCase()) {
                            0xFFFAFAFA.toInt()
                        } else {
                            0xFF202020.toInt()
                        }
                        paint.textAlign = Paint.Align.CENTER
                        paint.textSize = cell * 0.76f
                        canvas.drawText(
                            glyphs[symbol] ?: "",
                            x + cell / 2f,
                            y + cell * 0.78f,
                            paint
                        )
                    }
                    column++
                }
            }
        }
    }
}
