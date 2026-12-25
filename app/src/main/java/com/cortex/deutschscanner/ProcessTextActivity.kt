package com.cortex.deutschscanner

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.cortex.deutschscanner.ai.DeutschEngine
import com.cortex.deutschscanner.ui.ResultCardBinder
import com.cortex.deutschscanner.util.LicenseManager
import com.cortex.deutschscanner.util.PrefsManager
import com.cortex.deutschscanner.util.ThemeEngine
import com.cortex.deutschscanner.util.TtsHelper
import kotlinx.coroutines.launch

class ProcessTextActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var ttsHelper: TtsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_process_text)

        prefs = PrefsManager(this)
        ttsHelper = TtsHelper(this)
        val theme = ThemeEngine.current(prefs.themeId)

        val selectedText = when (intent?.action) {
            Intent.ACTION_PROCESS_TEXT ->
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND ->
                intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }?.trim()

        val root = findViewById<View>(R.id.processTextRoot)
        findViewById<View>(R.id.resultSheetCard).background = ThemeEngine.bottomSheet(this, theme)
        val loadingBox = findViewById<View>(R.id.loadingBox)
        val resultScroll = findViewById<View>(R.id.resultScroll)
        val errorBox = findViewById<View>(R.id.errorBox)
        val tvError = findViewById<TextView>(R.id.tvErrorMsg)

        findViewById<View>(R.id.btnRescan).visibility = View.GONE
        findViewById<View>(R.id.btnCloseOverlay).setOnClickListener { finish() }
        findViewById<View>(R.id.dimBackdrop).setOnClickListener { finish() }

        if (selectedText.isNullOrBlank()) {
            finish()
            return
        }

        val isTrial = !LicenseManager.isProUnlocked(this)
        loadingBox.visibility = View.VISIBLE
        resultScroll.visibility = View.GONE
        errorBox.visibility = View.GONE

        lifecycleScope.launch {
            val res = DeutschEngine.analyzeText(selectedText, uiLang = prefs.uiLang, isTrialBasic = isTrial)
            loadingBox.visibility = View.GONE

            res.onSuccess { scanResult ->
                resultScroll.visibility = View.VISIBLE
                ResultCardBinder.bind(
                    context = this@ProcessTextActivity,
                    root = root,
                    result = scanResult,
                    ttsHelper = ttsHelper,
                    onSaveItem = { prefs.saveHistoryItem(it) }
                )
                if (prefs.autoSpeak && scanResult.germanTtsText.isNotBlank()) {
                    ttsHelper.speak(scanResult.germanTtsText, 0.95f)
                }
            }.onFailure { err ->
                errorBox.visibility = View.VISIBLE
                tvError.text = err.message ?: "Error"
            }
        }
    }

    override fun onDestroy() {
        ttsHelper.shutdown()
        super.onDestroy()
    }
}
