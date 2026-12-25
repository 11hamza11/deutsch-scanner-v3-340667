package com.cortex.deutschscanner.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.cortex.deutschscanner.R
import com.cortex.deutschscanner.model.HighlightedToken
import com.cortex.deutschscanner.model.ScanResult
import com.cortex.deutschscanner.model.TokenKind
import com.cortex.deutschscanner.util.AppStrings
import com.cortex.deutschscanner.util.PrefsManager
import com.cortex.deutschscanner.util.ThemeEngine
import com.cortex.deutschscanner.util.TtsHelper

object ResultCardBinder {

    fun bind(
        context: Context,
        root: View,
        result: ScanResult,
        ttsHelper: TtsHelper,
        onSaveItem: ((ScanResult) -> Unit)? = null
    ) {
        val prefs = PrefsManager(context)
        val str = AppStrings.of(prefs.uiLang)
        val theme = ThemeEngine.current(prefs.themeId)

        root.findViewById<TextView>(R.id.tvLegendNoun)?.text = str.legendNoun
        root.findViewById<TextView>(R.id.tvLegendVerb)?.text = str.legendVerb
        root.findViewById<TextView>(R.id.tvLegendEnding)?.text = str.legendEnding
        root.findViewById<TextView>(R.id.tvLegendPrep)?.text = str.legendPrep
        root.findViewById<TextView>(R.id.tvPronTitle)?.text = str.pronunciation
        root.findViewById<TextView>(R.id.tvArtikelTitle)?.text = str.artikel
        root.findViewById<TextView>(R.id.tvGrammarTitle)?.text = str.grammar
        root.findViewById<TextView>(R.id.tvBreakdownTitle)?.text = str.breakdown
        root.findViewById<TextView>(R.id.tvExamplesTitle)?.text = str.examples

        val legendRow = root.findViewById<View>(R.id.legendRow)
        val sentencesContainer = root.findViewById<LinearLayout>(R.id.sentencesContainer)
        val pronSection = root.findViewById<View>(R.id.pronSection)
        val artikelSection = root.findViewById<View>(R.id.artikelSection)
        val grammarSection = root.findViewById<View>(R.id.grammarSection)
        val breakdownSection = root.findViewById<View>(R.id.breakdownSection)
        val examplesSection = root.findViewById<View>(R.id.examplesSection)

        val tvPronAr = root.findViewById<TextView>(R.id.tvPronunciationAr)
        val tvPronIpa = root.findViewById<TextView>(R.id.tvPronunciationIpa)
        val tvStructure = root.findViewById<TextView>(R.id.tvSentenceStructure)
        val tvGrammar = root.findViewById<TextView>(R.id.tvGrammarExplanation)
        val artikelContainer = root.findViewById<LinearLayout>(R.id.artikelContainer)
        val breakdownContainer = root.findViewById<LinearLayout>(R.id.breakdownContainer)
        val examplesContainer = root.findViewById<LinearLayout>(R.id.examplesContainer)

        val btnSpeakNormal = root.findViewById<View>(R.id.btnSpeakNormal)
        val btnSpeakSlow = root.findViewById<View>(R.id.btnSpeakSlow)
        val btnCopy = root.findViewById<View>(R.id.btnCopy)
        val btnSave = root.findViewById<View>(R.id.btnSave)

        // Apply active Liquid Glass theme to cards
        pronSection.background = ThemeEngine.glassCard(context, theme, 16f)
        grammarSection.background = ThemeEngine.glassCard(context, theme, 16f)

        // 1. Sentence-by-Sentence Interlinear Display!
        sentencesContainer.removeAllViews()
        legendRow.visibility = if (result.isTrialBasic) View.GONE else View.VISIBLE

        result.sentences.forEach { pair ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
                background = ThemeEngine.glassCard(context, theme, 16f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(context, 8) }
            }

            // Top row: Color-coded German sentence (LTR) + small individual Speak button
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            }

