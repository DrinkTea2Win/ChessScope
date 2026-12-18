package com.drinktea2win.chessscope.overlay

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.drinktea2win.chessscope.capture.ScreenCaptureService

/**
 * A visible, user-started overlay shell.
 * It does not capture the screen or read content from other apps.
 */
class OverlayPanelService : Service() {
    private var windowManager: WindowManager? = null
    private var panel: View? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPanel()
            return START_NOT_STICKY
        }
        if (panel == null) showPanel()
        return START_NOT_STICKY
    }

    private fun showPanel() {
        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = manager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(0xEE20242B.toInt())
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "ChessScope"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = Typeface.DEFAULT_BOLD
        }
        val close = Button(this).apply {
            text = "×"
            textSize = 18f
            setOnClickListener { stopPanel() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(close, LinearLayout.LayoutParams(dp(48), dp(44)))
        container.addView(header)

        val message = TextView(this).apply {
            text = "Панель активна. Захват запускается отдельно после системного подтверждения Android."
            textSize = 13f
            setTextColor(0xFFE4E8EF.toInt())
            setPadding(0, dp(4), 0, dp(4))
        }
        container.addView(message)

        val stopCapture = Button(this).apply {
            text = "Остановить захват экрана"
            setOnClickListener {
                stopService(
                    Intent(this@OverlayPanelService, ScreenCaptureService::class.java)
                        .setAction(ScreenCaptureService.ACTION_STOP)
                )
            }
        }
        container.addView(stopCapture)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(140)
        }

        panel = container
        attachDragGesture(header, params, manager)
        manager.addView(container, params)
    }

    private fun attachDragGesture(
        handle: View,
        params: WindowManager.LayoutParams,
        manager: WindowManager
    ) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f

        handle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    panel?.let { manager.updateViewLayout(it, params) }
                    true
                }
                else -> false
            }
        }
    }

    private fun stopPanel() {
        panel?.let { view -> runCatching { windowManager?.removeView(view) } }
        panel = null
        stopSelf()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        panel?.let { view -> runCatching { windowManager?.removeView(view) } }
        panel = null
        windowManager = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.drinktea2win.chessscope.overlay.STOP"
    }
}
