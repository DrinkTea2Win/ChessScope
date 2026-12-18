package com.drinktea2win.chessscope

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.drinktea2win.chessscope.chess.FenValidator
import com.drinktea2win.chessscope.engine.AnalysisMode
import com.drinktea2win.chessscope.engine.AnalysisPlanner
import com.drinktea2win.chessscope.engine.EngineAnalysis
import com.drinktea2win.chessscope.engine.EngineBestMove
import com.drinktea2win.chessscope.engine.EngineConfig
import com.drinktea2win.chessscope.engine.SearchStage
import com.drinktea2win.chessscope.engine.StockfishInstaller
import com.drinktea2win.chessscope.engine.UciEngine
import com.drinktea2win.chessscope.ui.ChessBoardView

class MainActivity : Activity() {
    private var engine: UciEngine? = null
    private var engineReady = false
    private var engineConfigured = false
    private var selectedMode = AnalysisMode.FAST
    private var remainingStages: MutableList<SearchStage> = mutableListOf()
    private var analysisRequestId = 0L
    private var analyzedFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private lateinit var boardView: ChessBoardView
    private lateinit var fenInput: EditText
    private lateinit var engineStatus: TextView
    private lateinit var analysisOutput: TextView
    private lateinit var analyzeButton: Button
    private lateinit var startButton: Button
    private lateinit var modeButtons: List<Button>

