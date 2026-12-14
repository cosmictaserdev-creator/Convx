/*
 * Lucid, a fork of Convx (C) 2026
 * Licensed under GPL-3.0 | https://github.com/Singh-prxj/Lucid/blob/main/LICENSE
 *
 * Devanagari fonts for the Dot lyric styles. The six bundled fonts (Katmandu, Noorisha, Ganga,
 * CV Bihani, Chandra Head, Annapurna) are legacy "Preeti"-layout fonts: they hold no Unicode
 * Devanagari, their glyphs sit on Latin keys. [Preeti.convert] turns Unicode Devanagari into those keys.
 */
package com.convx.music.ui.component

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.convx.music.R

class DevFont(val id: String, val label: String, res: Int, val missing: Set<Char>) {
    val family: FontFamily = FontFamily(Font(res))
}

object DevFonts {
    val all: List<DevFont> = listOf(
        DevFont("katmandu", "Katmandu", R.font.dev_katmandu, setOf('\u00e7')),
        DevFont("noorisha", "Noorisha", R.font.dev_noorisha, setOf('C', 'X', 'Z', '\u00a2', '\u00a3', '\u00a4', '\u00e7')),
        DevFont("ganga", "Ganga", R.font.dev_ganga, setOf('\u00a1', '\u00a2', '\u00a4', '\u00b4', '\u00d8', '\u00e7', '\u02da')),
        DevFont("cv_bihani", "CV Bihani", R.font.dev_cv_bihani, setOf('\u00a2', '\u00a4')),
        DevFont("chandra_head", "Chandra Head", R.font.dev_chandra_head, setOf('\u00a4', '\u02da')),
        DevFont("annapurna", "Annapurna", R.font.dev_annapurna, setOf('\u00aa', '\u00d8', '\u00e7', '\u02da')),
    )
    fun byId(id: String): DevFont = all.firstOrNull { it.id == id } ?: all[0]
    val ids: List<String> = all.map { it.id }
    fun label(id: String): String = byId(id).label
}

object Preeti {
    private const val HAL = '\u094D'
    private val FULL = mapOf<Char, String>('क' to "s", 'ख' to "v", 'ग' to "u", 'घ' to "3", 'ङ' to "ª", 'च' to "r", 'छ' to "5", 'ज' to "h", 'झ' to "´", 'ञ' to "`", 'ट' to "6", 'ठ' to "7", 'ड' to "8", 'ढ' to "9", 'ण' to "0", 'त' to "t", 'थ' to "y", 'द' to "b", 'ध' to "w", 'न' to "g", 'प' to "k", 'फ' to "˚", 'ब' to "a", 'भ' to "e", 'म' to "d", 'य' to "o", 'र' to "/", 'ल' to "n", 'व' to "j", 'श' to "z", 'ष' to "i", 'स' to ";", 'ह' to "x", 'ळ' to "n", 'ऱ' to "/")
    private val HALF = mapOf<Char, String>('क' to "S", 'ख' to "V", 'ग' to "U", 'घ' to "£", 'च' to "R", 'ज' to "H", 'झ' to "¤", 'त' to "T", 'थ' to "Y", 'ध' to "W", 'न' to "G", 'प' to "K", 'ब' to "A", 'भ' to "E", 'म' to "D", 'य' to "Ø", 'ल' to "N", 'व' to "J", 'श' to "Z", 'स' to ":", 'ह' to "X")
    private val VOW = mapOf<Char, String>('अ' to "c", 'आ' to "cf", 'इ' to "O", 'ई' to "O{", 'उ' to "p", 'ऊ' to "pm", 'ऋ' to "C", 'ए' to "P", 'ऐ' to "P}", 'ओ' to "cf]", 'औ' to "cf}", 'ऑ' to "cf")
    private val MATRA = mapOf<Char, String>('ा' to "f", 'ी' to "L", 'ु' to "'", 'ू' to "\"", 'ृ' to "[", 'े' to "]", 'ै' to "}", 'ो' to "f]", 'ौ' to "f}", 'ॉ' to "f", 'ॅ' to "]")
    private val MOD = mapOf<Char, String>('ं' to "+", 'ँ' to "F", 'ः' to "M", 'ॐ' to "ç")
    private val DIGIT = mapOf<Char, Char>('०' to ')', '१' to '!', '२' to '@', '३' to '#', '४' to '$', '५' to '%', '६' to '^', '७' to '&', '८' to '*', '९' to '(')
    private val LIG = mapOf<Pair<Char, Char>, Pair<String, String?>>(Pair('क', 'ष') to Pair("If", "I"), Pair('त', 'र') to Pair("q", "«"), Pair('ज', 'ञ') to Pair("1", "¡"), Pair('श', 'र') to Pair(">", null), Pair('द', 'ध') to Pair("4", "¢"), Pair('द', 'य') to Pair("B", null), Pair('त', 'त') to Pair("Q", null))

