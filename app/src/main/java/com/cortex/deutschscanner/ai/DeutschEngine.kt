package com.cortex.deutschscanner.ai

import android.graphics.Bitmap
import com.cortex.deutschscanner.model.ArtikelItem
import com.cortex.deutschscanner.model.ExampleSentence
import com.cortex.deutschscanner.model.HighlightedToken
import com.cortex.deutschscanner.model.ScanResult
import com.cortex.deutschscanner.model.SentencePair
import com.cortex.deutschscanner.model.TokenKind
import com.cortex.deutschscanner.model.WordBreakdownItem
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object DeutschEngine {

    private fun containsArabic(text: String): Boolean {
        return text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' }
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        uiLang: String = "ar",
        isTrialBasic: Boolean = false
    ): Result<ScanResult> {
        return try {
            val extracted = recognizeTextOffline(bitmap).trim()
            if (extracted.isBlank()) {
                val msg = if (uiLang == "de") "Kein Text erkannt" else "لم يتم العثور على نص واضح"
                Result.failure(IllegalStateException(msg))
            } else {
                analyzeText(extracted, uiLang, isTrialBasic)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun recognizeTextOffline(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val cleaned = visionText.text
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (cont.isActive) cont.resume(cleaned)
            }
            .addOnFailureListener { err ->
                if (cont.isActive) cont.resumeWithException(err)
            }
    }

    suspend fun analyzeText(
        rawInput: String,
        uiLang: String = "ar",
        isTrialBasic: Boolean = false
    ): Result<ScanResult> = withContext(Dispatchers.IO) {
        try {
            val input = rawInput.trim()
            if (input.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException(if (uiLang == "de") "Leerer Text" else "النص فارغ"))
            }

            val isArabicInput = containsArabic(input)
            val targetLang = if (isArabicInput) "de" else "ar"

            // Full contextual translation (online primary + offline ML Kit fallback!)
            val fullTranslated = translateSmart(input, targetLang)
                ?: return@withContext Result.failure(
                    RuntimeException(
                        if (uiLang == "de") "Keine Verbindung. Lade das Offline-Paket in den Einstellungen."
                        else "لا يوجد اتصال — نزّل حزمة الأوفلاين من الإعدادات للترجمة بدون إنترنت."
                    )
                )

            val germanFull = if (isArabicInput) fullTranslated else input
            val arabicFull = if (isArabicInput) input else fullTranslated

            // Split into sentences for interlinear sentence-by-sentence view!
            val germanSentences = splitSentences(germanFull)
            val arabicSentences = if (germanSentences.size <= 1) {
                listOf(arabicFull)
            } else {
                // Translate sentence-by-sentence in a single contextual batch preserving exact alignment
                val batchBlock = germanSentences.joinToString("\n")
                val batchTrans = translateSmart(batchBlock, "ar")
                val splitTrans = batchTrans?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                if (splitTrans.size == germanSentences.size) {
                    splitTrans
                } else {
                    germanSentences.map { s -> translateSmart(s, "ar") ?: "" }
                }
            }

            // If Trial Mode: return clean sentence-by-sentence translation ONLY (no deep grammar/overlay/extras)
            if (isTrialBasic) {
                val simplePairs = germanSentences.mapIndexed { idx, deSent ->
                    val arSent = arabicSentences.getOrElse(idx) { "" }
                    val simpleTokens = deSent.split(Regex("\\s+")).filter { it.isNotBlank() }.map { raw ->
                        HighlightedToken(raw = raw, clean = raw, kind = TokenKind.OTHER)
                    }
                    SentencePair(german = deSent, arabic = arSent, tokens = simpleTokens)
                }
                return@withContext Result.success(
                    ScanResult(
                        detectedLanguage = if (isArabicInput) "ar" else "de",
                        originalText = input,
                        translation = fullTranslated,
                        germanTtsText = germanFull,
                        pronunciationIpa = "",
                        pronunciationAr = "",
                        sentenceStructure = "",
                        grammarExplanation = "",
                        sentences = simplePairs,
                        isTrialBasic = true
                    )
                )
            }

            // FULL PRO ANALYSIS:
            val pronAr = GermanPhonetics.toArabicSentence(germanFull)
            val pronIpa = GermanPhonetics.toIpaSentence(germanFull)
            val grammar = GermanGrammarAnalyzer.analyze(germanFull, uiLang)

            val allCleanTokens = germanFull.split(Regex("\\s+"))
                .map { it.replace(Regex("^[^\\p{L}ßäöüÄÖÜ-]+|[^\\p{L}ßäöüÄÖÜ-]+$"), "") }
                .filter { it.isNotBlank() }

            val uniqueForBatch = allCleanTokens.distinctBy { it.lowercase(Locale.GERMAN) }.take(28)
            val wordTranslations = batchTranslateWordsToArabic(uniqueForBatch)

            val artikelList = mutableListOf<ArtikelItem>()
            val seenNouns = mutableSetOf<String>()
            val nounCache = mutableMapOf<String, NounEntry?>()

            // Build color-coded sentence pairs with verb stem/ending highlighting!
            val sentencePairs = germanSentences.mapIndexed { sIdx, deSent ->
                val arSent = arabicSentences.getOrElse(sIdx) { "" }
                val rawParts = deSent.split(Regex("\\s+")).filter { it.isNotBlank() }
                val hTokens = rawParts.mapIndexed { wIdx, rawTok ->
                    val clean = rawTok.replace(Regex("^[^\\p{L}ßäöüÄÖÜ-]+|[^\\p{L}ßäöüÄÖÜ-]+$"), "")
                    val lower = clean.lowercase(Locale.GERMAN)
                    val meaning = wordTranslations[lower] ?: ""
                    val pronWord = if (clean.isNotEmpty()) GermanPhonetics.toArabicWord(clean) else ""

                    val isPrep = lower in GermanDictionary.prepositions
                    val isVerb = clean.isNotEmpty() && !isPrep && GermanDictionary.isLikelyVerb(clean, wIdx)
                    val isNoun = clean.isNotEmpty() && !isPrep && !isVerb &&
                        ((wIdx > 0 && clean.first().isUpperCase()) || (rawParts.size <= 2 && clean.first().isUpperCase()))

                    var artikelStr = ""
                    var pluralStr = ""
                    var verbStem = ""
                    var verbEnding = ""

                    val kind = when {
                        isVerb -> {
                            val pair = GermanDictionary.splitVerbEnding(rawTok)
                            verbStem = pair.first
                            verbEnding = pair.second
                            TokenKind.VERB
                        }
                        isNoun -> {
                            val entry = nounCache.getOrPut(lower) {
                                GermanDictionary.lookupNoun(clean, meaning, allowOnline = seenNouns.size < 6)
                            }
                            if (entry != null) {
                                artikelStr = entry.artikel
                                pluralStr = entry.plural
                                if (seenNouns.add(lower)) {
                                    artikelList.add(
                                        ArtikelItem(
                                            word = clean,
                                            artikel = entry.artikel,
                                            plural = entry.plural,
                                            meaningAr = entry.meaningAr.ifBlank { meaning },
                                            note = entry.note
                                        )
                                    )
                                }
                            }
                            TokenKind.NOUN
                        }
                        isPrep -> TokenKind.PREP
                        else -> TokenKind.OTHER
                    }

                    HighlightedToken(
                        raw = rawTok,
                        clean = clean.ifEmpty { rawTok },
                        kind = kind,
                        verbStem = verbStem,
                        verbEnding = verbEnding,
                        artikel = artikelStr,
                        plural = pluralStr,
                        meaningAr = meaning,
                        pronunciationAr = pronWord
                    )
                }
                SentencePair(german = deSent, arabic = arSent, tokens = hTokens)
            }

            // Word breakdown (top 20 unique meaningful tokens)
            val wordBreakdown = mutableListOf<WordBreakdownItem>()
            val seenBreakdown = mutableSetOf<String>()
            for (sp in sentencePairs) {
                for (tk in sp.tokens) {
                    val low = tk.clean.lowercase(Locale.GERMAN)
                    if (tk.clean.length < 2 || !seenBreakdown.add(low)) continue
                    if (wordBreakdown.size >= 20) break
                    val rolePair = grammar.tokenRoles[low] ?: (if (uiLang == "de") "Wort" else "كلمة") to "Satzglied"
                    val posStr = when (tk.kind) {
                        TokenKind.NOUN -> if (uiLang == "de") "Nomen" else "اسم (Nomen)"
                        TokenKind.VERB -> if (tk.verbEnding.isNotEmpty()) {
                            if (uiLang == "de") "Verb (-${tk.verbEnding})" else "فعل (تصريف -${tk.verbEnding})"
                        } else {
                            if (uiLang == "de") "Verb" else "فعل"
                        }
                        TokenKind.PREP -> rolePair.first
                        TokenKind.OTHER -> rolePair.first
                    }
                    wordBreakdown.add(
                        WordBreakdownItem(
                            german = tk.clean,
                            artikel = tk.artikel,
                            pos = posStr,
                            grammarRole = rolePair.second,
                            baseForm = if (tk.artikel.isNotEmpty()) "${tk.artikel} ${tk.clean}" else "",
                            pronunciationAr = tk.pronunciationAr,
                            meaningAr = tk.meaningAr.ifBlank { "—" }
                        )
                    )
                }
            }

            val mainKeyword = artikelList.firstOrNull()?.word
                ?: allCleanTokens.maxByOrNull { it.length }
                ?: germanFull
            val examples = fetchTatoebaExamples(mainKeyword, germanSentences.firstOrNull() ?: germanFull, arabicSentences.firstOrNull() ?: arabicFull)

            Result.success(
                ScanResult(
                    detectedLanguage = if (isArabicInput) "ar" else "de",
                    originalText = input,
                    translation = fullTranslated,
                    germanTtsText = germanFull,
                    pronunciationIpa = pronIpa,
                    pronunciationAr = pronAr,
                    sentenceStructure = grammar.sentenceStructure,
                    grammarExplanation = grammar.explanation,
                    sentences = sentencePairs,
                    artikelList = artikelList,
                    wordBreakdown = wordBreakdown,
                    examples = examples,
                    isTrialBasic = false
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun splitSentences(text: String): List<String> {
        val normalized = text.replace(Regex("\\r\\n|\\r"), "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        val raw = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < normalized.length) {
            val ch = normalized[i]
            sb.append(ch)
            val isEndPunct = ch == '.' || ch == '!' || ch == '?' || ch == ';' || ch == '\n'
            if (isEndPunct) {
                val cur = sb.toString().trim()
                val nextIsSpaceOrEnd = (i + 1 >= normalized.length) || normalized[i + 1].isWhitespace()
                val isAbbrev = cur.endsWith("z.B.") || cur.endsWith("bzw.") || cur.endsWith("Dr.") ||
                    cur.endsWith("Nr.") || cur.endsWith("ca.") || cur.endsWith("d.h.") ||
                    Regex("\\b\\d+\\.$").containsMatchIn(cur)
                if (nextIsSpaceOrEnd && !isAbbrev && cur.length >= 2) {
                    raw.add(cur)
                    sb.clear()
                }
            }
            i++
        }
        val tail = sb.toString().trim()
        if (tail.isNotEmpty()) raw.add(tail)
        return raw.ifEmpty { listOf(normalized) }
    }

    private suspend fun translateSmart(text: String, targetLang: String): String? {
        // 1. Contextual online Google GTX
        val online = translateGoogleGtx(text, targetLang)
        if (!online.isNullOrBlank()) return online
        // 2. Online MyMemory backup
        val backup = translateMyMemory(text, targetLang)
        if (!backup.isNullOrBlank()) return backup
        // 3. Offline ML Kit On-Device Neural Translation fallback!
        return OfflineTranslator.translateOffline(text, toGerman = (targetLang == "de"))
    }

    private fun translateGoogleGtx(text: String, targetLang: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val q = URLEncoder.encode(text, "UTF-8")
            val endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$q"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONArray(body)
            val sentences = arr.optJSONArray(0) ?: return null
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i)?.optString(0, "") ?: ""
                sb.append(seg)
            }
            sb.toString().trim().ifEmpty { null }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun translateMyMemory(text: String, targetLang: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val pair = if (targetLang == "de") "ar|de" else "de|ar"
            val q = URLEncoder.encode(text, "UTF-8")
            val endpoint = "https://api.mymemory.translated.net/get?q=$q&langpair=$pair"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("User-Agent", "DeutschScannerAndroid/3.0")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(body).optJSONObject("responseData")?.optString("translatedText", "")?.trim()?.ifEmpty { null }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun batchTranslateWordsToArabic(tokens: List<String>): Map<String, String> {
        if (tokens.isEmpty()) return emptyMap()
        val joined = tokens.joinToString("\n")
        val translatedBlock = translateSmart(joined, "ar") ?: return emptyMap()
        val lines = translatedBlock.split("\n").map { it.trim() }
        val map = mutableMapOf<String, String>()
        tokens.forEachIndexed { idx, tok ->
            if (idx < lines.size && lines[idx].isNotEmpty()) {
                map[tok.lowercase(Locale.GERMAN)] = lines[idx]
            }
        }
        return map
    }

    private fun fetchTatoebaExamples(keyword: String, fallbackDe: String, fallbackAr: String): List<ExampleSentence> {
        var conn: HttpURLConnection? = null
        val out = mutableListOf<ExampleSentence>()
        try {
            val q = URLEncoder.encode(keyword, "UTF-8")
            val url = "https://tatoeba.org/en/api_v0/search?from=deu&to=ara&query=$q&sort=relevance"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("User-Agent", "DeutschScannerAndroid/3.0")
            }
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val results = JSONObject(body).optJSONArray("results")
                if (results != null) {
                    for (i in 0 until minOf(2, results.length())) {
                        val item = results.optJSONObject(i) ?: continue
                        val de = item.optString("text", "").trim()
                        val transArr = item.optJSONArray("translations")
                        var ar = ""
                        if (transArr != null) {
                            for (j in 0 until transArr.length()) {
                                val group = transArr.optJSONArray(j) ?: continue
                                for (k in 0 until group.length()) {
                                    val tObj = group.optJSONObject(k) ?: continue
                                    if (tObj.optString("lang") == "ara") {
                                        ar = tObj.optString("text", "").trim()
                                        break
                                    }
                                }
                                if (ar.isNotEmpty()) break
                            }
                        }
                        if (de.isNotEmpty() && ar.isNotEmpty()) {
                            out.add(ExampleSentence(de, ar, GermanPhonetics.toArabicSentence(de)))
                        }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
        if (out.isEmpty()) {
            out.add(ExampleSentence(fallbackDe, fallbackAr, GermanPhonetics.toArabicSentence(fallbackDe)))
        }
        return out
    }
}