            val flow = WordFlowLayout(context).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            pair.tokens.forEach { tok ->
                val tv = buildTokenView(context, tok, result.isTrialBasic, ttsHelper, str, onSaveItem)
                flow.addView(tv)
            }

            val speakMini = TextView(context).apply {
                text = "🔊"
                textSize = 14f
                gravity = Gravity.CENTER
                val sz = dp(context, 32)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    marginStart = dp(context, 6)
                }
                background = solidPill(Color.parseColor("#22FFFFFF"), dp(context, 16))
                setOnClickListener { ttsHelper.speak(pair.german, 0.95f) }
            }

            topRow.addView(flow)
            topRow.addView(speakMini)
            card.addView(topRow)

            // Directly underneath: Contextual Arabic translation
            if (pair.arabic.isNotBlank()) {
                val divider = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(context, 1)
                    ).apply {
                        topMargin = dp(context, 7)
                        bottomMargin = dp(context, 6)
                    }
                    setBackgroundColor(Color.parseColor("#24FFFFFF"))
                }
                val arTv = TextView(context).apply {
                    text = pair.arabic
                    setTextColor(Color.parseColor("#FDE047"))
                    textSize = 14.5f
                    setTypeface(null, Typeface.BOLD)
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    textDirection = View.TEXT_DIRECTION_RTL
                }
                card.addView(divider)
                card.addView(arTv)
            }

            sentencesContainer.addView(card)
        }

        // Global action buttons
        val speakText = result.germanTtsText.ifBlank { result.originalText }
        btnSpeakNormal.setOnClickListener { ttsHelper.speak(speakText, 1.0f) }
        btnSpeakSlow.setOnClickListener { ttsHelper.speak(speakText, 0.62f) }

        btnCopy.setOnClickListener {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val formatted = result.sentences.joinToString("\n\n") { "${it.german}\n${it.arabic}" }
                .ifBlank { "${result.originalText}\n${result.translation}" }
            cm.setPrimaryClip(ClipData.newPlainText("Deutsch Scanner", formatted))
            Toast.makeText(context, str.copied, Toast.LENGTH_SHORT).show()
        }

        if (onSaveItem != null && !result.isTrialBasic) {
            btnSave.visibility = View.VISIBLE
            btnSave.setOnClickListener {
                onSaveItem(result)
                Toast.makeText(context, str.wordSaved, Toast.LENGTH_SHORT).show()
            }
        } else {
            btnSave.visibility = View.GONE
        }

        // Trial mode stops right after clean sentence-by-sentence translation
        if (result.isTrialBasic) {
            pronSection.visibility = View.GONE
            artikelSection.visibility = View.GONE
            grammarSection.visibility = View.GONE
            breakdownSection.visibility = View.GONE
            examplesSection.visibility = View.GONE
            return
        }

        pronSection.visibility = View.VISIBLE
        tvPronAr.text = result.pronunciationAr.ifBlank { "—" }
        tvPronIpa.text = result.pronunciationIpa
        tvPronIpa.visibility = if (result.pronunciationIpa.isNotBlank()) View.VISIBLE else View.GONE

        // Artikel Cards
        artikelContainer.removeAllViews()
        if (result.artikelList.isEmpty()) {
            artikelSection.visibility = View.GONE
        } else {
            artikelSection.visibility = View.VISIBLE
            result.artikelList.forEach { item ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(context, 12), dp(context, 9), dp(context, 12), dp(context, 9))
                    background = roundedBox(Color.parseColor("#18FFFFFF"), artikelColor(item.artikel), dp(context, 14))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(context, 7) }
                    setOnClickListener { ttsHelper.speak("${item.artikel} ${item.word}", 0.9f) }
                }

                val badge = TextView(context).apply {
                    text = item.artikel
                    setTextColor(Color.WHITE)
                    textSize = 12.5f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(context, 9), dp(context, 4), dp(context, 9), dp(context, 4))
                    background = solidPill(artikelColor(item.artikel), dp(context, 8))
                }

                val info = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(context, 10)
                    }
                }

                val titleTv = TextView(context).apply {
                    val pluralStr = if (item.plural.isNotBlank()) "  •  ${str.pluralPrefix}${item.plural}" else ""
                    text = "${item.word}$pluralStr"
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                }

                val subTv = TextView(context).apply {
                    text = item.meaningAr
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 12.5f
                }

                info.addView(titleTv)
                if (item.meaningAr.isNotBlank()) info.addView(subTv)
                row.addView(badge)
                row.addView(info)
                artikelContainer.addView(row)
            }
        }

        // Grammar
        grammarSection.visibility = View.VISIBLE
        tvStructure.text = result.sentenceStructure.ifBlank { "—" }
        tvGrammar.text = result.grammarExplanation.ifBlank { "—" }

        // Breakdown
        breakdownContainer.removeAllViews()
        if (result.wordBreakdown.isEmpty()) {
            breakdownSection.visibility = View.GONE
        } else {
            breakdownSection.visibility = View.VISIBLE
            result.wordBreakdown.forEach { wb ->
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(context, 11), dp(context, 9), dp(context, 11), dp(context, 9))
                    background = ThemeEngine.glassCard(context, theme, 14f)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(context, 7) }
                    setOnClickListener {
                        val sp = if (wb.artikel.isNotBlank()) "${wb.artikel} ${wb.german}" else wb.german
                        ttsHelper.speak(sp, 0.85f)
                    }
                    setOnLongClickListener {
                        if (onSaveItem != null) {
                            val label = if (wb.artikel.isNotBlank()) "${wb.artikel} ${wb.german}" else wb.german
                            onSaveItem(
                                ScanResult(
                                    detectedLanguage = "de",
                                    originalText = label,
                                    translation = wb.meaningAr,
                                    germanTtsText = label,
                                    pronunciationIpa = "",
                                    pronunciationAr = wb.pronunciationAr,
                                    sentenceStructure = "",
                                    grammarExplanation = ""
                                )
                            )
                            Toast.makeText(context, str.wordSaved, Toast.LENGTH_SHORT).show()
                        }
                        true
                    }
                }

                val topLine = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val wordTv = TextView(context).apply {
                    val artPrefix = if (wb.artikel.isNotBlank()) "${wb.artikel} " else ""
                    text = "$artPrefix${wb.german}"
                    setTextColor(if (wb.artikel.isNotBlank()) artikelColor(wb.artikel) else Color.parseColor("#FDE047"))
                    textSize = 14.5f
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val meaningTv = TextView(context).apply {
                    text = wb.meaningAr
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                }

                topLine.addView(wordTv)
                topLine.addView(meaningTv)

                val metaParts = mutableListOf<String>()
                if (wb.pos.isNotBlank()) metaParts.add(wb.pos)
                if (wb.grammarRole.isNotBlank()) metaParts.add(wb.grammarRole)
                if (wb.pronunciationAr.isNotBlank()) metaParts.add("${str.pronPrefix}${wb.pronunciationAr}")

                val metaTv = TextView(context).apply {
                    text = metaParts.joinToString("  •  ")
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 11.5f
                    setPadding(0, dp(context, 3), 0, 0)
                }

                card.addView(topLine)
                card.addView(metaTv)
                breakdownContainer.addView(card)
            }
        }

        // Examples
        examplesContainer.removeAllViews()
        if (result.examples.isEmpty()) {
            examplesSection.visibility = View.GONE
        } else {
            examplesSection.visibility = View.VISIBLE
            result.examples.forEach { ex ->
                val exCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(context, 11), dp(context, 9), dp(context, 11), dp(context, 9))
                    background = ThemeEngine.glassCard(context, theme, 14f)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(context, 7) }
                    setOnClickListener { ttsHelper.speak(ex.german, 0.95f) }
                }
                val deTv = TextView(context).apply {
                    text = "🔊 ${ex.german}"
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                }
                val arTv = TextView(context).apply {
                    text = ex.arabic
                    setTextColor(Color.parseColor("#FDE047"))
                    textSize = 13f
                    setPadding(0, dp(context, 3), 0, 0)
                }
                exCard.addView(deTv)
                exCard.addView(arTv)
                examplesContainer.addView(exCard)
            }
        }
    }

    private fun buildTokenView(
        context: Context,
        tok: HighlightedToken,
        isTrialBasic: Boolean,
        ttsHelper: TtsHelper,
        str: AppStrings.Pack,
        onSaveItem: ((ScanResult) -> Unit)?
    ): TextView {
        return TextView(context).apply {
            textSize = 15.5f
            setPadding(dp(context, 3), dp(context, 1), dp(context, 3), dp(context, 1))

            if (isTrialBasic) {
                text = tok.raw
                setTextColor(Color.WHITE)
            } else {
                when (tok.kind) {
                    TokenKind.NOUN -> {
                        text = tok.raw
                        setTextColor(
                            if (tok.artikel.isNotEmpty()) artikelColor(tok.artikel)
                            else Color.parseColor("#38BDF8")
                        )
                        setTypeface(null, Typeface.BOLD)
                    }
                    TokenKind.VERB -> {
                        if (tok.verbEnding.isNotEmpty()) {
                            val ssb = SpannableStringBuilder()
                            ssb.append(tok.verbStem)
                            ssb.setSpan(
                                ForegroundColorSpan(Color.parseColor("#FBBF24")),
                                0, tok.verbStem.length,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            val startEnd = ssb.length
                            ssb.append(tok.verbEnding)
                            ssb.setSpan(
                                ForegroundColorSpan(Color.parseColor("#F472B6")),
                                startEnd, ssb.length,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            ssb.setSpan(
                                StyleSpan(Typeface.BOLD),
                                startEnd, ssb.length,
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            text = ssb
                        } else {
                            text = tok.raw
                            setTextColor(Color.parseColor("#FBBF24"))
                            setTypeface(null, Typeface.BOLD)
                        }
                    }
                    TokenKind.PREP -> {
                        text = tok.raw
                        setTextColor(Color.parseColor("#A78BFA"))
                    }
                    TokenKind.OTHER -> {
                        text = tok.raw
                        setTextColor(Color.parseColor("#F1F5F9"))
                    }
                }
            }

            // Single tap speaks the word
            setOnClickListener {
                val speak = if (tok.artikel.isNotEmpty()) "${tok.artikel} ${tok.clean}" else tok.clean
                ttsHelper.speak(speak, 0.9f)
            }

            // Long press saves the exact word to Saved Vocabulary!
            setOnLongClickListener {
                if (onSaveItem != null && !isTrialBasic) {
                    val label = if (tok.artikel.isNotEmpty()) "${tok.artikel} ${tok.clean}" else tok.clean
                    onSaveItem(
                        ScanResult(
                            detectedLanguage = "de",
                            originalText = label,
                            translation = tok.meaningAr.ifBlank { tok.clean },
                            germanTtsText = label,
                            pronunciationIpa = "",
                            pronunciationAr = tok.pronunciationAr,
                            sentenceStructure = "",
                            grammarExplanation = ""
                        )
                    )
                    Toast.makeText(context, "${str.wordSaved} ($label)", Toast.LENGTH_SHORT).show()
                }
                true
            }
        }
    }

    fun artikelColor(artikel: String): Int {
        val clean = artikel.lowercase().trim()
        return when {
            clean.startsWith("der") -> Color.parseColor("#38BDF8")
            clean.startsWith("die") -> Color.parseColor("#FB7185")
            clean.startsWith("das") -> Color.parseColor("#34D399")
            else -> Color.parseColor("#FDE047")
        }
    }

    private fun roundedBox(fillColor: Int, strokeColor: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            setStroke(2, strokeColor)
            cornerRadius = radiusPx.toFloat()
        }
    }

    private fun solidPill(fillColor: Int, radiusPx: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = radiusPx.toFloat()
        }
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
