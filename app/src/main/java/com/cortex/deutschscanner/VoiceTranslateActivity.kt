package com.cortex.deutschscanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.cortex.deutschscanner.util.AppStrings
import com.cortex.deutschscanner.util.PrefsManager
import com.cortex.deutschscanner.util.ThemeEngine

class VoiceTranslateActivity : AppCompatActivity() {

    companion object {
        private const val REQ_AUDIO = 4001
        private const val REQ_SPEECH = 4002
    }

    private var speechLang = "de-DE"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = PrefsManager(this)
        val str = AppStrings.of(prefs.uiLang)
        val theme = ThemeEngine.current(prefs.themeId)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#88000000"))
            setOnClickListener { finish() }
        }

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(24))
            background = ThemeEngine.bottomSheet(this@VoiceTranslateActivity, theme)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
            setOnClickListener { }
        }

        sheet.addView(TextView(this).apply {
            text = "🎙 ${str.voice}"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(14))
        })

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        row.addView(TextView(this).apply {
            text = "🇩🇪 ${str.voiceSpeakDe}"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0B0F19"))
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(14), dp(10), dp(14))
            background = ThemeEngine.accentButton(this@VoiceTranslateActivity, theme, 14f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                speechLang = "de-DE"
                startVoiceCapture()
            }
        })

        row.addView(TextView(this).apply {
            text = "🇸🇾 ${str.voiceSpeakAr}"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(14), dp(10), dp(14))
            background = ThemeEngine.glassCard(this@VoiceTranslateActivity, theme, 14f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                speechLang = "ar-SA"
                startVoiceCapture()
            }
        })

        sheet.addView(row)
        root.addView(sheet)
        setContentView(root)
    }

    private fun startVoiceCapture() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), REQ_AUDIO)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang)
            putExtra(RecognizerIntent.EXTRA_PROMPT, AppStrings.of(PrefsManager(this@VoiceTranslateActivity).uiLang).voiceListening)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_SPEECH)
        } catch (_: Exception) {
            Toast.makeText(this, "Speech service unavailable", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_AUDIO && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startVoiceCapture()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                val i = Intent(this, ProcessTextActivity::class.java).apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, spoken)
                }
                startActivity(i)
            }
        }
        finish()
    }
}
