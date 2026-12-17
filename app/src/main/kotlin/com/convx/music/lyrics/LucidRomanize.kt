/**
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | https://github.com/Singh-prxj/Lucid/blob/main/LICENSE
 */
package com.convx.music.lyrics

/**
 * Hindi (Devanagari) and Punjabi (Gurmukhi) to Latin letters.
 * The old table gave every letter a fixed sound, so a consonant with no vowel mark lost its "a"
 * (कर came out as "kr"), and the Gurmukhi vowel bearers doubled up (ਆ came out as "aaa").
 * A consonant with no vowel sign now carries "a", except at the end of a word where Hindi and Punjabi drop it.
 */
object LucidRomanize {
    private val HI_CONS = mapOf(
        '\u0915' to "k", '\u0916' to "kh", '\u0917' to "g", '\u0918' to "gh", '\u0919' to "ng",
        '\u091A' to "ch", '\u091B' to "chh", '\u091C' to "j", '\u091D' to "jh", '\u091E' to "ny",
        '\u091F' to "t", '\u0920' to "th", '\u0921' to "d", '\u0922' to "dh", '\u0923' to "n",
        '\u0924' to "t", '\u0925' to "th", '\u0926' to "d", '\u0927' to "dh", '\u0928' to "n",
        '\u092A' to "p", '\u092B' to "ph", '\u092C' to "b", '\u092D' to "bh", '\u092E' to "m",
        '\u092F' to "y", '\u0930' to "r", '\u0932' to "l", '\u0933' to "l", '\u0935' to "v",
        '\u0936' to "sh", '\u0937' to "sh", '\u0938' to "s", '\u0939' to "h",
        '\u0958' to "q", '\u0959' to "kh", '\u095A' to "g", '\u095B' to "z",
        '\u095C' to "r", '\u095D' to "rh", '\u095E' to "f", '\u095F' to "y",
    )
    private val HI_NUKTA = mapOf(
        '\u0915' to "q", '\u0916' to "kh", '\u0917' to "g", '\u091C' to "z",
        '\u0921' to "r", '\u0922' to "rh", '\u092B' to "f", '\u092F' to "y",
    )
    private val HI_VOWEL = mapOf(
        '\u0905' to "a", '\u0906' to "aa", '\u0907' to "i", '\u0908' to "ee", '\u0909' to "u", '\u090A' to "oo",
        '\u090B' to "ri", '\u090F' to "e", '\u0910' to "ai", '\u0913' to "o", '\u0914' to "au", '\u0911' to "o",
    )
    private val HI_MATRA = mapOf(
        '\u093E' to "aa", '\u093F' to "i", '\u0940' to "ee", '\u0941' to "u", '\u0942' to "oo", '\u0943' to "ri",
        '\u0945' to "e", '\u0947' to "e", '\u0948' to "ai", '\u0949' to "o", '\u094B' to "o", '\u094C' to "au",
    )
    private val HI_MOD = mapOf('\u0902' to "n", '\u0901' to "n", '\u0903' to "h")

    private fun hiLetter(c: Char) = HI_CONS.containsKey(c) || HI_VOWEL.containsKey(c) || HI_MATRA.containsKey(c) ||
        HI_MOD.containsKey(c) || c == '\u093C' || c == '\u094D'

