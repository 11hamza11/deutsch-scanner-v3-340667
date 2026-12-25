package com.cortex.deutschscanner.ai

import java.util.Locale

object GermanPhonetics {

    fun toArabicSentence(german: String): String {
        return german.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { toArabicWord(it) }
    }

    fun toArabicWord(rawWord: String): String {
        val clean = rawWord.replace(Regex("[^\\p{L}ßäöüÄÖÜ]"), "")
        if (clean.isEmpty()) return ""
        val w = clean.lowercase(Locale.GERMAN)
        val sb = StringBuilder()
        var i = 0
        while (i < w.length) {
            val rem = w.substring(i)
            when {
                rem.startsWith("sch") -> { sb.append("ش"); i += 3 }
                rem.startsWith("tsch") -> { sb.append("تش"); i += 4 }
                rem.startsWith("chs") -> { sb.append("كس"); i += 3 }
                rem.startsWith("ck") -> { sb.append("ك"); i += 2 }
                rem.startsWith("tz") -> { sb.append("تس"); i += 2 }
                rem.startsWith("pf") -> { sb.append("بف"); i += 2 }
                rem.startsWith("ph") -> { sb.append("ف"); i += 2 }
                rem.startsWith("qu") -> { sb.append("كف"); i += 2 }
                rem.startsWith("ei") || rem.startsWith("ai") -> { sb.append("آي"); i += 2 }
                rem.startsWith("eu") || rem.startsWith("äu") -> { sb.append("أوي"); i += 2 }
                rem.startsWith("ie") -> { sb.append("إي"); i += 2 }
                rem.startsWith("au") -> { sb.append("أو"); i += 2 }
                rem.startsWith("ch") -> {
                    val prev = if (i > 0) w[i - 1] else ' '
                    if (prev in listOf('a', 'o', 'u')) sb.append("خ") else sb.append("ش")
                    i += 2
                }
                i == 0 && rem.startsWith("sp") -> { sb.append("شب"); i += 2 }
                i == 0 && rem.startsWith("st") -> { sb.append("شت"); i += 2 }
                rem.startsWith("ig") && i + 2 == w.length -> { sb.append("يش"); i += 2 }
                rem.startsWith("er") && i + 2 == w.length -> { sb.append("آ"); i += 2 }
                rem.startsWith("en") && i + 2 == w.length -> { sb.append("ِن"); i += 2 }
                rem.startsWith("ng") -> { sb.append("نغ"); i += 2 }
                else -> {
                    val c = w[i]
                    when (c) {
                        'a' -> sb.append(if (i == 0) "آ" else "ا")
                        'ä' -> sb.append("إيه")
                        'b' -> sb.append("ب")
                        'c' -> sb.append("ك")
                        'd' -> sb.append("د")
                        'e' -> sb.append(if (i == w.length - 1) "ِه" else "ي")
                        'f' -> sb.append("ف")
                        'g' -> sb.append("غ")
                        'h' -> {
                            val prev = if (i > 0) w[i - 1] else ' '
                            if (i == 0 || prev !in listOf('a', 'e', 'i', 'o', 'u', 'ä', 'ö', 'ü')) sb.append("ه")
                        }
                        'i' -> sb.append("إي")
                        'j' -> sb.append("ي")
                        'k' -> sb.append("ك")
                        'l' -> sb.append("ل")
                        'm' -> sb.append("م")
                        'n' -> sb.append("ن")
                        'o' -> sb.append("و")
                        'ö' -> sb.append("أو")
                        'p' -> sb.append("ب")
                        'r' -> sb.append("ر")
                        's' -> {
                            val next = if (i + 1 < w.length) w[i + 1] else ' '
                            if (next in listOf('a', 'e', 'i', 'o', 'u', 'ä', 'ö', 'ü') && i == 0) sb.append("ز")
                            else sb.append("س")
                        }
                        'ß' -> sb.append("س")
                        't' -> sb.append("ت")
                        'u' -> sb.append("أو")
                        'ü' -> sb.append("أوي")
                        'v' -> sb.append("ف")
                        'w' -> sb.append("ف")
                        'x' -> sb.append("كس")
                        'y' -> sb.append("ي")
                        'z' -> sb.append("تس")
                    }
                    i++
                }
            }
        }
        return sb.toString()
    }

    fun toIpaSentence(german: String): String {
        val inner = german.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { toIpaWord(it) }
        return "/$inner/"
    }

    private fun toIpaWord(rawWord: String): String {
        val w = rawWord.replace(Regex("[^\\p{L}ßäöüÄÖÜ]"), "").lowercase(Locale.GERMAN)
        if (w.isEmpty()) return ""
        return w
            .replace("sch", "ʃ")
            .replace("ch", "ç")
            .replace("ei", "aɪ")
            .replace("eu", "ɔʏ")
            .replace("äu", "ɔʏ")
            .replace("ie", "iː")
            .replace("au", "aʊ")
            .replace("ä", "ɛ")
            .replace("ö", "ø")
            .replace("ü", "y")
            .replace("ß", "s")
            .replace("z", "ts")
            .replace("w", "v")
            .replace("v", "f")
            .replace("j", "j")
            .replace("r", "ʁ")
    }
}
