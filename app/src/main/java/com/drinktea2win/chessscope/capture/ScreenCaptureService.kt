package com.drinktea2win.chessscope.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager

/**
 * Explicitly user-consented screen capture.
 *
 * Frames are reduced to a small luminance grid for local board localization,
 * then immediately released. No screenshots are saved or uploaded.
 */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var stopping = false
    private val frameSampler = BoardFrameSampler()
    private val boardDetector = BoardRegionDetector()
    private val squareFeatureExtractor = SquareFeatureExtractor()
    private val occupancyEstimator = SquareOccupancyEstimator()
    private val rgbFeatureExtractor = RgbSquareFeatureExtractor()
    private val pieceSideEstimator = PieceSideEstimator()
    private val boardOrientationEstimator = BoardOrientationEstimator()
    private val sideOrientationTracker = BoardOrientationTracker()
    private val ocrOrientationTracker = BoardOrientationTracker()
    private val coordinateOcr = BoardCoordinateOcr()
    private val coordinateLabelEstimator = BoardCoordinateLabelEstimator()
    private var ocrInFlight = false
    private var lastOcrAt = 0L
    private var confirmedOcrOrientation: BoardOrientation? = null
    private val ocrLifecycleLock = Any()
    private var ocrCloseRequested = false
    private var ocrClosed = false
    private val boardChangeTracker = BoardChangeTracker()
    private var lastDetectionAt = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            return START_NOT_STICKY
        }

        if (projection != null) return START_NOT_STICKY

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = intent?.let { readResultData(it) }
        if (resultCode == 0 || resultData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            startCapturePipeline()
        } catch (_: Exception) {
            stopCapture()
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun readResultData(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

    private fun startCapturePipeline() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)

        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi

        workerThread = HandlerThread("ChessScopeCapture").also { it.start() }
        workerHandler = Handler(workerThread!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2).also { reader ->
            reader.setOnImageAvailableListener({ source ->
                val frame = source.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastDetectionAt >= 1_000L) {
                        lastDetectionAt = now
                        val grid = frameSampler.sampleLumaGrid(frame)
                        val detection = grid?.let { boardDetector.detect(it) }
                            ?.takeIf { it.confidence >= MIN_BOARD_CONFIDENCE }
                        val squareFeatures = if (grid != null && detection != null) {
                            squareFeatureExtractor.extract(grid, detection.region)
                        } else {
                            null
                        }
                        val occupancy = squareFeatures?.let { occupancyEstimator.estimate(it) }
                        val rgbGrid = if (detection != null) frameSampler.sampleRgbGrid(frame) else null
                        val rgbFeatures = if (rgbGrid != null && detection != null) {
                            rgbFeatureExtractor.extract(rgbGrid, detection.region)
                        } else {
                            null
                        }
                        val sideHints = if (rgbFeatures != null && occupancy != null) {
                            pieceSideEstimator.estimate(rgbFeatures, occupancy)
                        } else {
                            null
                        }
                        val orientationEstimate = sideHints?.let { boardOrientationEstimator.estimate(it) }
                        val sideOrientation = sideOrientationTracker.update(orientationEstimate)
                        if (detection == null) {
                            sideOrientationTracker.reset()
                            ocrOrientationTracker.reset()
                            confirmedOcrOrientation = null
                        }
                        if (detection != null && !ocrInFlight &&
                            now - lastOcrAt >= OCR_INTERVAL_MS
                        ) {
                            val bitmap = frame.toRgbaBitmap()
                            if (bitmap != null) {
                                val callbackHandler = workerHandler
                                val task = synchronized(ocrLifecycleLock) {
                                    if (ocrCloseRequested || ocrClosed) {
                                        null
                                    } else {
                                        ocrInFlight = true
                                        lastOcrAt = now
                                        runCatching {
                                            coordinateOcr.recognize(bitmap, detection.region)
                                        }.getOrNull()
                                    }
                                }
                                if (task == null) {
                                    bitmap.recycle()
                                    synchronized(ocrLifecycleLock) {
                                        ocrInFlight = false
                                        closeOcrIfIdleLocked()
                                    }
                                } else {
                                    task.addOnCompleteListener { completed ->
                                        val labels = if (completed.isSuccessful) {
                                            runCatching { completed.result }.getOrDefault(emptyList())
                                        } else {
                                            emptyList()
                                        }
                                        val detectedOrientation = coordinateLabelEstimator.estimate(labels)
                                        bitmap.recycle()
                                        val posted = callbackHandler?.post {
                                            synchronized(ocrLifecycleLock) {
                                                ocrInFlight = false
                                                closeOcrIfIdleLocked()
                                            }
                                            if (!stopping) {
                                                val stable = ocrOrientationTracker.update(
                                                    detectedOrientation?.let {
                                                        BoardOrientationEstimate(
                                                            orientation = it,
                                                            confidence = 1.0,
                                                            topWhiteHints = 0,
                                                            bottomWhiteHints = 0,
                                                            topBlackHints = 0,
                                                            bottomBlackHints = 0
                                                        )
                                                    }
                                                )
                                                if (stable != null) confirmedOcrOrientation = stable
                                            }
                                        } ?: false
                                        if (!posted) {
                                            synchronized(ocrLifecycleLock) {
                                                ocrInFlight = false
                                                closeOcrIfIdleLocked()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        val orientation = confirmedOcrOrientation ?: sideOrientation
                        val boardChange = if (rgbFeatures != null) {
                            boardChangeTracker.update(rgbFeatures)
                        } else {
                            boardChangeTracker.reset()
                            null
                        }
                        val message = if (detection != null && occupancy != null && sideHints != null) {
                            val possiblePieces = occupancy.count {
                                it.occupancy == SquareOccupancy.LIKELY_OCCUPIED
                            }
                            val lightHints = sideHints.count { it.candidate == PieceSideCandidate.LIGHT_SIDE }
                            val darkHints = sideHints.count { it.candidate == PieceSideCandidate.DARK_SIDE }
                            val changedSquares = boardChange?.changedSquares?.size ?: 0
                            val orientationLabel = when (orientation) {
                                BoardOrientation.WHITE_AT_TOP -> "белые сверху"
                                BoardOrientation.WHITE_AT_BOTTOM -> "белые снизу"
                                null -> "ориентация не определена"
                            }
                            "Доска %.0f%%; $orientationLabel; занято: $possiblePieces; светл.: $lightHints, тёмн.: $darkHints; изменений: $changedSquares"
                                .format(detection.confidence * 100.0)
                        } else {
                            "Ищу шахматную доску… Кадры обрабатываются локально."
                        }
                        updateCaptureNotification(message)
                    }
                } catch (_: Exception) {
                    // A malformed or transient frame must not terminate capture.
                } finally {
                    frame.close()
                }
            }, workerHandler)
        }

        val activeProjection = projection ?: return
        activeProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopCapture(stopProjection = false)
            }
        }, Handler(mainLooper))

        virtualDisplay = activeProjection.createVirtualDisplay(
            "ChessScopeScreenCapture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            workerHandler
        )
        if (virtualDisplay == null) stopCapture()
    }

    /**
     * Builds a bounded-size bitmap for OCR. Sampling is performed directly from
     * the Image plane so large displays do not require a full-resolution copy.
     * BoardRegion uses normalized coordinates, so it remains valid after scaling.
     */
    private fun android.media.Image.toRgbaBitmap(maxDimension: Int = MAX_OCR_BITMAP_DIMENSION): Bitmap? {
        if (planes.isEmpty() || width <= 0 || height <= 0 || maxDimension <= 0) return null
        val plane = planes[0]
        if (plane.pixelStride < 4 || plane.rowStride <= 0) return null

        val scale = minOf(1.0, maxDimension.toDouble() / maxOf(width, height))
        val targetWidth = (width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (height * scale).toInt().coerceAtLeast(1)
        val pixelCount = targetWidth.toLong() * targetHeight.toLong()
        if (pixelCount <= 0L || pixelCount > MAX_OCR_BITMAP_PIXELS) return null

        val buffer = plane.buffer
        val baseOffset = buffer.position().toLong()
        val limit = buffer.limit().toLong()
        val pixels = IntArray(pixelCount.toInt())

        for (targetY in 0 until targetHeight) {
            val sourceY = (targetY.toLong() * height / targetHeight).toInt()
            for (targetX in 0 until targetWidth) {
                val sourceX = (targetX.toLong() * width / targetWidth).toInt()
                val offset = baseOffset +
                    sourceY.toLong() * plane.rowStride.toLong() +
                    sourceX.toLong() * plane.pixelStride.toLong()
                if (offset < baseOffset || offset + 3L >= limit) return null

                val index = targetY * targetWidth + targetX
                val red = buffer.get(offset.toInt()).toInt() and 0xff
                val green = buffer.get((offset + 1L).toInt()).toInt() and 0xff
                val blue = buffer.get((offset + 2L).toInt()).toInt() and 0xff
                val alpha = buffer.get((offset + 3L).toInt()).toInt() and 0xff
                pixels[index] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }

        return runCatching {
            Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888).also {
                it.setPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
            }
        }.getOrNull()
    }

    private fun closeOcrIfIdleLocked() {
        if (ocrCloseRequested && !ocrInFlight && !ocrClosed) {
            runCatching { coordinateOcr.close() }
            ocrClosed = true
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ChessScope screen capture",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when ChessScope is capturing the screen with your permission."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun updateCaptureNotification(message: String) {
        val notification = buildNotification(message)
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(
        message: String = "Кадры обрабатываются локально и не сохраняются."
    ): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("ChessScope: захват экрана включён")
            .setContentText(message)
            .setOngoing(true)
            .build()
    }

    private fun stopCapture(stopProjection: Boolean = true) {
        if (stopping) return
        stopping = true

        val activeProjection = projection
        projection = null
        releaseCaptureResources()
        if (stopProjection) runCatching { activeProjection?.stop() }

        stopForeground(true)
        stopSelf()
    }

    private fun releaseCaptureResources() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { imageReader?.close() }
        imageReader = null
        synchronized(ocrLifecycleLock) {
            ocrCloseRequested = true
            closeOcrIfIdleLocked()
        }
        workerThread?.quitSafely()
        workerThread = null
        workerHandler = null
    }

    override fun onDestroy() {
        if (!stopping) {
            stopping = true
            val activeProjection = projection
            projection = null
            releaseCaptureResources()
            runCatching { activeProjection?.stop() }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.drinktea2win.chessscope.capture.STOP"
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        private const val CHANNEL_ID = "chessscope_capture"
        private const val NOTIFICATION_ID = 4201
        private const val MIN_BOARD_CONFIDENCE = 0.30
        private const val OCR_INTERVAL_MS = 2_500L
        private const val MAX_OCR_BITMAP_DIMENSION = 800
        private const val MAX_OCR_BITMAP_PIXELS = 640_000L
    }
}
