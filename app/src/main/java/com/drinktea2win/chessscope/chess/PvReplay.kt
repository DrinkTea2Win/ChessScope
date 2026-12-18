package com.drinktea2win.chessscope.chess

/**
 * Replays UCI moves returned by Stockfish.
 *
 * This is a position replayer, not a legal-move validator. Its input must be a
 * PV produced for the supplied root FEN by the chess engine.
 */
object PvReplay {
    data class Step(val fen: String, val move: String?)

    fun replay(rootFen: String, moves: List<String>): List<Step> {
        val fields = rootFen.trim().split(Regex("\\s+"))
        require(fields.size == 6) { "FEN must contain six fields" }
        val board = Array(8) { CharArray(8) { '.' } }
        val ranks = fields[0].split("/")
        require(ranks.size == 8) { "Invalid FEN board" }
        ranks.forEachIndexed { row, rank ->
            var file = 0
            rank.forEach { symbol ->
                if (symbol in '1'..'8') {
                    file += symbol.digitToInt()
                } else {
                    require(symbol in "pnbrqkPNBRQK" && file < 8) { "Invalid FEN piece placement" }
                    board[row][file++] = symbol
                }
            }
            require(file == 8) { "Invalid FEN rank" }
        }

        var side = fields[1]
        var castling = fields[2]
        var enPassant = fields[3]
        var halfmove = fields[4].toIntOrNull() ?: 0
        var fullmove = fields[5].toIntOrNull() ?: 1
        val result = mutableListOf(Step(rootFen.trim(), null))

        for (move in moves) {
            if (move.length !in 4..5) break
            val fromFile = move[0] - 'a'
            val fromRank = 8 - move[1].digitToIntOrNull()!!
            val toFile = move[2] - 'a'
            val toRank = 8 - move[3].digitToIntOrNull()!!
            if (fromFile !in 0..7 || toFile !in 0..7 || fromRank !in 0..7 || toRank !in 0..7) break

            val piece = board[fromRank][fromFile]
            if (piece == '.') break
            val captured = board[toRank][toFile]
            val isPawn = piece.lowercaseChar() == 'p'
            val isEnPassant = isPawn && fromFile != toFile && captured == '.' &&
                enPassant == "${('a'.code + toFile).toChar()}${8 - toRank}"
            board[fromRank][fromFile] = '.'
            if (isEnPassant) board[if (piece.isUpperCase()) toRank + 1 else toRank - 1][toFile] = '.'

            // UCI castling is represented as a king move; move the rook too.
            if (piece == 'K' && fromRank == 7 && fromFile == 4 && toRank == 7 && toFile == 6) {
                board[7][7] = '.'; board[7][5] = 'R'
            } else if (piece == 'K' && fromRank == 7 && fromFile == 4 && toRank == 7 && toFile == 2) {
                board[7][0] = '.'; board[7][3] = 'R'
            } else if (piece == 'k' && fromRank == 0 && fromFile == 4 && toRank == 0 && toFile == 6) {
                board[0][7] = '.'; board[0][5] = 'r'
            } else if (piece == 'k' && fromRank == 0 && fromFile == 4 && toRank == 0 && toFile == 2) {
                board[0][0] = '.'; board[0][3] = 'r'
            }

            val placedPiece = if (move.length == 5) {
                val promoted = move[4].lowercaseChar()
                if (promoted !in "qrbn") break
                if (piece.isUpperCase()) promoted.uppercaseChar() else promoted
            } else piece
            board[toRank][toFile] = placedPiece

            if (piece == 'K') castling = castling.replace("K", "").replace("Q", "")
            if (piece == 'k') castling = castling.replace("k", "").replace("q", "")
            if (piece == 'R' && fromRank == 7 && fromFile == 0 || captured == 'R' && toRank == 7 && toFile == 0) castling = castling.replace("Q", "")
            if (piece == 'R' && fromRank == 7 && fromFile == 7 || captured == 'R' && toRank == 7 && toFile == 7) castling = castling.replace("K", "")
            if (piece == 'r' && fromRank == 0 && fromFile == 0 || captured == 'r' && toRank == 0 && toFile == 0) castling = castling.replace("q", "")
            if (piece == 'r' && fromRank == 0 && fromFile == 7 || captured == 'r' && toRank == 0 && toFile == 7) castling = castling.replace("k", "")
            if (castling.isEmpty()) castling = "-"

            enPassant = if (isPawn && kotlin.math.abs(toRank - fromRank) == 2) {
                "${('a'.code + fromFile).toChar()}${8 - (fromRank + toRank) / 2}"
            } else "-"
            halfmove = if (isPawn || captured != '.' || isEnPassant) 0 else halfmove + 1
            if (side == "b") fullmove++
            side = if (side == "w") "b" else "w"

            val placement = board.joinToString("/") { rank ->
                buildString {
                    var empty = 0
                    rank.forEach { square ->
                        if (square == '.') empty++ else {
                            if (empty > 0) append(empty)
                            empty = 0
                            append(square)
                        }
                    }
                    if (empty > 0) append(empty)
                }
            }
            result += Step("$placement $side $castling $enPassant $halfmove $fullmove", move)
        }
        return result
    }
}