    // When a font lacks a key, fall back to the plain letter plus a halant, or to the Unicode letter.
    private val FALLBACK = mapOf(
        '\u00a3' to "3\\", '\u00a4' to "\u00b4\\", '\u00d8' to "o\\", '\u00ab' to "q\\", '\u00a1' to "1\\",
        '\u00a2' to "4\\", 'X' to "x\\", 'Z' to "z\\", '\u02da' to "km",
    )
    private val UNICODE = mapOf('\u00b4' to "\u091D", '\u00aa' to "\u0919", '\u00e7' to "\u0950", 'C' to "\u090B")

    private fun prep(text: String): String {
        var t = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC)
        t = t.replace("\u095C", "\u0921").replace("\u095D", "\u0922")
            .replace("\u0958", "\u0915").replace("\u0959", "\u0916").replace("\u095A", "\u0917")
            .replace("\u095B", "\u091C").replace("\u095E", "\u092B").replace("\u095F", "\u092F")
        return t.replace("\u093C", "").replace("\u200D", "").replace("\u200C", "")
    }

    fun convert(text: String, missing: Set<Char> = emptySet()): String {
        val t = prep(text)
        val out = StringBuilder()
        var i = 0
        val n = t.length
        while (i < n) {
            val c = t[i]
            if (FULL.containsKey(c)) {
                val cl = ArrayList<Char>()
                cl.add(c); i++
                while (i + 1 < n && t[i] == HAL && FULL.containsKey(t[i + 1])) { cl.add(t[i + 1]); i += 2 }
                var trailing = false
                if (i < n && t[i] == HAL) { trailing = true; i++ }
                var reph = false
                if (cl.size > 1 && cl[0] == '\u0930') { reph = true; cl.removeAt(0) }
                var pre = ""
                val post = StringBuilder()
                while (i < n && (MATRA.containsKey(t[i]) || t[i] == '\u093F' || MOD.containsKey(t[i]))) {
                    val m = t[i]
                    if (m == '\u093F') pre = "l" else if (MATRA.containsKey(m)) post.append(MATRA[m]) else post.append(MOD[m])
                    i++
                }
                val keys = StringBuilder()
                var j = 0
                val len = cl.size
                while (j < len) {
                    val lig = if (j + 1 < len) LIG[Pair(cl[j], cl[j + 1])] else null
                    if (lig != null) {
                        val j2 = j + 2
                        val isLast = j2 >= len && !trailing
                        if (isLast) keys.append(lig.first)
                        else if (lig.second != null) keys.append(lig.second)
                        else keys.append(lig.first).append('\\')
                        j = j2
                        continue
                    }
                    val ch = cl[j]
                    val isLast = j == len - 1 && !trailing
                    if (j + 1 == len - 1 && cl[j + 1] == '\u0930' && !trailing && ch != '\u0924') {
                        keys.append(FULL[ch]).append('|')
                        j += 2
                        continue
                    }
                    if (isLast) keys.append(FULL[ch]) else keys.append(HALF[ch] ?: (FULL[ch] + "\\"))
                    j++
                }
                out.append(pre).append(keys).append(post)
                if (reph) out.append('{')
                continue
            }
            val v = VOW[c]
            if (v != null) {
                out.append(v); i++
                while (i < n && MOD.containsKey(t[i])) { out.append(MOD[t[i]]); i++ }
                continue
            }
            val d = DIGIT[c]
            if (d != null) { out.append(d); i++; continue }
            if (c == '\u0964') { out.append('.'); i++; continue }
            val md = MOD[c]
            if (md != null) { out.append(md); i++; continue }
            out.append(c); i++
        }
        return fix(out.toString(), missing)
    }

    private fun fix(s: String, missing: Set<Char>): String {
        if (missing.isEmpty()) return s
        val b = StringBuilder()
        for (ch in s) {
            if (ch !in missing) { b.append(ch); continue }
            val fb = FALLBACK[ch]
            if (fb != null && fb.none { it in missing && it != '\\' }) b.append(fb)
            else b.append(UNICODE[ch] ?: ch.toString())
        }
        return b.toString()
    }
}
