package com.drinktea2win.chessscope.chess

/**
 * Validates the six-field Forsyth-Edwards Notation (FEN) structure.
 *
 * This checks syntax and basic board consistency. It is not a full chess
 * legality checker; position legality is ultimately handled by the engine.
 */
object FenValidator {
    private const val PIECES = "pnbrqkPNBRQK"

    fun validate(fen: String): Result {
        val fields = fen.trim().split(Regex("\\s+"))
        if (fields.size != 6) return Result.Invalid("FEN must contain exactly six fields")

        val boardResult = validateBoard(fields[0])
        if (boardResult != null) return Result.Invalid(boardResult)

        if (fields[1] !in setOf("w", "b")) {
            return Result.Invalid("Side to move must be 'w' or 'b'")
        }

        if (fields[2] != "-" &&
            (fields[2].any { it !in "KQkq" } || fields[2].toSet().size != fields[2].length)
        ) {
            return Result.Invalid("Invalid castling-rights field")
        }

        if (fields[3] != "-" && !isValidEnPassant(fields[3])) {
            return Result.Invalid("Invalid en-passant square")
        }

        val halfmove = fields[4].toIntOrNull()
        if (halfmove == null || halfmove < 0) {
            return Result.Invalid("Halfmove clock must be a non-negative integer")
        }

        val fullmove = fields[5].toIntOrNull()
        if (fullmove == null || fullmove < 1) {
            return Result.Invalid("Fullmove number must be a positive integer")
        }

        return Result.Valid(fields.joinToString(" "))
    }

    private fun validateBoard(board: String): String? {
        val ranks = board.split("/")
        if (ranks.size != 8) return "Board layout must contain eight ranks"

        var whiteKings = 0
        var blackKings = 0

        for ((rankIndex, rank) in ranks.withIndex()) {
            var files = 0
            for (symbol in rank) {
                when {
                    symbol in '1'..'8' -> files += symbol.digitToInt()
                    symbol in PIECES -> {
                        files++
                        if (symbol == 'K') whiteKings++
                        if (symbol == 'k') blackKings++
                        if ((rankIndex == 0 || rankIndex == 7) && symbol.lowercaseChar() == 'p') {
                            return "Pawns cannot be on the first or eighth rank"
                        }
                    }
                    else -> return "Invalid board symbol: $symbol"
                }
            }
            if (files != 8) return "Each rank must describe exactly eight squares"
        }

        if (whiteKings != 1 || blackKings != 1) {
            return "Position must contain exactly one king of each color"
        }
        return null
    }

    private fun isValidEnPassant(square: String): Boolean {
        if (square.length != 2 || square[0] !in 'a'..'h') return false
        return square[1] == '3' || square[1] == '6'
    }

    sealed interface Result {
        data class Valid(val normalizedFen: String) : Result
        data class Invalid(val reason: String) : Result
    }
}
