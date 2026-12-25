package com.cortex.deutschscanner.ui

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.cortex.deutschscanner.ai.OfflineTranslator
import com.cortex.deutschscanner.util.AppStrings
import com.cortex.deutschscanner.util.LicenseManager
import com.cortex.deutschscanner.util.PrefsManager
import com.cortex.deutschscanner.util.ThemeEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object ProDialogHelper {

    fun showProDialog(context: Context, onActivated: () -> Unit) {
        val prefs = PrefsManager(context)
        val str = AppStrings.of(prefs.uiLang)
        val theme = ThemeEngine.current(prefs.themeId)
        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = ThemeEngine.bottomSheet(context, theme)
            layoutDirection = if (str.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        val titleTv = TextView(context).apply {
            text = "👑 ${str.proLockTitle}"
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
        }
        val descTv = TextView(context).apply {
            text = str.proLockDesc
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13.5f
            setPadding(0, dp(8), 0, dp(12))
        }

        val devId = LicenseManager.getDeviceId(context)
        val devRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = ThemeEngine.glassCard(context, theme, 12f)
        }
        val devTv = TextView(context).apply {
            text = "${str.deviceIdLabel} $devId"
            setTextColor(Color.WHITE)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnCopyId = TextView(context).apply {
            text = str.copyId
            setTextColor(Color.parseColor("#0B0F19"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = ThemeEngine.accentButton(context, theme, 10f)
            setOnClickListener {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Device ID", devId))
                Toast.makeText(context, str.copied, Toast.LENGTH_SHORT).show()
            }
        }
        devRow.addView(devTv)
        devRow.addView(btnCopyId)

        val etKey = EditText(context).apply {
            hint = str.keyHint
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#88FFFFFF"))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = ThemeEngine.glassCard(context, theme, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val btnActivate = TextView(context).apply {
            text = str.activateBtn
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0B0F19"))
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(12))
            background = ThemeEngine.accentButton(context, theme, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                if (LicenseManager.tryActivate(context, etKey.text.toString())) {
                    Toast.makeText(context, str.keyActivated, Toast.LENGTH_LONG).show()
                    dialog.dismiss()
                    onActivated()
                } else {
                    Toast.makeText(context, str.keyInvalid, Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnTelegram = TextView(context).apply {
            text = "✈ ${str.telegramBtn}"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(12))
            background = ThemeEngine.glassCard(context, theme, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { LicenseManager.openTelegram(context) }
        }

        box.addView(titleTv)
        box.addView(descTv)
        box.addView(devRow)
        box.addView(etKey)
        box.addView(btnActivate)
        box.addView(btnTelegram)

        dialog.setContentView(box)
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    fun showSettingsDialog(
        context: Context,
        scope: CoroutineScope,
        onSettingsChanged: () -> Unit,
        onAddTile: () -> Unit,
        onOverlayPerm: () -> Unit
    ) {
        val prefs = PrefsManager(context)
        val str = AppStrings.of(prefs.uiLang)
        val theme = ThemeEngine.current(prefs.themeId)
        val isPro = LicenseManager.isProUnlocked(context)
        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val scroll = ScrollView(context)
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = ThemeEngine.bottomSheet(context, theme)
            layoutDirection = if (str.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        // Title + Close
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
        }
        header.addView(TextView(context).apply {
            text = "⚙ ${str.settings}"
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#F87171"))
            textSize = 18f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { dialog.dismiss() }
        })
        box.addView(header)

        // 1. Language Switcher (العربية ⇄ Deutsch)
        box.addView(sectionLabel(context, str.languageTitle))
        val langRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
        }
        fun langPill(label: String, code: String): TextView {
            val active = prefs.uiLang == code
            return TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(if (active) Color.parseColor("#0B0F19") else Color.WHITE)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(10), 0, dp(10))
                background = if (active) ThemeEngine.accentButton(context, theme, 12f)
                else ThemeEngine.glassCard(context, theme, 12f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
                setOnClickListener {
                    prefs.uiLang = code
                    dialog.dismiss()
                    onSettingsChanged()
                }
            }
        }
        langRow.addView(langPill("العربية", "ar"))
        langRow.addView(langPill("Deutsch", "de"))
        box.addView(langRow)

        // 2. Liquid Glass Gradient Themes (6 themes)
        box.addView(sectionLabel(context, str.themeTitle))
        val themesCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
        }
        ThemeEngine.themes.forEach { t ->
            val selected = t.id == prefs.themeId
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = ThemeEngine.backgroundDrawable(t).apply {
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(if (selected) 2 else 1), if (selected) t.accentEnd else t.glassStroke)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    if (!isPro) {
                        dialog.dismiss()
                        showProDialog(context, onSettingsChanged)
                        return@setOnClickListener
                    }
                    prefs.themeId = t.id
                    dialog.dismiss()
                    onSettingsChanged()
                }
            }
            val dot = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(10) }
                background = ThemeEngine.accentButton(context, t, 9f)
            }
            val nameTv = TextView(context).apply {
                text = if (prefs.uiLang == "de") t.nameDe else t.nameAr
                setTextColor(Color.WHITE)
                textSize = 13.5f
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val mark = TextView(context).apply {
                text = if (selected) "✓" else if (!isPro) "🔒" else ""
                setTextColor(t.accentEnd)
                textSize = 14f
            }
            row.addView(dot)
            row.addView(nameTv)
            row.addView(mark)
            themesCol.addView(row)
        }
        box.addView(themesCol)

        // 3. Offline Dictionary & Neural Translation Pack (DE ⇄ AR)
        box.addView(sectionLabel(context, str.offlineDictTitle))
        val btnOffline = TextView(context).apply {
            text = if (prefs.offlineReady) str.offlineReady else "⬇ ${str.downloadOffline}"
            gravity = Gravity.CENTER
            setTextColor(if (prefs.offlineReady) Color.parseColor("#34D399") else Color.parseColor("#0B0F19"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = if (prefs.offlineReady) ThemeEngine.glassCard(context, theme, 12f)
            else ThemeEngine.accentButton(context, theme, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            setOnClickListener {
                if (!isPro) {
                    dialog.dismiss()
                    showProDialog(context, onSettingsChanged)
                    return@setOnClickListener
                }
                text = str.downloading
                isEnabled = false
                scope.launch {
                    val ok = OfflineTranslator.downloadPack()
                    prefs.offlineReady = ok
                    text = if (ok) str.offlineReady else "⬇ ${str.downloadOffline}"
                    isEnabled = true
                    if (ok) {
                        setTextColor(Color.parseColor("#34D399"))
                        background = ThemeEngine.glassCard(context, theme, 12f)
                    }
                }
            }
        }
        box.addView(btnOffline)

        // 4. Auto Speak Toggle
        val autoRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = ThemeEngine.glassCard(context, theme, 12f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        autoRow.addView(TextView(context).apply {
            text = str.autoSpeak
            setTextColor(Color.WHITE)
            textSize = 13.5f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        autoRow.addView(Switch(context).apply {
            isChecked = prefs.autoSpeak
            setOnCheckedChangeListener { _, checked -> prefs.autoSpeak = checked }
        })
        box.addView(autoRow)

        // 5. Quick Settings Tile & Overlay Permission shortcuts
        val permRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        permRow.addView(TextView(context).apply {
            text = "+ ${str.addTile}"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = ThemeEngine.glassCard(context, theme, 12f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
            setOnClickListener {
                dialog.dismiss()
                if (!isPro) showProDialog(context, onSettingsChanged) else onAddTile()
            }
        })
        permRow.addView(TextView(context).apply {
            text = "🛡 ${str.overlayPerm}"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = ThemeEngine.glassCard(context, theme, 12f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                dialog.dismiss()
                onOverlayPerm()
            }
        })
        box.addView(permRow)

        // 6. PRO Activation / Telegram Support
        val btnPro = TextView(context).apply {
            text = if (isPro) "👑 ${str.proActive}" else "👑 ${str.proStatus}"
            gravity = Gravity.CENTER
            setTextColor(if (isPro) Color.parseColor("#34D399") else Color.parseColor("#0B0F19"))
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = if (isPro) ThemeEngine.glassCard(context, theme, 12f)
            else ThemeEngine.accentButton(context, theme, 12f)
            setOnClickListener {
                if (!isPro) {
                    dialog.dismiss()
                    showProDialog(context, onSettingsChanged)
                }
            }
        }
        box.addView(btnPro)

        val btnTg = TextView(context).apply {
            text = "✈ ${str.telegramBtn}"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 13f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener { LicenseManager.openTelegram(context) }
        }
        box.addView(btnTg)

        scroll.addView(box)
        dialog.setContentView(scroll)
        dialog.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * 0.94).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun sectionLabel(context: Context, text: String): TextView {
        val d = context.resources.displayMetrics.density
        return TextView(context).apply {
            this.text = text
            setTextColor(Color.parseColor("#FDE047"))
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, (6 * d).toInt())
        }
    }
}