    private val startFen =
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(20))
        }
        val scroll = ScrollView(this).apply {
            addView(root)
        }

        val title = TextView(this).apply {
            text = "ChessScope"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(title, matchWrap())

        engineStatus = TextView(this).apply {
            text = "Stockfish: не подключён"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        root.addView(engineStatus, matchWrap())

        startButton = Button(this).apply {
            text = "Подключить Stockfish"
            setOnClickListener { startEngine() }
        }
        root.addView(startButton, matchWrap())

        boardView = ChessBoardView(this)
        root.addView(boardView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(320)
        ).apply { topMargin = dp(12) })

        val fenLabel = label("FEN позиции")
        root.addView(fenLabel, matchWrap())

        fenInput = EditText(this).apply {
            setText(startFen)
            textSize = 13f
            minLines = 2
            maxLines = 3
            setSelectAllOnFocus(true)
        }
        root.addView(fenInput, matchWrap())

        val updateBoardButton = Button(this).apply {
            text = "Показать позицию на доске"
            setOnClickListener { updateBoardFromInput() }
        }
        root.addView(updateBoardButton, matchWrap())

        root.addView(label("Режим анализа"), matchWrap())
        val modes = listOf(
            "Быстрый" to AnalysisMode.FAST,
            "Быстрый + глубокий" to AnalysisMode.FAST_THEN_DEEP,
            "Глубокий" to AnalysisMode.DEEP
        )
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val buttons = mutableListOf<Button>()
        modes.forEach { (caption, mode) ->
            val button = Button(this).apply {
                text = caption
                textSize = 10f
                setOnClickListener {
                    selectedMode = mode
                    refreshModeButtons()
                }
            }
            buttons.add(button)
            modeRow.addView(button, LinearLayout.LayoutParams(0, dp(52), 1f))
        }
        modeButtons = buttons
        root.addView(modeRow, matchWrap())
        refreshModeButtons()

        analyzeButton = Button(this).apply {
            text = "Анализировать позицию"
            isEnabled = false
            setOnClickListener { runAnalysis() }
        }
        root.addView(analyzeButton, matchWrap())

        analysisOutput = TextView(this).apply {
            text = "Здесь появятся оценка позиции и варианты Stockfish."
            textSize = 15f
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        root.addView(analysisOutput, matchWrap())

        setContentView(scroll)
        boardView.setFen(startFen)
    }

    private fun startEngine() {
        if (engine != null) return
        startButton.isEnabled = false
        engineStatus.text = "Подготовка Stockfish…"

        try {
            val executable = StockfishInstaller(this).install()
            engineConfigured = false
            engineReady = false
            engine = UciEngine(executable.absolutePath, object : UciEngine.Listener {
                override fun onStarted() = runOnUiThread {
                    engineStatus.text = "Stockfish запущен, выполняется настройка…"
                }

                override fun onReady() {
                    if (!engineConfigured) {
                        engineConfigured = true
                        engine?.configure(
                            EngineConfig(
                                threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
                                hashMegabytes = 64,
                                multiPv = 3
                            )
                        )
                    } else {
                        runOnUiThread {
                            engineReady = true
                            engineStatus.text = "Stockfish готов к анализу"
                            analyzeButton.isEnabled = true
                            startButton.text = "Stockfish подключён"
                            startButton.isEnabled = false
                        }
                    }
                }

                override fun onAnalysis(analysis: EngineAnalysis) = runOnUiThread {
                    if (analysis.requestId == analysisRequestId) showAnalysis(analysis, analyzedFen)
                }

                override fun onBestMove(bestMove: EngineBestMove) = runOnUiThread {
                    if (bestMove.requestId != analysisRequestId) return@runOnUiThread
                    analysisOutput.append("\nЛучший ход: ${bestMove.move}")
                    if (remainingStages.isNotEmpty()) {
                        val next = remainingStages.removeAt(0)
                        analysisOutput.append("\nУглубление анализа…")
                        engine?.analyzeFenForTime(analyzedFen, next.timeLimitMs, analysisRequestId)
                    }
                }

                override fun onError(error: String) = runOnUiThread {
                    engineReady = false
                    remainingStages.clear()
                    engineStatus.text = "Ошибка Stockfish: $error"
                    analyzeButton.isEnabled = false
                    analysisOutput.text = "Движок завершился с ошибкой. Можно подключить его повторно."
                }

                override fun onClosed() = runOnUiThread {
                    engineReady = false
                    engine = null
                    engineConfigured = false
                    remainingStages.clear()
                    analyzeButton.isEnabled = false
                    if (!isFinishing) {
                        engineStatus.text = "Stockfish остановлен"
                        startButton.isEnabled = true
                        startButton.text = "Подключить Stockfish"
                    }
                }
            })
            engine?.start()
        } catch (error: Exception) {
            engineStatus.text = error.message ?: "Не удалось подготовить Stockfish"
            startButton.isEnabled = true
        }
    }

    private fun runAnalysis() {
        if (!engineReady) return
        val validation = FenValidator.validate(fenInput.text.toString())
        if (validation !is FenValidator.Result.Valid) {
            val reason = (validation as FenValidator.Result.Invalid).reason
            Toast.makeText(this, reason, Toast.LENGTH_LONG).show()
            return
        }

        val fen = validation.normalizedFen
        analysisRequestId++
        analyzedFen = fen
        fenInput.setText(fen)
        boardView.setFen(fen)
        val lowEnd = Runtime.getRuntime().availableProcessors() <= 4
        val stages = AnalysisPlanner.plan(selectedMode, lowEnd)
        val first = stages.first()
        remainingStages = stages.drop(1).toMutableList()
        analysisOutput.text = "Анализ выполняется…"
        engine?.analyzeFenForTime(fen, first.timeLimitMs, analysisRequestId)
    }

    private fun currentFen(): String {
        val result = FenValidator.validate(fenInput.text.toString())
        return (result as? FenValidator.Result.Valid)?.normalizedFen ?: startFen
    }

    private fun showAnalysis(info: EngineAnalysis, fen: String) {
        // UCI scores are relative to the side to move; display from White's view.
        val whitePerspective = fen.split(" ").getOrNull(1) != "b"
        val score = when {
            info.mateIn != null -> {
                val mate = if (whitePerspective) info.mateIn else -info.mateIn
                "Мат для ${if (mate > 0) "белых" else "чёрных"}: ${kotlin.math.abs(mate)}"
            }
            info.scoreCentipawns != null -> {
                val cp = if (whitePerspective) info.scoreCentipawns else -info.scoreCentipawns
                val pawns = cp / 100.0
                "Оценка (за белых): ${if (pawns > 0) "+" else ""}${"%.2f".format(pawns)}"
            }
            else -> "Оценка: рассчитывается"
        }
        val pv = if (info.principalVariation.isNotEmpty()) {
            "\nВариант: ${info.principalVariation.take(12).joinToString(" ")}"
        } else ""
        val depth = info.depth?.let { "\nГлубина: $it" } ?: ""
        analysisOutput.text = "$score$depth$pv"
    }

    private fun updateBoardFromInput() {
        when (val result = FenValidator.validate(fenInput.text.toString())) {
            is FenValidator.Result.Valid -> {
                fenInput.setText(result.normalizedFen)
                boardView.setFen(result.normalizedFen)
            }
            is FenValidator.Result.Invalid ->
                Toast.makeText(this, result.reason, Toast.LENGTH_LONG).show()
        }
    }

    private fun refreshModeButtons() {
        val selected = when (selectedMode) {
            AnalysisMode.FAST -> 0
            AnalysisMode.FAST_THEN_DEEP -> 1
            AnalysisMode.DEEP -> 2
        }
        modeButtons.forEachIndexed { index, button ->
            button.alpha = if (index == selected) 1f else 0.55f
        }
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(12), 0, dp(4))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        engine?.close()
        engine = null
        super.onDestroy()
    }
}
