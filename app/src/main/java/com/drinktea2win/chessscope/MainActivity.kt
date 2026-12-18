package com.drinktea2win.chessscope

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.net.Uri
import android.provider.Settings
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
import com.drinktea2win.chessscope.chess.PvReplay
import com.drinktea2win.chessscope.engine.AnalysisMode
import com.drinktea2win.chessscope.engine.AnalysisPlanner
import com.drinktea2win.chessscope.engine.EngineAnalysis
import com.drinktea2win.chessscope.engine.EngineBestMove
import com.drinktea2win.chessscope.engine.EngineConfig
import com.drinktea2win.chessscope.engine.SearchStage
import com.drinktea2win.chessscope.engine.StockfishInstaller
import com.drinktea2win.chessscope.engine.UciEngine
import com.drinktea2win.chessscope.ui.ChessBoardView
import com.drinktea2win.chessscope.overlay.OverlayPanelService
import com.drinktea2win.chessscope.capture.ScreenCaptureService

class MainActivity : Activity() {
    private var engine: UciEngine? = null
    private var engineReady = false
    private var engineConfigured = false
    private var selectedMode = AnalysisMode.FAST
    private var remainingStages: MutableList<SearchStage> = mutableListOf()
    private var analysisRequestId = 0L
    private var analyzedFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    private var selectedThreads = 1
    private var selectedHashMb = 64
    private var selectedMultiPv = 3
    private val currentVariations = sortedMapOf<Int, EngineAnalysis>()
    private var selectedPv = 1
    private var pvSteps = emptyList<PvReplay.Step>()
    private var pvIndex = 0
    private lateinit var pvStatus: TextView
    private lateinit var previousPvButton: Button
    private lateinit var nextPvButton: Button
    private lateinit var pvLineButton: Button
    private lateinit var settingsButtons: List<Button>

    private lateinit var boardView: ChessBoardView
    private lateinit var fenInput: EditText
    private lateinit var engineStatus: TextView
    private lateinit var analysisOutput: TextView
    private lateinit var analyzeButton: Button
    private lateinit var startButton: Button
    private lateinit var modeButtons: List<Button>

    companion object {
        private const val REQUEST_OVERLAY_PERMISSION = 4102
        private const val REQUEST_SCREEN_CAPTURE = 4103
    }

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

        val overlayButton = Button(this).apply {
            text = "Открыть плавающую панель"
            setOnClickListener { openOverlayPanel() }
        }
        root.addView(overlayButton, matchWrap())

        val captureButton = Button(this).apply {
            text = "Начать захват экрана"
            setOnClickListener { requestScreenCapture() }
        }
        root.addView(captureButton, matchWrap())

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