    fun hindi(text: String): String {
        val sb = StringBuilder(text.length + 8)
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            val cons = HI_CONS[c]
            if (cons != null) {
                var roman: String = cons
                i++
                if (i < n && text[i] == '\u093C') { roman = HI_NUKTA[c] ?: roman; i++ }
                sb.append(roman)
                val next = if (i < n) text[i] else null
                if (next == '\u094D') {
                    i++ // joined to the next consonant: no vowel
                } else if (next == null || !HI_MATRA.containsKey(next)) {
                    val wordEnd = next == null || !hiLetter(next)
                    if (!wordEnd) sb.append('a')
                }
                continue
            }
            val v = HI_VOWEL[c] ?: HI_MATRA[c] ?: HI_MOD[c]
            when {
                v != null -> sb.append(v)
                c in '\u0966'..'\u096F' -> sb.append('0' + (c - '\u0966'))
                c == '\u0950' -> sb.append("Om")
                c == '\u0964' -> sb.append('.')
                c == '\u0965' -> sb.append("..")
                c == '\u094D' || c == '\u093C' || c == '\u093D' || c == '\u200D' || c == '\u200C' -> {}
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString()
    }

    private val PA_CONS = mapOf(
        '\u0A38' to "s", '\u0A39' to "h", '\u0A15' to "k", '\u0A16' to "kh", '\u0A17' to "g", '\u0A18' to "gh",
        '\u0A19' to "ng", '\u0A1A' to "ch", '\u0A1B' to "chh", '\u0A1C' to "j", '\u0A1D' to "jh", '\u0A1E' to "ny",
        '\u0A1F' to "t", '\u0A20' to "th", '\u0A21' to "d", '\u0A22' to "dh", '\u0A23' to "n",
        '\u0A24' to "t", '\u0A25' to "th", '\u0A26' to "d", '\u0A27' to "dh", '\u0A28' to "n",
        '\u0A2A' to "p", '\u0A2B' to "ph", '\u0A2C' to "b", '\u0A2D' to "bh", '\u0A2E' to "m",
        '\u0A2F' to "y", '\u0A30' to "r", '\u0A32' to "l", '\u0A35' to "v", '\u0A5C' to "r",
        '\u0A33' to "l", '\u0A36' to "sh", '\u0A59' to "kh", '\u0A5A' to "g", '\u0A5B' to "z", '\u0A5E' to "f",
    )
    private val PA_NUKTA = mapOf(
        '\u0A38' to "sh", '\u0A16' to "kh", '\u0A17' to "g", '\u0A1C' to "z", '\u0A2B' to "f", '\u0A32' to "l",
    )
    // ੳ ਅ ੲ carry a vowel sign: they add no sound of their own then (ਅ + ਾ is "aa", not "aaa").
    private val PA_BEARER = mapOf('\u0A73' to "o", '\u0A05' to "a", '\u0A72' to "e")
    private val PA_VOWEL = mapOf(
        '\u0A06' to "aa", '\u0A07' to "i", '\u0A08' to "ee", '\u0A09' to "u", '\u0A0A' to "oo",
        '\u0A0F' to "e", '\u0A10' to "ai", '\u0A13' to "o", '\u0A14' to "au",
    )
    private val PA_SIGN = mapOf(
        '\u0A3E' to "aa", '\u0A3F' to "i", '\u0A40' to "ee", '\u0A41' to "u", '\u0A42' to "oo",
        '\u0A47' to "e", '\u0A48' to "ai", '\u0A4B' to "o", '\u0A4C' to "au",
    )
    private val PA_MOD = mapOf('\u0A70' to "n", '\u0A02' to "n", '\u0A03' to "h")

    private fun paLetter(c: Char) = PA_CONS.containsKey(c) || PA_BEARER.containsKey(c) || PA_VOWEL.containsKey(c) ||
        PA_SIGN.containsKey(c) || PA_MOD.containsKey(c) || c == '\u0A71' || c == '\u0A3C' || c == '\u0A4D'

    fun punjabi(text: String): String {
        val sb = StringBuilder(text.length + 8)
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (c == '\u0A71') { // addak doubles the next consonant
                val nextRoman = if (i + 1 < n) PA_CONS[text[i + 1]] else null
                if (nextRoman != null) sb.append(nextRoman[0])
                i++
                continue
            }
            val cons = PA_CONS[c]
            if (cons != null) {
                var roman: String = cons
                i++
                if (i < n && text[i] == '\u0A3C') { roman = PA_NUKTA[c] ?: roman; i++ }
                sb.append(roman)
                val next = if (i < n) text[i] else null
                if (next == '\u0A4D') {
                    i++
                } else if (next == null || !PA_SIGN.containsKey(next)) {
                    val wordEnd = next == null || !paLetter(next)
                    if (!wordEnd) sb.append('a')
                }
                continue
            }
            val bearer = PA_BEARER[c]
            if (bearer != null) {
                val next = if (i + 1 < n) text[i + 1] else null
                val sign = if (next != null) PA_SIGN[next] else null
                if (sign != null) { sb.append(sign); i += 2 } else { sb.append(bearer); i++ }
                continue
            }
            val v = PA_VOWEL[c] ?: PA_SIGN[c] ?: PA_MOD[c]
            when {
                v != null -> sb.append(v)
                c in '\u0A66'..'\u0A6F' -> sb.append('0' + (c - '\u0A66'))
                c == '\u0A74' -> sb.append("Ek Onkar")
                c == '\u0A4D' || c == '\u0A3C' || c == '\u200D' || c == '\u200C' -> {}
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString()
    }
}
