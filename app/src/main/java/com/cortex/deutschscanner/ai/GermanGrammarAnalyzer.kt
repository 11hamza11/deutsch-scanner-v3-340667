package com.cortex.deutschscanner.ai

import java.util.Locale

data class GrammarAnalysis(
    val sentenceStructure: String,
    val explanation: String,
    val tokenRoles: Map<String, Pair<String, String>>
)

object GermanGrammarAnalyzer {

    private val subordinatingConjunctions = setOf(
        "weil", "dass", "obwohl", "wenn", "als", "ob", "damit", "bevor", "nachdem", "während", "falls", "sobald", "seitdem"
    )
    private val modalVerbs = setOf(
        "kann", "kannst", "können", "könnt", "konnte", "konnten",
        "muss", "musst", "müssen", "müsst", "musste", "mussten",
        "will", "willst", "wollen", "wollt", "wollte", "wollten",
        "soll", "sollst", "sollen", "sollt", "sollte", "sollten",
        "darf", "darfst", "dürfen", "dürft", "durfte", "durften",
        "mag", "magst", "mögen", "möchte", "möchtest", "möchten"
    )
    private val wWords = setOf(
        "wer", "was", "wo", "wohin", "woher", "wann", "warum", "wie", "welche", "welcher", "welches"
    )
    private val akkPreps = setOf("für", "durch", "gegen", "ohne", "um", "bis", "entlang")
    private val datPreps = setOf("mit", "nach", "bei", "seit", "von", "zu", "aus", "zum", "zur", "vom", "beim")
    private val wechselPreps = setOf("in", "an", "auf", "unter", "über", "vor", "hinter", "neben", "zwischen", "im", "ins", "am", "ans")
    private val genPreps = setOf("wegen", "trotz", "während", "statt")
    private val pronouns = setOf(
        "ich", "du", "er", "sie", "es", "wir", "ihr",
        "mich", "dich", "ihn", "uns", "euch", "sich",
        "mir", "dir", "ihm", "ihnen", "mein", "dein", "sein", "ihr", "ihren", "ihres", "unser"
    )

