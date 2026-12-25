package com.cortex.deutschscanner.service

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.cortex.deutschscanner.MainActivity
import com.cortex.deutschscanner.R
import com.cortex.deutschscanner.ScreenCaptureActivity
import com.cortex.deutschscanner.VoiceTranslateActivity
import com.cortex.deutschscanner.ai.DeutschEngine
import com.cortex.deutschscanner.ui.CropOverlayView
import com.cortex.deutschscanner.ui.ResultCardBinder
import com.cortex.deutschscanner.util.AppStrings
import com.cortex.deutschscanner.util.PrefsManager
import com.cortex.deutschscanner.util.ThemeEngine
import com.cortex.deutschscanner.util.TtsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

class ScannerOverlayService : Service() {

    companion object {
        const val ACTION_SHOW_DOCK = "com.cortex.deutschscanner.SHOW_DOCK"
        const val ACTION_START_CAPTURE = "com.cortex.deutschscanner.START_CAPTURE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "deutsch_scanner_channel"
        private const val NOTIF_ID = 4041
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PrefsManager
    private lateinit var ttsHelper: TtsHelper
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var dockView: View? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var dockMenuView: View? = null
    private var isDockMenuOpen = false

    private var currentOverlayView: View? = null
    private var lastFullScreenshot: Bitmap? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = PrefsManager(this)
        ttsHelper = TtsHelper(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_DOCK -> {
                if (Settings.canDrawOverlays(this)) {
                    showFloatingCornerDock()
                } else {
                    stopSelf()
                }
            }
            ACTION_START_CAPTURE -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    hideDockTemporarily()
                    startForegroundSafe()
                    mainHandler.postDelayed({
                        captureScreenOnce(resultCode, resultData)
                    }, 360)
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingCornerDock() {
        removeDockMenu()
        if (dockView != null) {
            dockView?.visibility = View.VISIBLE
            return
        }

        val theme = ThemeEngine.current(prefs.themeId)
        val d = resources.displayMetrics.density
        val sz = (48 * d).toInt()

        val orb = TextView(this).apply {
            text = "⋮"
            textSize = 22f
            setTextColor(theme.accentEnd)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = ThemeEngine.dockOrb(this@ScannerOverlayService, theme)
            elevation = 10 * d
        }

        val params = WindowManager.LayoutParams(
            sz,
            sz,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (14 * d).toInt()
            y = (160 * d).toInt()
        }

        var downX = 0f
        var downY = 0f
        var initX = 0
        var initY = 0
        var moved = false

        orb.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    initX = params.x
                    initY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (downX - ev.rawX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                        params.x = (initX + dx).coerceAtLeast(0)
                        params.y = (initY + dy).coerceAtLeast(0)
                        windowManager.updateViewLayout(orb, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (isDockMenuOpen) removeDockMenu() else showDockToolMenu()
                    }
                    true
                }
                else -> false
            }
        }

        dockView = orb
        dockParams = params
        windowManager.addView(orb, params)
    }

