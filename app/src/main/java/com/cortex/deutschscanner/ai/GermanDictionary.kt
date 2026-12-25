package com.cortex.deutschscanner.ai

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class NounEntry(
    val artikel: String,
    val plural: String,
    val meaningAr: String,
    val note: String = ""
)

object GermanDictionary {

    private val localNouns: Map<String, NounEntry> = mapOf(
        "mann" to NounEntry("der", "die Männer", "رجل"),
        "frau" to NounEntry("die", "die Frauen", "امرأة / سيدة"),
        "kind" to NounEntry("das", "die Kinder", "طفل"),
        "haus" to NounEntry("das", "die Häuser", "منزل"),
        "krankenhaus" to NounEntry("das", "die Krankenhäuser", "مستشفى"),
        "arzt" to NounEntry("der", "die Ärzte", "طبيب"),
        "ärztin" to NounEntry("die", "die Ärztinnen", "طبيبة"),
        "patient" to NounEntry("der", "die Patienten", "مريض"),
        "patientin" to NounEntry("die", "die Patientinnen", "مريضة"),
        "termin" to NounEntry("der", "die Termine", "موعد"),
        "auto" to NounEntry("das", "die Autos", "سيارة"),
        "polizei" to NounEntry("die", "—", "الشرطة"),
        "unfall" to NounEntry("der", "die Unfälle", "حادث"),
        "unfallursache" to NounEntry("die", "die Unfallursachen", "سبب الحادث"),
        "ursache" to NounEntry("die", "die Ursachen", "سبب"),
        "verletzung" to NounEntry("die", "die Verletzungen", "إصابة"),
        "verletzungen" to NounEntry("die", "die Verletzungen", "إصابات (جمع)"),
        "bergung" to NounEntry("die", "die Bergungen", "إنقاذ / انتشال"),
        "fahrerin" to NounEntry("die", "die Fahrerinnen", "سائقة"),
        "fahrer" to NounEntry("der", "die Fahrer", "سائق"),
        "eltern" to NounEntry("die", "die Eltern", "الوالدان (جمع)"),
        "weg" to NounEntry("der", "die Wege", "طريق"),
        "restaurant" to NounEntry("das", "die Restaurants", "مطعم"),
        "angabe" to NounEntry("die", "die Angaben", "إفادة / بيان"),
        "angaben" to NounEntry("die", "die Angaben", "إفادات / بيانات"),
        "anweisung" to NounEntry("die", "die Anweisungen", "تعليمة / توجيه"),
        "anweisungen" to NounEntry("die", "die Anweisungen", "تعليمات / توجيهات"),
        "navigationssystem" to NounEntry("das", "die Navigationssysteme", "نظام الملاحة"),
        "navigationssystems" to NounEntry("das", "die Navigationssysteme", "نظام الملاحة (Genitiv)"),
        "abend" to NounEntry("der", "die Abende", "مساء"),
        "mensch" to NounEntry("der", "die Menschen", "إنسان"),
        "menschen" to NounEntry("die", "die Menschen", "أشخاص / بشر"),
        "alter" to NounEntry("das", "—", "عمر / سن"),
        "alters" to NounEntry("das", "—", "عمر (Genitiv)"),
        "see" to NounEntry("der", "die Seen", "بحيرة"),
        "schule" to NounEntry("die", "die Schulen", "مدرسة"),
        "universität" to NounEntry("die", "die Universitäten", "جامعة"),
        "buch" to NounEntry("das", "die Bücher", "كتاب"),
        "zeit" to NounEntry("die", "die Zeiten", "وقت"),
        "tag" to NounEntry("der", "die Tage", "يوم"),
        "nacht" to NounEntry("die", "die Nächte", "ليل"),
        "morgen" to NounEntry("der", "die Morgen", "صباح"),
        "jahr" to NounEntry("das", "die Jahre", "سنة"),
        "monat" to NounEntry("der", "die Monate", "شهر"),
        "woche" to NounEntry("die", "die Wochen", "أسبوع"),
        "stunde" to NounEntry("die", "die Stunden", "ساعة"),
        "wasser" to NounEntry("das", "—", "ماء"),
        "brot" to NounEntry("das", "die Brote", "خبز"),
        "kaffee" to NounEntry("der", "die Kaffees", "قهوة"),
        "geld" to NounEntry("das", "die Gelder", "مال"),
        "arbeit" to NounEntry("die", "die Arbeiten", "عمل"),
        "beruf" to NounEntry("der", "die Berufe", "مهنة"),
        "stadt" to NounEntry("die", "die Städte", "مدينة"),
        "land" to NounEntry("das", "die Länder", "بلد"),
        "straße" to NounEntry("die", "die Straßen", "شارع"),
        "zug" to NounEntry("der", "die Züge", "قطار"),
        "sprache" to NounEntry("die", "die Sprachen", "لغة"),
        "wort" to NounEntry("das", "die Wörter", "كلمة"),
        "satz" to NounEntry("der", "die Sätze", "جملة"),
        "frage" to NounEntry("die", "die Fragen", "سؤال"),
        "antwort" to NounEntry("die", "die Antworten", "إجابة"),
        "problem" to NounEntry("das", "die Probleme", "مشكلة"),
        "lösung" to NounEntry("die", "die Lösungen", "حل"),
        "freund" to NounEntry("der", "die Freunde", "صديق"),
        "familie" to NounEntry("die", "die Familien", "عائلة"),
        "herz" to NounEntry("das", "die Herzen", "قلب"),
        "kopf" to NounEntry("der", "die Köpfe", "رأس"),
        "hand" to NounEntry("die", "die Hände", "يد"),
        "schmerz" to NounEntry("der", "die Schmerzen", "ألم"),
        "medikament" to NounEntry("das", "die Medikamente", "دواء"),
        "prüfung" to NounEntry("die", "die Prüfungen", "امتحان"),
        "leben" to NounEntry("das", "die Leben", "حياة"),
        "welt" to NounEntry("die", "die Welten", "عالم"),
        "name" to NounEntry("der", "die Namen", "اسم"),
        "menschlichkeit" to NounEntry("die", "—", "إنسانية"),
        "hilfe" to NounEntry("die", "die Hilfen", "مساعدة")
    )

