package com.cortex.deutschscanner

import android.Manifest
import android.app.StatusBarManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.cortex.deutschscanner.ai.DeutschEngine
import com.cortex.deutschscanner.ai.OfflineTranslator
import com.cortex.deutschscanner.service.ScannerOverlayService
import com.cortex.deutschscanner.tile.DeutschScannerTileService
import com.cortex.deutschscanner.ui.ProDialogHelper
import com.cortex.deutschscanner.ui.ResultCardBinder
import com.cortex.deutschscanner.util.AppStrings
import com.cortex.deutschscanner.util.LicenseManager
import com.cortex.deutschscanner.util.PrefsManager
import com.cortex.deutschscanner.util.ThemeEngine
import com.cortex.deutschscanner.util.TtsHelper
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SHOW_PRO = "extra_show_pro"
        private const val REQ_NOTIF = 3001
        private const val REQ_CAMERA_PERM = 3002
        private const val REQ_CAMERA_CAPTURE = 3003
        private const val REQ_GALLERY_PICK = 3004
    }

    private lateinit var prefs: PrefsManager
    private lateinit var ttsHelper: TtsHelper

    private lateinit var mainRootScroll: ScrollView
    private lateinit var mainRootContainer: LinearLayout
    private lateinit var etManualInput: EditText
    private lateinit var btnAnalyzeManual: AppCompatButton
    private lateinit var manualLoading: ProgressBar
    private lateinit var manualResultContainer: LinearLayout
    private lateinit var historyContainer: LinearLayout
    private lateinit var btnProBadge: TextView

    private var pendingCameraFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            }
        }

        prefs = PrefsManager(this)
        ttsHelper = TtsHelper(this)

        mainRootScroll = findViewById(R.id.mainRootScroll)
        mainRootContainer = findViewById(R.id.mainRootContainer)
        etManualInput = findViewById(R.id.etManualInput)
        btnAnalyzeManual = findViewById(R.id.btnAnalyzeManual)
        manualLoading = findViewById(R.id.manualLoading)
        manualResultContainer = findViewById(R.id.manualResultContainer)
        historyContainer = findViewById(R.id.historyContainer)
        btnProBadge = findViewById(R.id.btnProBadge)

        findViewById<View>(R.id.btnSettings).setOnClickListener {
            ProDialogHelper.showSettingsDialog(
                context = this,
                scope = lifecycleScope,
                onSettingsChanged = { applyThemeAndLanguage() },
                onAddTile = { requestAddQuickSettingsTile() },
                onOverlayPerm = { openOverlayPermission() }
            )
        }

        btnProBadge.setOnClickListener {
            ProDialogHelper.showProDialog(this) { applyThemeAndLanguage() }
        }

        findViewById<View>(R.id.btnToolScreen).setOnClickListener {
            if (!requirePro()) return@setOnClickListener
            if (!Settings.canDrawOverlays(this)) {
                openOverlayPermission()
                return@setOnClickListener
            }
            val i = Intent(this, ScannerOverlayService::class.java).apply {
                action = ScannerOverlayService.ACTION_SHOW_DOCK
            }
            startService(i)
            moveTaskToBack(true)
        }

        findViewById<View>(R.id.btnToolCamera).setOnClickListener {
            if (!requirePro()) return@setOnClickListener
            launchCameraScan()
        }

        findViewById<View>(R.id.btnToolGallery).setOnClickListener {
            if (!requirePro()) return@setOnClickListener
            val pick = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            @Suppress("DEPRECATION")
            startActivityForResult(pick, REQ_GALLERY_PICK)
        }

        findViewById<View>(R.id.btnToolVoice).setOnClickListener {
            if (!requirePro()) return@setOnClickListener
            startActivity(Intent(this, VoiceTranslateActivity::class.java))
        }

        findViewById<View>(R.id.btnPasteInput).setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            if (!clip.isNullOrBlank()) {
                etManualInput.setText(clip)
            }
        }

        findViewById<View>(R.id.btnClearInput).setOnClickListener {
            etManualInput.setText("")
            manualResultContainer.removeAllViews()
        }

        btnAnalyzeManual.setOnClickListener {
            val text = etManualInput.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, AppStrings.of(prefs.uiLang).emptyInput, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            runManualAnalysis(text)
        }

        findViewById<View>(R.id.btnClearHistory).setOnClickListener {
            prefs.clearHistory()
            renderHistory()
        }

        applyThemeAndLanguage()

        // Check offline pack silently on startup
        lifecycleScope.launch {
            val downloaded = OfflineTranslator.isPackDownloaded()
            prefs.offlineReady = downloaded
        }

        if (intent?.getBooleanExtra(EXTRA_SHOW_PRO, false) == true && !LicenseManager.isProUnlocked(this)) {
            ProDialogHelper.showProDialog(this) { applyThemeAndLanguage() }
        }
    }

    override fun onResume() {
        super.onResume()
        applyThemeAndLanguage()
    }

    private fun requirePro(): Boolean {
        if (LicenseManager.isProUnlocked(this)) return true
        ProDialogHelper.showProDialog(this) { applyThemeAndLanguage() }
        return false
    }

    private fun applyThemeAndLanguage() {
        val str = AppStrings.of(prefs.uiLang)
        val theme = ThemeEngine.current(prefs.themeId)
        val isPro = LicenseManager.isProUnlocked(this)

        mainRootContainer.layoutDirection = if (str.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        mainRootScroll.background = ThemeEngine.backgroundDrawable(theme)
        window.statusBarColor = theme.bgColors.first()
        window.navigationBarColor = theme.bgColors.last()

        findViewById<View>(R.id.quickToolsCard).background = ThemeEngine.glassCard(this, theme, 20f)
        findViewById<View>(R.id.inputGlassCard).background = ThemeEngine.glassCard(this, theme, 20f)
        findViewById<View>(R.id.savedGlassCard).background = ThemeEngine.glassCard(this, theme, 20f)
        btnAnalyzeManual.background = ThemeEngine.accentButton(this, theme, 14f)

        findViewById<TextView>(R.id.tvToolScreen).text = str.screen
        findViewById<TextView>(R.id.tvToolCamera).text = str.camera
        findViewById<TextView>(R.id.tvToolGallery).text = str.gallery
        findViewById<TextView>(R.id.tvToolVoice).text = str.voice
        etManualInput.hint = str.inputHint
        btnAnalyzeManual.text = str.translate
        findViewById<TextView>(R.id.tvSavedHeader).text = str.saved
        findViewById<TextView>(R.id.btnClearHistory).text = str.clear

        btnProBadge.visibility = if (isPro) View.GONE else View.VISIBLE
        btnProBadge.text = "👑 ${str.trialBadge}"
        btnProBadge.background = ThemeEngine.accentButton(this, theme, 14f)

        renderHistory()
    }

    private fun openOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun launchCameraScan() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), REQ_CAMERA_PERM)
            return
        }
        try {
            val file = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_CAMERA_CAPTURE)
        } catch (_: Exception) {
            Toast.makeText(this, "Camera unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CAMERA_PERM && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            launchCameraScan()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQ_CAMERA_CAPTURE -> {
                val f = pendingCameraFile
                if (f != null && f.exists()) {
                    val bmp = BitmapFactory.decodeFile(f.absolutePath)
                    if (bmp != null) runImageAnalysis(bmp)
                }
            }
            REQ_GALLERY_PICK -> {
                val uri = data?.data ?: return
                try {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) runImageAnalysis(bmp)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun runImageAnalysis(bitmap: Bitmap) {
        manualLoading.visibility = View.VISIBLE
        btnAnalyzeManual.isEnabled = false
        manualResultContainer.removeAllViews()

        lifecycleScope.launch {
            val res = DeutschEngine.analyzeImage(bitmap, uiLang = prefs.uiLang, isTrialBasic = false)
            bitmap.recycle()
            manualLoading.visibility = View.GONE
            btnAnalyzeManual.isEnabled = true
            res.onSuccess { renderInlineResult(it) }
                .onFailure { Toast.makeText(this@MainActivity, it.message ?: "Error", Toast.LENGTH_LONG).show() }
        }
    }

    private fun runManualAnalysis(text: String) {
        val isTrial = !LicenseManager.isProUnlocked(this)
        manualLoading.visibility = View.VISIBLE
        btnAnalyzeManual.isEnabled = false
        manualResultContainer.removeAllViews()

        lifecycleScope.launch {
            val res = DeutschEngine.analyzeText(text, uiLang = prefs.uiLang, isTrialBasic = isTrial)
            manualLoading.visibility = View.GONE
            btnAnalyzeManual.isEnabled = true

            res.onSuccess { renderInlineResult(it) }
                .onFailure { Toast.makeText(this@MainActivity, it.message ?: "Error", Toast.LENGTH_LONG).show() }
        }
    }

    private fun renderInlineResult(scanResult: com.cortex.deutschscanner.model.ScanResult) {
        // Inflate overlay_result_panel and UNWRAP resultContentBox out of inner ScrollView
        // so there is ZERO nested ScrollView — mainRootScroll scrolls smoothly all the way down!
        val inflated = LayoutInflater.from(this).inflate(R.layout.overlay_result_panel, manualResultContainer, false)
        ResultCardBinder.bind(
            context = this,
            root = inflated,
            result = scanResult,
            ttsHelper = ttsHelper,
            onSaveItem = {
                prefs.saveHistoryItem(it)
                renderHistory()
            }
        )
        val innerContent = inflated.findViewById<View>(R.id.resultContentBox)
        (innerContent.parent as? ViewGroup)?.removeView(innerContent)
        manualResultContainer.removeAllViews()
        manualResultContainer.addView(innerContent)
    }

    private fun requestAddQuickSettingsTile() {
        val str = AppStrings.of(prefs.uiLang)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = getSystemService(StatusBarManager::class.java)
            sbm.requestAddTileService(
                ComponentName(this, DeutschScannerTileService::class.java),
                "Deutsch Scanner",
                Icon.createWithResource(this, R.drawable.ic_tile_scanner),
                mainExecutor
            ) { code ->
                val msg = when (code) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> str.tileAdded
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> str.tileAlready
                    else -> str.tileManual
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, str.tileManual, Toast.LENGTH_LONG).show()
        }
    }

    private fun renderHistory() {
        val str = AppStrings.of(prefs.uiLang)
        historyContainer.removeAllViews()
        val list = prefs.getHistory()
        if (list.isEmpty()) {
            historyContainer.addView(TextView(this).apply {
                text = str.emptySaved
                setTextColor(0xFF94A3B8.toInt())
                textSize = 12.5f
                setPadding(6, 10, 6, 10)
            })
            return
        }

        list.forEach { item ->
            val v = LayoutInflater.from(this).inflate(R.layout.item_history_card, historyContainer, false)
            v.findViewById<TextView>(R.id.tvHistOriginal).text = item.originalText
            v.findViewById<TextView>(R.id.tvHistTranslation).text = item.translation
            v.findViewById<TextView>(R.id.tvHistPron).text = item.pronunciationAr
            v.findViewById<View>(R.id.btnHistSpeak).setOnClickListener {
                ttsHelper.speak(item.germanTtsText.ifBlank { item.originalText }, 0.95f)
            }
            historyContainer.addView(v)
        }
    }

    override fun onDestroy() {
        ttsHelper.shutdown()
        super.onDestroy()
    }
}
