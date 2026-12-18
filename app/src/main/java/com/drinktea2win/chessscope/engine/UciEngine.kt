package com.drinktea2win.chessscope.engine

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Small asynchronous UCI process adapter.
 *
 * The caller supplies the path to a compatible Stockfish executable.
 * Packaging/building that native executable is a separate project step.
 *
 * Listener callbacks are delivered on the engine reader thread. Post them to
 * the Android main thread before changing Views.
 */
class UciEngine(
    private val executablePath: String,
    private val listener: Listener
) : Closeable {

    interface Listener {
        fun onStarted() {}
        fun onReady() {}
        fun onAnalysis(analysis: EngineAnalysis) {}
        fun onBestMove(bestMove: EngineBestMove) {}
        fun onInfo(message: String) {}
        fun onError(error: String) {}
        fun onClosed() {}
    }

    private val writerLock = Any()
    private val executor = Executors.newSingleThreadExecutor()
    private val closed = AtomicBoolean(false)

    @Volatile private var process: Process? = null
    @Volatile private var writer: BufferedWriter? = null
    @Volatile private var searching = false
    @Volatile private var pendingSearch: SearchRequest? = null
    @Volatile private var activeRequestId: Long = 0L

    private data class SearchRequest(val commands: List<String>, val requestId: Long)

    /** Starts Stockfish and performs the UCI handshake asynchronously. */
    fun start() {
        check(process == null) { "Engine has already been started" }
        executor.execute {
            try {
                val startedProcess = ProcessBuilder(executablePath)
                    .redirectErrorStream(true)
                    .start()
                process = startedProcess
                writer = BufferedWriter(OutputStreamWriter(startedProcess.outputStream))
                listener.onStarted()

                send("uci")
                val reader = BufferedReader(InputStreamReader(startedProcess.inputStream))
                while (!closed.get()) {
                    val line = reader.readLine() ?: break
                    handleLine(line)
                }
                if (!closed.get()) {
                    listener.onError("Stockfish process ended unexpectedly")
                }
            } catch (error: Exception) {
                if (!closed.get()) listener.onError(error.message ?: "Unable to start engine")
            } finally {
                closeProcess()
            }
        }
    }

    /** Applies engine options. Call after receiving the UCI ready handshake. */
    fun configure(config: EngineConfig) {
        send("setoption name Threads value ${config.threads}")
        send("setoption name Hash value ${config.hashMegabytes}")
        send("setoption name MultiPV value ${config.multiPv}")
        send("isready")
    }

    /** Signals that the board position has changed and starts a fresh search. */
    fun analyzeFen(fen: String, depth: Int, requestId: Long = 0L) {
        require(fen.isNotBlank()) { "FEN must not be blank" }
        require(depth in 1..40) { "Depth must be between 1 and 40" }

        scheduleSearch(SearchRequest(listOf("position fen $fen", "go depth $depth"), requestId))
    }

    /** Starts a search with a time limit in milliseconds. */
    fun analyzeFenForTime(fen: String, moveTimeMs: Int, requestId: Long = 0L) {
        require(fen.isNotBlank()) { "FEN must not be blank" }
        require(moveTimeMs in 50..120000) { "Move time must be between 50 and 120000 ms" }

        scheduleSearch(SearchRequest(listOf("position fen $fen", "go movetime $moveTimeMs"), requestId))
    }

    /** Stops the current search without terminating the Stockfish process. */
    fun stop() {
        pendingSearch = null
        if (searching) send("stop")
    }

    /**
     * UCI requires the current search to finish after "stop" and emit bestmove
     * before a new position/search is started. Queue the replacement search
     * instead of sending "position" while the previous search is still active.
     */
    private fun scheduleSearch(request: SearchRequest) {
        if (searching) {
            pendingSearch = request
            send("stop")
        } else {
            launchSearch(request)
        }
    }

    private fun launchSearch(request: SearchRequest) {
        // Mark the search active before writing commands; a very fast engine
        // may emit bestmove immediately on another thread.
        searching = true
        activeRequestId = request.requestId
        request.commands.forEach(::send)
    }

    private fun send(command: String) {
        synchronized(writerLock) {
            val output = writer ?: return
            try {
                output.write(command)
                output.newLine()
                output.flush()
            } catch (error: Exception) {
                if (!closed.get()) listener.onError("UCI write failed: ${error.message}")
            }
        }
    }

    private fun handleLine(line: String) {
        when {
            line == "uciok" -> send("isready")
            line == "readyok" -> listener.onReady()
            line.startsWith("info ") -> parseInfo(line)?.let { listener.onAnalysis(it.copy(requestId = activeRequestId)) }
            line.startsWith("bestmove ") -> {
                searching = false
                val parts = line.split(Regex("\\s+"))
                val move = parts.getOrNull(1) ?: return
                val ponder = if (parts.getOrNull(2) == "ponder") parts.getOrNull(3) else null
                listener.onBestMove(EngineBestMove(move, ponder, activeRequestId))
                val queued = pendingSearch
                pendingSearch = null
                if (queued != null && !closed.get()) launchSearch(queued)
            }
            line.startsWith("id ") || line.startsWith("option ") -> listener.onInfo(line)
        }
    }

    private fun parseInfo(line: String): EngineAnalysis? {
        val tokens = line.split(Regex("\\s+"))
        val depth = tokens.indexOf("depth").takeIf { it >= 0 }
            ?.let { tokens.getOrNull(it + 1)?.toIntOrNull() }
        val multiPv = tokens.indexOf(" multipv").takeIf { it >= 0 }
            ?.let { tokens.getOrNull(it + 1)?.toIntOrNull() } ?: 1
        val scoreIndex = tokens.indexOf("score")
        var cp: Int? = null
        var mate: Int? = null

        if (scoreIndex >= 0) {
            when (tokens.getOrNull(scoreIndex + 1)) {
                "cp" -> cp = tokens.getOrNull(scoreIndex + 2)?.toIntOrNull()
                "mate" -> mate = tokens.getOrNull(scoreIndex + 2)?.toIntOrNull()
            }
        }

        val pvIndex = tokens.indexOf("pv")
        val pv = if (pvIndex >= 0) tokens.drop(pvIndex + 1) else emptyList()
        if (depth == null && cp == null && mate == null && pv.isEmpty()) return null

        return EngineAnalysis(depth, cp, mate, pv, activeRequestId, multiPv)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(writerLock) {
            try {
                writer?.write("quit")
                writer?.newLine()
                writer?.flush()
            } catch (_: Exception) {
                // The process may already have exited.
            }
        }
        process?.destroy()
        executor.shutdownNow()
    }

    private fun closeProcess() {
        process?.destroy()
        process = null
        writer = null
        listener.onClosed()
    }
}