    val knownVerbs: Set<String> = setOf(
        "bin", "bist", "ist", "sind", "seid", "war", "warst", "waren", "wart", "sein", "gewesen",
        "habe", "hast", "hat", "haben", "habt", "hatte", "hattest", "hatten", "gehabt",
        "werde", "wirst", "wird", "werden", "werdet", "wurde", "wurdest", "wurden", "worden",
        "kann", "kannst", "können", "könnt", "konnte", "konnten",
        "muss", "musst", "müssen", "müsst", "musste", "mussten",
        "will", "willst", "wollen", "wollt", "wollte", "wollten",
        "soll", "sollst", "sollen", "sollt", "sollte", "sollten",
        "darf", "darfst", "dürfen", "dürft", "durfte", "durften",
        "mag", "magst", "mögen", "möchte", "möchtest", "möchten",
        "gehe", "gehst", "geht", "gehen", "ging", "gingen", "gegangen",
        "komme", "kommst", "kommt", "kommen", "kam", "kamen", "gekommen",
        "mache", "machst", "macht", "machen", "machte", "gemacht",
        "sehe", "siehst", "sieht", "sehen", "sah", "gesehen",
        "gebe", "gibst", "gibt", "geben", "gab", "gegeben",
        "nehme", "nimmst", "nimmt", "nehmen", "nahm", "genommen",
        "spreche", "sprichst", "spricht", "sprechen", "sprach", "gesprochen",
        "lerne", "lernst", "lernt", "lernen", "lernte", "gelernt",
        "arbeite", "arbeitest", "arbeitet", "arbeiten", "arbeitete", "gearbeitet",
        "versank", "versinken", "starb", "sterben", "gestorben",
        "reanimiert", "reanimieren", "gebracht", "bringen", "brachte",
        "befreien", "befreite", "befreit", "erlitt", "erleiden", "erlitten",
        "folgte", "folgen", "folgt", "gefolgt", "ermittelt", "ermitteln", "ermittelte",
        "bleibt", "bleiben", "blieb", "geblieben", "findet", "finden", "fand", "gefunden",
        "denkt", "denken", "dachte", "gedacht", "weiß", "wissen", "wusste", "gewusst",
        "fährt", "fahren", "fuhr", "gefahren", "liest", "lesen", "las", "gelesen",
        "schreibt", "schreiben", "schrieb", "geschrieben", "hilft", "helfen", "half", "geholfen",
        "braucht", "brauchen", "brauchte", "gebraucht", "fragt", "fragen", "fragte", "gefragt",
        "sagt", "sagen", "sagte", "gesagt", "spielt", "spielen", "spielte", "gespielt",
        "kauft", "kaufen", "kaufte", "gekauft", "wohnt", "wohnen", "wohnte", "gewohnt",
        "liebt", "lieben", "liebte", "geliebt", "lebt", "leben", "lebte", "gelebt",
        "trinkt", "trinken", "trank", "getrunken", "isst", "essen", "aß", "gegessen"
    )

    val prepositions: Set<String> = setOf(
        "am", "im", "ins", "ans", "zum", "zur", "vom", "beim",
        "in", "an", "auf", "unter", "über", "vor", "hinter", "neben", "zwischen",
        "mit", "nach", "bei", "seit", "von", "zu", "aus", "gegenüber",
        "für", "durch", "gegen", "ohne", "um", "bis", "entlang",
        "wegen", "trotz", "während", "statt"
    )

