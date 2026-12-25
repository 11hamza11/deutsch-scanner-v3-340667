package com.cortex.deutschscanner.model

import org.json.JSONArray
import org.json.JSONObject

enum class TokenKind {
    NOUN, VERB, PREP, OTHER
}

data class HighlightedToken(
    val raw: String,
    val clean: String,
    val kind: TokenKind,
    val verbStem: String = "",
    val verbEnding: String = "",
    val artikel: String = "",
    val plural: String = "",
    val meaningAr: String = "",
    val pronunciationAr: String = ""
)

data class SentencePair(
    val german: String,
    val arabic: String,
    val tokens: List<HighlightedToken>
)

data class ArtikelItem(
    val word: String,
    val artikel: String,
    val plural: String,
    val meaningAr: String,
    val note: String
)

data class WordBreakdownItem(
    val german: String,
    val artikel: String,
    val pos: String,
    val grammarRole: String,
    val baseForm: String,
    val pronunciationAr: String,
    val meaningAr: String
)

data class ExampleSentence(
    val german: String,
    val arabic: String,
    val pronunciationAr: String
)

data class ScanResult(
    val id: String = System.currentTimeMillis().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val detectedLanguage: String,
    val originalText: String,
    val translation: String,
    val germanTtsText: String,
    val pronunciationIpa: String,
    val pronunciationAr: String,
    val sentenceStructure: String,
    val grammarExplanation: String,
    val sentences: List<SentencePair> = emptyList(),
    val artikelList: List<ArtikelItem> = emptyList(),
    val wordBreakdown: List<WordBreakdownItem> = emptyList(),
    val examples: List<ExampleSentence> = emptyList(),
    val isTrialBasic: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("timestamp", timestamp)
        put("detected_language", detectedLanguage)
        put("original_text", originalText)
        put("translation", translation)
        put("german_tts_text", germanTtsText)
        put("pronunciation_ipa", pronunciationIpa)
        put("pronunciation_ar", pronunciationAr)
        put("sentence_structure", sentenceStructure)
        put("grammar_explanation", grammarExplanation)
    }

    companion object {
        fun fromJson(obj: JSONObject): ScanResult {
            return ScanResult(
                id = obj.optString("id", System.currentTimeMillis().toString()),
                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                detectedLanguage = obj.optString("detected_language", "de"),
                originalText = obj.optString("original_text", ""),
                translation = obj.optString("translation", ""),
                germanTtsText = obj.optString("german_tts_text", ""),
                pronunciationIpa = obj.optString("pronunciation_ipa", ""),
                pronunciationAr = obj.optString("pronunciation_ar", ""),
                sentenceStructure = obj.optString("sentence_structure", ""),
                grammarExplanation = obj.optString("grammar_explanation", "")
            )
        }
    }
}