    private fun showDockToolMenu() {
        removeDockMenu()
        val str = AppStrings.of(prefs.uiLang)
        val theme = ThemeEngine.current(prefs.themeId)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = ThemeEngine.bottomSheet(this@ScannerOverlayService, theme).apply {
                cornerRadius = dp(18).toFloat()
            }
            layoutDirection = if (str.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        fun menuBtn(icon: String, label: String, colorHex: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = "$icon  $label"
                setTextColor(Color.parseColor(colorHex))
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                background = ThemeEngine.glassCard(this@ScannerOverlayService, theme, 12f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    removeDockMenu()
                    onClick()
                }
            }
        }

        // 1. Screenshot Crop Box
        menu.addView(menuBtn("⛶", str.dockScreen, "#FDE047") {
            val i = Intent(this, ScreenCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(i)
        })

        // 2. Text / Clipboard Scan
        menu.addView(menuBtn("✂", str.dockText, "#38BDF8") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            if (!clipText.isNullOrBlank()) {
                showResultOverlayForText(clipText)
            } else {
                Toast.makeText(this, str.noClipboard, Toast.LENGTH_LONG).show()
            }
        })

        // 3. Quick Mic Voice Translate
        menu.addView(menuBtn("🎙", str.dockMic, "#34D399") {
            val i = Intent(this, VoiceTranslateActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(i)
        })

        // 4. None (collapse menu & keep scrolling!)
        menu.addView(menuBtn("○", str.dockNone, "#CBD5E1") {
            // Menu already collapsed — user scrolls freely!
        })

        // 5. Close floating tool completely
        menu.addView(menuBtn("✕", str.dockClose, "#F87171") {
            cleanupAndStop()
        })

        val params = WindowManager.LayoutParams(
            dp(190),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (dockParams?.x ?: dp(14)) + dp(54)
            y = (dockParams?.y ?: dp(160))
        }

        dockMenuView = menu
        isDockMenuOpen = true
        windowManager.addView(menu, params)
    }

    private fun removeDockMenu() {
        dockMenuView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        dockMenuView = null
        isDockMenuOpen = false
    }

    private fun hideDockTemporarily() {
        removeDockMenu()
        dockView?.visibility = View.GONE
    }

    private fun restoreDock() {
        if (dockView != null) {
            dockView?.visibility = View.VISIBLE
        } else if (Settings.canDrawOverlays(this)) {
            showFloatingCornerDock()
        }
    }

    private fun startForegroundSafe() {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val largeIcon = BitmapFactory.decodeResource(resources, R.drawable.ic_notify_scanner)
        val notif = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Deutsch Scanner")
            .setContentText("DE ⇄ AR")
            .setSmallIcon(R.drawable.ic_tile_scanner)
            .setLargeIcon(largeIcon)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun captureScreenOnce(resultCode: Int, resultData: Intent) {
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjection = manager.getMediaProjection(resultCode, resultData)

            mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    releaseProjection()
                }
            }, mainHandler)

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            virtualDisplay = mediaProjection?.createVirtualDisplay(
                "DeutschScannerCapture",
                width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface, null, mainHandler
            )