    fun analyze(germanSentence: String, uiLang: String = "ar"): GrammarAnalysis {
        val isDe = uiLang == "de"
        val rawTokens = germanSentence.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val cleanTokens = rawTokens.map { it.replace(Regex("[^\\p{L}ßäöüÄÖÜ-]"), "") }.filter { it.isNotBlank() }
        val lowerTokens = cleanTokens.map { it.lowercase(Locale.GERMAN) }

        val notes = mutableListOf<String>()
        val roles = mutableMapOf<String, Pair<String, String>>()

        val isQuestion = germanSentence.trim().endsWith("?")
        val firstLower = lowerTokens.firstOrNull() ?: ""
        val hasSubordinate = lowerTokens.any { it in subordinatingConjunctions }

        val structure = when {
            isQuestion && firstLower in wWords ->
                if (isDe) "W-Frage (W-Wort + Verb Pos. 2)" else "جملة استفهامية (W-Frage) — الفعل بالمركز الثاني"
            isQuestion ->
                if (isDe) "Ja/Nein-Frage (Verb Pos. 1)" else "سؤال بنعم/لا (Ja/Nein-Frage) — الفعل بالمركز الأول"
            hasSubordinate ->
                if (isDe) "Hauptsatz + Nebensatz (Verb am Ende)" else "جملة مركبة (Hauptsatz + Nebensatz) — الفعل بنهاية الجملة الفرعية"
            else ->
                if (isDe) "Aussagesatz (V2-Regel)" else "جملة خبرية (V2) — الفعل المصرف بالمركز الثاني"
        }

        // Detect Präteritum / Passiv / Perfekt / Modal
        if (lowerTokens.any { it in setOf("wurde", "wurden", "wird", "werden") }) {
            notes.add(
                if (isDe) "• Passiv (Vorgangspassiv): werden/wurde + Partizip II."
                else "• مبني للمجهول (Passiv): باستخدام werden/wurde مع التصريف الثالث Partizip II."
            )
        }
        val modalFound = lowerTokens.firstOrNull { it in modalVerbs }
        if (modalFound != null) {
            notes.add(
                if (isDe) "• Modalverb ($modalFound): Verb im Infinitiv steht am Satzende."
                else "• فعل ناقص ($modalFound): يُصرَّف بالمركز الثاني ويأتي الفعل الأساسي بالمصدر في نهاية الجملة."
            )
        }
        if (lowerTokens.any { it in setOf("versank", "starb", "erlitt", "war", "waren", "hatte", "hatten", "folgte", "konnte", "ging", "kam") }) {
            notes.add(
                if (isDe) "• Präteritum (Vergangenheit): typisch für Berichte und Nachrichten."
                else "• زمن الماضي البسيط (Präteritum): شائع في الأخبار والرواية (مثل: war / konnte / starb / folgte)."
            )
        }
        val hasPartizip = lowerTokens.any { (it.startsWith("ge") && (it.endsWith("t") || it.endsWith("en"))) || it.endsWith("iert") }
        if (hasPartizip && lowerTokens.any { it in setOf("habe", "hast", "hat", "haben", "bin", "bist", "ist", "sind") }) {
            notes.add(
                if (isDe) "• Perfekt: haben/sein + Partizip II am Ende."
                else "• زمن الماضي التام (Perfekt): الفعل المساعد haben/sein + التصريف الثالث."
            )
        }

        val usedAkk = lowerTokens.filter { it in akkPreps }.distinct()
        if (usedAkk.isNotEmpty()) {
            notes.add(
                if (isDe) "• Akkusativ-Präpositionen: ${usedAkk.joinToString(", ")}."
                else "• حروف جر تنصب المفعول (Akkusativ): ${usedAkk.joinToString("، ")}."
            )
        }
        val usedDat = lowerTokens.filter { it in datPreps }.distinct()
        if (usedDat.isNotEmpty()) {
            notes.add(
                if (isDe) "• Dativ-Präpositionen: ${usedDat.joinToString(", ")}."
                else "• حروف جر تجرّ الاسم (Dativ): ${usedDat.joinToString("، ")}."
            )
        }
        val usedWechsel = lowerTokens.filter { it in wechselPreps }.distinct()
        if (usedWechsel.isNotEmpty()) {
            notes.add(
                if (isDe) "• Wechselpräpositionen (${usedWechsel.joinToString(", ")}): Wohin? → Akkusativ | Wo? → Dativ."
                else "• حروف الجر المتغيرة (${usedWechsel.joinToString("، ")}): حركة ← Akkusativ | سكون ← Dativ."
            )
        }
        val usedGen = lowerTokens.filter { it in genPreps }.distinct()
        if (usedGen.isNotEmpty()) {
            notes.add(
                if (isDe) "• Genitiv-Präpositionen: ${usedGen.joinToString(", ")}."
                else "• حروف جر الإضافة (Genitiv): ${usedGen.joinToString("، ")}."
            )
        }

        cleanTokens.forEachIndexed { idx, tok ->
            val low = tok.lowercase(Locale.GERMAN)
            when {
                low in pronouns -> roles[low] = (if (isDe) "Pronomen" else "ضمير") to "Pronomen"
                low in modalVerbs -> roles[low] = (if (isDe) "Modalverb" else "فعل ناقص") to "Modalverb"
                low in subordinatingConjunctions -> roles[low] = (if (isDe) "Konjunktion" else "أداة ربط") to "Nebensatz"
                low in akkPreps -> roles[low] = (if (isDe) "Präposition" else "حرف جر") to "+ Akkusativ"
                low in datPreps -> roles[low] = (if (isDe) "Präposition" else "حرف جر") to "+ Dativ"
                low in wechselPreps -> roles[low] = (if (isDe) "Wechselpräp." else "حرف جر متغير") to "Akk / Dat"
                low in genPreps -> roles[low] = (if (isDe) "Präposition" else "حرف جر") to "+ Genitiv"
                low in setOf("der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem", "einer", "eines") ->
                    roles[low] = (if (isDe) "Artikel" else "أداة تعريف/تنكير") to "Artikel"
                GermanDictionary.isLikelyVerb(tok, idx) -> {
                    val (_, ending) = GermanDictionary.splitVerbEnding(tok)
                    val endNote = if (ending.isNotEmpty()) "-$ending" else "Verb"
                    roles[low] = (if (isDe) "Verb ($endNote)" else "فعل ($endNote)") to "Konjugation"
                }
                idx > 0 && tok.first().isUpperCase() -> roles[low] = (if (isDe) "Nomen" else "اسم") to "Nomen"
                else -> roles[low] = (if (isDe) "Wort" else "كلمة") to "Satzglied"
            }
        }

        val finalExp = if (notes.isEmpty()) {
            if (isDe) "• Standard-Wortstellung (V2): konjugiertes Verb an Position 2."
            else "• ترتيب ألماني قياسي (V2): الفعل المصرف يحتل المركز الثاني في الجملة."
        } else {
            notes.joinToString("\n")
        }

        return GrammarAnalysis(structure, finalExp, roles)
    }
}