    fun isLikelyVerb(word: String, indexInSentence: Int): Boolean {
        val lower = word.lowercase(Locale.GERMAN)
        if (lower in knownVerbs) return true
        if (word.first().isUpperCase() && indexInSentence > 0) return false
        if (lower in prepositions) return false
        if (lower in setOf("der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem", "einer", "eines",
                "und", "oder", "aber", "denn", "weil", "dass", "wenn", "als", "ob", "nicht", "kein", "keine", "sich",
                "ich", "du", "er", "sie", "es", "wir", "ihr", "ihren", "ihres", "seinen", "meinen", "deinen",
                "etwa", "selbst", "leichte", "ersten", "eigenen", "ähnlichen", "drei", "zwei", "vier", "fünf")) {
            return false
        }
        // Heuristic: German finite verbs at position 1 or end of clause ending in -en, -te, -ten, -tet, -st, -t
        if (lower.length >= 4 && (lower.endsWith("ieren") || lower.endsWith("iert") ||
                lower.endsWith("tet") || lower.endsWith("ten") || lower.endsWith("te") ||
                (indexInSentence == 1 && (lower.endsWith("t") || lower.endsWith("st") || lower.endsWith("en"))))) {
            return true
        }
        return false
    }

    fun splitVerbEnding(word: String): Pair<String, String> {
        val lower = word.lowercase(Locale.GERMAN)
        val endings = listOf("test", "ten", "tet", "est", "end", "te", "st", "en", "et", "t", "e")
        for (end in endings) {
            if (lower.length > end.length + 2 && lower.endsWith(end)) {
                val splitIdx = word.length - end.length
                return word.substring(0, splitIdx) to word.substring(splitIdx)
            }
        }
        return word to ""
    }

    fun lookupNoun(word: String, fallbackMeaningAr: String = "", allowOnline: Boolean = true): NounEntry? {
        val clean = word.replace(Regex("[^\\p{L}ßäöüÄÖÜ-]"), "")
        if (clean.length < 2) return null
        val lower = clean.lowercase(Locale.GERMAN)

        localNouns[lower]?.let { return it }

        if (allowOnline) {
            fetchFromWiktionary(clean)?.let { wiki ->
                return if (wiki.meaningAr.isBlank()) wiki.copy(meaningAr = fallbackMeaningAr) else wiki
            }
        }

        val guessed = guessGenderBySuffix(lower)
        if (guessed != null) {
            return NounEntry(guessed.first, "", fallbackMeaningAr, guessed.second)
        }
        return null
    }

    private fun fetchFromWiktionary(word: String): NounEntry? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(word, "UTF-8")
            val url = "https://de.wiktionary.org/w/api.php?action=query&prop=revisions&rvprop=content&rvslots=main&format=json&titles=$encoded"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", "DeutschScannerAndroid/3.0")
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return null
            val key = pages.keys().asSequence().firstOrNull() ?: return null
            if (key == "-1") return null
            val page = pages.optJSONObject(key) ?: return null
            val revs = page.optJSONArray("revisions") ?: return null
            val content = revs.optJSONObject(0)?.optJSONObject("slots")?.optJSONObject("main")?.optString("*", "") ?: return null

            val genderMatch = Regex("\\|Genus\\s*=\\s*([mfn])").find(content)
                ?: Regex("\\{\\{([mfn])\\}\\}").find(content)
            val artikel = when (genderMatch?.groupValues?.getOrNull(1)) {
                "m" -> "der"
                "f" -> "die"
                "n" -> "das"
                else -> return null
            }
            val pluralMatch = Regex("\\|Nominativ Plural\\s*=\\s*([^\\n|{}]+)").find(content)
            val pluralRaw = pluralMatch?.groupValues?.getOrNull(1)?.trim() ?: ""
            val plural = if (pluralRaw.isNotEmpty() && pluralRaw != "—") "die $pluralRaw" else ""
            NounEntry(artikel, plural, "", "Wiktionary")
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun guessGenderBySuffix(lower: String): Pair<String, String>? {
        val fem = listOf("ung", "heit", "keit", "schaft", "tion", "sion", "tät", "ik", "ie", "ur", "in", "ei")
        for (s in fem) if (lower.endsWith(s) && lower.length > s.length + 1) return "die" to "-$s → die"
        val neut = listOf("chen", "lein", "ment", "tum", "um", "ma")
        for (s in neut) if (lower.endsWith(s) && lower.length > s.length + 1) return "das" to "-$s → das"
        val masc = listOf("ling", "ismus", "or", "ist", "ent", "ant", "er")
        for (s in masc) if (lower.endsWith(s) && lower.length > s.length + 2) return "der" to "-$s → der"
        return null
    }
}