            var captured = false
            imageReader?.setOnImageAvailableListener({ reader ->
                if (captured) return@setOnImageAvailableListener
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                captured = true
                try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val fullBmp = Bitmap.createBitmap(
                        width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888
                    )
                    fullBmp.copyPixelsFromBuffer(buffer)
                    val cleanBmp = Bitmap.createBitmap(fullBmp, 0, 0, width, height)
                    fullBmp.recycle()

                    lastFullScreenshot?.recycle()
                    lastFullScreenshot = cleanBmp
                } finally {
                    image.close()
                    releaseProjection()
                }

                mainHandler.post {
                    lastFullScreenshot?.let { showCropOverlay(it) } ?: restoreDock()
                }
            }, mainHandler)
        } catch (e: Exception) {
            e.printStackTrace()
            restoreDock()
        }
    }

    private fun showCropOverlay(screenshot: Bitmap) {
        removeCurrentOverlay()
        val cropView = CropOverlayView(
            context = this,
            screenshot = screenshot,
            onRegionSelected = { rect ->
                val cropped = safeCrop(screenshot, rect)
                showResultOverlayAndAnalyzeImage(cropped)
            },
            onCancel = {
                removeCurrentOverlay()
                restoreDock()
            }
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        currentOverlayView = cropView
        windowManager.addView(cropView, params)
    }

    private fun showResultOverlayAndAnalyzeImage(croppedBitmap: Bitmap) {
        val panel = inflateAndShowResultPanel(canRescan = true)
        serviceScope.launch {
            val res = DeutschEngine.analyzeImage(croppedBitmap, uiLang = prefs.uiLang, isTrialBasic = false)
            croppedBitmap.recycle()
            bindPanelOutcome(panel, res)
        }
    }

    private fun showResultOverlayForText(text: String) {
        val panel = inflateAndShowResultPanel(canRescan = false)
        serviceScope.launch {
            val res = DeutschEngine.analyzeText(text, uiLang = prefs.uiLang, isTrialBasic = false)
            bindPanelOutcome(panel, res)
        }
    }

    private fun inflateAndShowResultPanel(canRescan: Boolean): View {
        removeCurrentOverlay()
        val theme = ThemeEngine.current(prefs.themeId)
        val themedContext = ContextThemeWrapper(this, R.style.Theme_DeutschScanner)
        val panel = LayoutInflater.from(themedContext).inflate(R.layout.overlay_result_panel, null)

        panel.findViewById<View>(R.id.resultSheetCard).background = ThemeEngine.bottomSheet(themedContext, theme)
        panel.findViewById<View>(R.id.loadingBox).visibility = View.VISIBLE
        panel.findViewById<View>(R.id.resultScroll).visibility = View.GONE
        panel.findViewById<View>(R.id.errorBox).visibility = View.GONE

        val btnRescan = panel.findViewById<View>(R.id.btnRescan)
        btnRescan.visibility = if (canRescan) View.VISIBLE else View.GONE
        btnRescan.setOnClickListener {
            lastFullScreenshot?.let { showCropOverlay(it) } ?: run {
                removeCurrentOverlay()
                restoreDock()
            }
        }

        panel.findViewById<View>(R.id.btnCloseOverlay).setOnClickListener {
            removeCurrentOverlay()
            restoreDock()
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.50f
            gravity = Gravity.BOTTOM
        }

        currentOverlayView = panel
        windowManager.addView(panel, params)
        return panel
    }

    private fun bindPanelOutcome(panel: View, res: Result<com.cortex.deutschscanner.model.ScanResult>) {
        val themedContext = ContextThemeWrapper(this, R.style.Theme_DeutschScanner)
        panel.findViewById<View>(R.id.loadingBox).visibility = View.GONE
        res.onSuccess { scanResult ->
            panel.findViewById<View>(R.id.resultScroll).visibility = View.VISIBLE
            ResultCardBinder.bind(
                context = themedContext,
                root = panel,
                result = scanResult,
                ttsHelper = ttsHelper,
                onSaveItem = { prefs.saveHistoryItem(it) }
            )
            if (prefs.autoSpeak && scanResult.germanTtsText.isNotBlank()) {
                ttsHelper.speak(scanResult.germanTtsText, 0.95f)
            }
        }.onFailure { err ->
            panel.findViewById<View>(R.id.errorBox).visibility = View.VISIBLE
            panel.findViewById<TextView>(R.id.tvErrorMsg).text = err.message ?: "Error"
        }
    }

    private fun safeCrop(src: Bitmap, rect: Rect): Bitmap {
        val x = rect.left.coerceIn(0, src.width - 1)
        val y = rect.top.coerceIn(0, src.height - 1)
        val w = rect.width().coerceIn(1, src.width - x)
        val h = rect.height().coerceIn(1, src.height - y)
        return Bitmap.createBitmap(src, x, y, w, h)
    }

    private fun removeCurrentOverlay() {
        currentOverlayView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        currentOverlayView = null
    }

    private fun removeDock() {
        removeDockMenu()
        dockView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        dockView = null
    }

    private fun releaseProjection() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.stop()
        mediaProjection = null
    }

    private fun cleanupAndStop() {
        removeCurrentOverlay()
        removeDock()
        releaseProjection()
        lastFullScreenshot?.recycle()
        lastFullScreenshot = null
        ttsHelper.stop()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        removeCurrentOverlay()
        removeDock()
        releaseProjection()
        lastFullScreenshot?.recycle()
        ttsHelper.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Deutsch Scanner", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