        val settingsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val threadsButton = Button(this).apply {
            textSize = 10f
            setOnClickListener {
                selectedThreads = when (selectedThreads) { 1 -> 2; 2 -> 4; else -> 1 }
                refreshSettingsButtons()
            }
        }
        val hashButton = Button(this).apply {
            textSize = 10f
            setOnClickListener {
                selectedHashMb = when (selectedHashMb) { 64 -> 128; 128 -> 256; 256 -> 512; else -> 64 }
                refreshSettingsButtons()
            }
        }
        val multiPvButton = Button(this).apply {
            textSize = 10f
            setOnClickListener {
                selectedMultiPv = when (selectedMultiPv) { 1 -> 2; 2 -> 3; 3 -> 5; 5 -> 10; else -> 1 }
                refreshSettingsButtons()
            }
        }
        settingsButtons = listOf(threadsButton, hashButton, multiPvButton)
        settingsRow.addView(threadsButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        settingsRow.addView(hashButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        settingsRow.addView(multiPvButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(label("Настройки движка (до подключения)"), matchWrap())
        root.addView(settingsRow, matchWrap())
        refreshSettingsButtons()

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

        root.addView(label("Просмотр продолжения"), matchWrap())
        pvStatus = TextView(this).apply {
            text = "После анализа здесь появится последовательность ходов."
            textSize = 14f
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        root.addView(pvStatus, matchWrap())
        val pvControls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        previousPvButton = Button(this).apply {
            text = "← Назад"
            isEnabled = false
            setOnClickListener { showPvStep(pvIndex - 1) }
        }
        pvLineButton = Button(this).apply {
            text = "Вариант: 1"
            isEnabled = false
            setOnClickListener {
                val available = currentVariations.keys.toList()
                if (available.isNotEmpty()) {
                    val currentPosition = available.indexOf(selectedPv).coerceAtLeast(-1)
                    selectedPv = available[(currentPosition + 1) % available.size]
                    pvIndex = 0
                    renderPvReplay()
                }
            }
        }
        nextPvButton = Button(this).apply {
            text = "Вперёд →"
            isEnabled = false
            setOnClickListener { showPvStep(pvIndex + 1) }
        }
        pvControls.addView(previousPvButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        pvControls.addView(pvLineButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        pvControls.addView(nextPvButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(pvControls, matchWrap())

        setContentView(scroll)
        boardView.setFen(startFen)
    }

    private fun openOverlayPanel() {
        if (Settings.canDrawOverlays(this)) {
            startService(Intent(this, OverlayPanelService::class.java))
            return
        }

        val permissionIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivityForResult(permissionIntent, REQUEST_OVERLAY_PERMISSION)
    }

    private fun requestScreenCapture() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE)
    }

    private fun startScreenCapture(resultCode: Int, resultData: Intent) {
        val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, resultData)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    @Deprecated("System permission screens return through the activity result.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SCREEN_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                startScreenCapture(resultCode, data)
                Toast.makeText(this, "Захват экрана включён", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Захват экрана отменён", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (requestCode == REQUEST_OVERLAY_PERMISSION) {
            if (Settings.canDrawOverlays(this)) {
                startService(Intent(this, OverlayPanelService::class.java))
            } else {
                Toast.makeText(
                    this,
                    "Разрешение на отображение поверх окон не выдано",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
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
                                threads = selectedThreads.coerceAtMost(Runtime.getRuntime().availableProcessors().coerceAtLeast(1)),
                                hashMegabytes = selectedHashMb,
                                multiPv = selectedMultiPv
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
                    if (analysis.requestId == analysisRequestId) {
                        currentVariations[analysis.multiPv] = analysis
                        renderVariations(analyzedFen)
                    }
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
                        refreshSettingsButtons()
                    }
                }
            })
            engine?.start()
            refreshSettingsButtons()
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
        currentVariations.clear()
        selectedPv = 1
        pvSteps = emptyList()
        pvIndex = 0
        pvStatus.text = "Анализ выполняется…"
        previousPvButton.isEnabled = false
        nextPvButton.isEnabled = false
        pvLineButton.isEnabled = false
        analysisOutput.text = "Анализ выполняется…"
        engine?.analyzeFenForTime(fen, first.timeLimitMs, analysisRequestId)
    }

    private fun renderVariations(fen: String) {
        if (currentVariations.isEmpty()) return
        val lines = currentVariations.values
            .take(selectedMultiPv)
            .map { info ->
                val whitePerspective = fen.split(" ").getOrNull(1) != "b"
                val score = when {
                    info.mateIn != null -> {
                        val mate = if (whitePerspective) info.mateIn else -info.mateIn
                        "M${if (mate > 0) "+" else ""}$mate"
                    }
                    info.scoreCentipawns != null -> {
                        val cp = if (whitePerspective) info.scoreCentipawns else -info.scoreCentipawns
                        val pawns = cp / 100.0
                        "${if (pawns > 0) "+" else ""}${"%.2f".format(pawns)}"
                    }
                    else -> "—"
                }
                val moves = info.principalVariation.take(12).joinToString(" ")
                val depth = info.depth?.toString() ?: "?"
                "${info.multiPv}. $score | глубина $depth\n$moves"
            }
        analysisOutput.text = lines.joinToString("\n\n")
        if (selectedPv !in currentVariations) selectedPv = currentVariations.firstKey()
        pvLineButton.text = "Вариант: $selectedPv"
        pvLineButton.isEnabled = currentVariations.size > 1
        val selected = currentVariations[selectedPv]
        if (selected != null) {
            val rebuilt = PvReplay.replay(fen, selected.principalVariation)
            if (rebuilt.isNotEmpty()) {
                pvSteps = rebuilt
                pvIndex = pvIndex.coerceIn(0, pvSteps.lastIndex)
                renderPvReplay()
            }
        }
    }

    private fun showPvStep(index: Int) {
        if (pvSteps.isEmpty()) return
        pvIndex = index.coerceIn(0, pvSteps.lastIndex)
        renderPvReplay()
    }

    private fun renderPvReplay() {
        if (pvSteps.isEmpty()) return
        val step = pvSteps[pvIndex]
        boardView.setFen(step.fen)
        val moveNumber = (analyzedFen.split(" ").getOrNull(5)?.toIntOrNull() ?: 1) + ((pvIndex - 1).coerceAtLeast(0) / 2)
        val side = if (pvIndex % 2 == 1) "Белые" else "Чёрные"
        val moveText = step.move?.let { "Последний ход: $side $it" } ?: "Начальная позиция"
        pvStatus.text = "$moveText\nПозиция $pvIndex из ${pvSteps.lastIndex} | номер хода $moveNumber"
        previousPvButton.isEnabled = pvIndex > 0
        nextPvButton.isEnabled = pvIndex < pvSteps.lastIndex
        pvLineButton.text = "Вариант: $selectedPv"
        pvLineButton.isEnabled = currentVariations.size > 1
    }

    private fun updateBoardFromInput() {
        when (val result = FenValidator.validate(fenInput.text.toString())) {
            is FenValidator.Result.Valid -> {
                fenInput.setText(result.normalizedFen)
                boardView.setFen(result.normalizedFen)
                pvSteps = emptyList()
                pvStatus.text = "Позиция изменена. Запустите анализ для просмотра продолжения."
                previousPvButton.isEnabled = false
                nextPvButton.isEnabled = false
                pvLineButton.isEnabled = false
            }
            is FenValidator.Result.Invalid ->
                Toast.makeText(this, result.reason, Toast.LENGTH_LONG).show()
        }
    }

    private fun refreshSettingsButtons() {
        settingsButtons[0].text = "Потоки: $selectedThreads"
        settingsButtons[1].text = "Hash: $selectedHashMb MB"
        settingsButtons[2].text = "Вариантов: $selectedMultiPv"
        settingsButtons.forEach { it.isEnabled = engine == null }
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
