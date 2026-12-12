/*
 * Word / card engine for the Kinetic, Cascade and Fade lyric styles.
 * Ported from Dot Play (github.com/ansh-logics/Dot-Play, MIT): src/lib/kineticWords.ts and
 * src/lib/kineticMotion.ts. Pure functions of song time, so pausing and seeking just work.
 */
package com.convx.music.ui.component

import com.convx.music.lyrics.LyricsEntry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** One sung word. Times are seconds. */
class DpWord(
    val text: String,
    val start: Double,
    val end: Double,
    val line: Int,
    var first: Boolean = false,
    var last: Boolean = false,
)

enum class DpLayout { STACK, HERO, LADDER, STAIR, SPLIT, SIDE }
enum class DpMove { SWAY, PUSH, PULL, RISE, DUTCH }
enum class DpEntrance { CUT, SLAM, PUNCH, RISE, SNAP, SOFT, DROP, ZOOM, SKEW, FLIP, STRETCH }

/** tier: 0 hero, 1 main, 2 small */
class DpRow(val from: Int, val to: Int, val chars: Double, val tier: Int, val heavy: Boolean)

class DpCard(
    val from: Int,
    val to: Int,
    val start: Double,
    val end: Double,
    val layout: DpLayout,
    val move: DpMove,
    val align: Int, // 0 left, 1 centre, 2 right
    val shift: Int, // 0 up, 1 middle, 2 down
    val tilt: Boolean,
    val hero: Int,
    val ghost: Int,
    val whip: Boolean,
    val rows: List<DpRow>,
)

class DpMotion(val entrance: DpEntrance, val dur: Double, val lead: Double, val dir: Int, val hold: Double)

class DpTrack(
    val n: Int,
    val start: DoubleArray,
    val gap: DoubleArray,
    val energy: DoubleArray,
    val vel: DoubleArray,
    val nudge: DoubleArray,
    val phase: DoubleArray,
    val accent: DoubleArray,
    val cardOf: IntArray,
    val cards: List<DpCard>,
    val motion: List<DpMotion>,
    val amount: Double = 1.0,
)

/** Per-mood choices: how much the camera moves, and the entrance / layout pools to stay inside. */
class DotOptions(
    val amount: Double = 1.0,
    val entrances: List<DpEntrance>? = null,
    val layouts: List<DpLayout>? = null,
)

object DotK {
    const val D_MIN = 0.12
    const val D_MAX = 1.5
    const val SIMUL = 0.03
    const val EMA = 0.35
    const val RATE_LO = 1.0
    const val RATE_HI = 4.0
    const val SWING_WORDS = 4.0
    const val HALF_LO = 0.5
    const val HALF_HI = 3.2
    const val VEL_EASE = 0.4
    const val RAMP = 0.75
    const val IDLE_HALF = 4.0
    const val AMP_SLOW = 1.0
    const val AMP_FAST = 0.5
    const val SNAP_EXP = 0.75
    const val TILT_DEG = 3.5
    const val PUSH = 0.05
    const val KICK = 0.03
    const val KICK_TAU = 0.09
    const val CUT_HIT = 0.6
    const val PAUSE_BREAK = 0.6
    const val LAND = 0.45
    const val LEAD_MIN = 0.03
    const val LEAD_MAX = 0.12

    /** A gap between words at least this long (seconds) is an instrumental break. */
    const val BREAK_MIN_S = 3.0

    private val INSTRUMENTAL = Regex("^[\\s♪♫♩♬]*$")
    private val FILLERS = ("the a an and or but i to of in on at it is my me you we so oh la na yeah uh im i'm ka ki ke ko se hai ho toh bhi")
        .split(" ").toSet()

    fun clamp(v: Double, lo: Double, hi: Double) = min(hi, max(lo, v))
    fun lerp(a: Double, b: Double, u: Double) = a + (b - a) * u
    fun smoothstep(a: Double, b: Double, v: Double): Double {
        val x = clamp((v - a) / (b - a), 0.0, 1.0)
        return x * x * (3 - 2 * x)
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val s = values.sorted()
        val mid = s.size shr 1
        return if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2
    }

    /** FNV-1a, so layouts vary without random numbers. Returns an unsigned 32-bit value. */
    fun hash32(i: Int, text: String): Long {
        var h = (0x811c9dc5L.toInt()) xor i
        for (ch in text) {
            h = h xor ch.code
            h *= 0x01000193
        }
        return h.toLong() and 0xFFFFFFFFL
    }

    fun letterCount(text: String): Int {
        var n = 0
        for (c in text) {
            if (Character.isLetterOrDigit(c)) n++
            else {
                val t = Character.getType(c)
                if (t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() ||
                    t == Character.ENCLOSING_MARK.toInt()
                ) n++
            }
        }
        return n
    }

    fun isFiller(text: String): Boolean {
        val bare = buildString {
            for (c in text.lowercase()) {
                if (Character.isLetterOrDigit(c) || c == '\'' || Character.getType(c).let {
                        it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt()
                    }
                ) append(c)
            }
        }
        return letterCount(bare) <= 2 || bare in FILLERS
    }

    private fun isWide(c: Char): Boolean {
        val x = c.code
        return x in 0x1100..0x11ff || x in 0x2e80..0xa4cf || x in 0xac00..0xd7af || x in 0xf900..0xfaff ||
            x in 0xfe30..0xfe4f || x in 0xff00..0xff60 || x in 0xffe0..0xffe6
    }

    /** Row width in Latin-letter units, so wide scripts are sized to fit too. */
    fun glyphUnits(text: String): Double {
        var u = 0.0
        for (c in text) u += if (isWide(c)) 1.55 else 1.0
        return u
    }

    /** Devanagari, Gurmukhi and friends: no tracking or case changes, they break conjuncts. */
    fun isIndic(text: String): Boolean = text.any { it.code in 0x0900..0x0DFF }

    // ---------------------------------------------------------------- words

    /** [roman] gives a line's romanized text, when there is one: it is shown in place of the original script. */
    fun buildWords(lines: List<LyricsEntry>, roman: (Int) -> String? = { null }): List<DpWord> {
        val out = ArrayList<DpWord>()
        for (li in lines.indices) {
            val line = lines[li]
            if (line.text.isBlank() || INSTRUMENTAL.matches(line.text)) continue
            val ws = line.words
            if (!ws.isNullOrEmpty()) {
                val lw = ArrayList<DpWord>()
                val marksBreaks = ws.drop(1).any { it.text.firstOrNull()?.isWhitespace() == true }
                for (w in ws) {
                    val text = w.text.trim()
                    if (text.isEmpty()) continue
                    val end = if (w.endTime > w.startTime) w.endTime else w.startTime + 0.3
                    val prev = lw.lastOrNull()
                    if (marksBreaks && prev != null && w.text.firstOrNull()?.isWhitespace() != true) {
                        lw[lw.lastIndex] = DpWord(prev.text + text, prev.start, max(prev.end, end), li)
                        continue
                    }
                    lw += DpWord(text, w.startTime, end, li)
                }
                val romanTokens = roman(li)?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }
                if (lw.isNotEmpty() && !romanTokens.isNullOrEmpty()) {
                    if (romanTokens.size == lw.size) {
                        // same word count: each word keeps its own timing
                        for (k in lw.indices) lw[k] = DpWord(romanTokens[k], lw[k].start, lw[k].end, li)
                    } else {
                        // the word counts differ: spread the romanized words across the line's span
                        val s0 = lw.first().start
                        val e0 = lw.last().end
                        val span = max(e0 - s0, 0.3)
                        lw.clear()
                        val n = romanTokens.size
                        for (k in 0 until n) lw += DpWord(romanTokens[k], s0 + span * k / n, s0 + span * (k + 1) / n, li)
                    }
                }
                if (lw.isNotEmpty()) {
                    lw.first().first = true
                    lw.last().last = true
                    out += lw
                }
            } else {
                val tokens = (roman(li)?.takeIf { it.isNotBlank() } ?: line.text).trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (tokens.isEmpty()) continue
                val s = line.time / 1000.0
                val e = if (li + 1 < lines.size) lines[li + 1].time / 1000.0 else s + 4.0
                val span = if (e - s <= 0) 2.0 else e - s
                val n = tokens.size
                for (i in 0 until n) {
                    out += DpWord(tokens[i], s + span * i / n, s + span * (i + 1) / n, li, i == 0, i == n - 1)
                }
            }
        }
        return out.sortedBy { it.start }
    }

    private fun balancedRows(tokens: List<String>, n: Int): List<String> {
        val rows = min(n, tokens.size)
        fun join(a: Int, b: Int) = tokens.subList(a, b).joinToString(" ")
        if (rows <= 1) return listOf(join(0, tokens.size))
        var best: List<String> = emptyList()
        var bestScore = Double.MAX_VALUE
        fun score(parts: List<String>): Double {
            val lens = parts.map { it.length }
            return (lens.max() * 1e4) + lens.sumOf { it.toDouble() * it }
        }
        for (i in 1 until tokens.size) {
            if (rows == 2) {
                val parts = listOf(join(0, i), join(i, tokens.size))
                val s = score(parts)
                if (s < bestScore) { best = parts; bestScore = s }
                continue
            }
            for (j in i + 1 until tokens.size) {
                val parts = listOf(join(0, i), join(i, j), join(j, tokens.size))
                val s = score(parts)
                if (s < bestScore) { best = parts; bestScore = s }
            }
        }
        return if (best.isEmpty()) listOf(join(0, tokens.size)) else best
    }

    /** For songs with only line timing: each line becomes 1-3 balanced rows that arrive together. */
    fun buildLineUnits(lines: List<LyricsEntry>, roman: (Int) -> String? = { null }): List<DpWord> {
        val out = ArrayList<DpWord>()
        for (li in lines.indices) {
            val line = lines[li]
            if (line.text.isBlank() || INSTRUMENTAL.matches(line.text)) continue
            val text = (roman(li)?.takeIf { it.isNotBlank() } ?: line.text).trim()
            val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) continue
            val n = if (text.length <= 18) 1 else if (text.length <= 36) 2 else 3
            val rows = balancedRows(tokens, n)
            val s = line.time / 1000.0
            val e = if (li + 1 < lines.size) lines[li + 1].time / 1000.0 else s + 4.0
            val end = if (e > s) e else s + 2.0
            rows.forEachIndexed { k, row ->
                out += DpWord(row, s + k * 0.06, end, li, k == 0, k == rows.size - 1)
            }
        }
        return out
    }

    // ---------------------------------------------------------------- motion

    private fun swingHalf(interval: Double) = clamp(SWING_WORDS * interval, HALF_LO, HALF_HI)

    private fun sweep(v0: Double, v1: Double, g: Double, tau: Double): Double {
        if (!(g > 0)) return 0.0
        val s = clamp(tau, 0.0, g)
        if (g <= D_MAX) return s * (v0 + ((v1 - v0) * s) / (2 * g))
        val r = RAMP
        val idle = 1 / IDLE_HALF
        if (s <= r) return s * (v0 + ((idle - v0) * s) / (2 * r))
        var p = (r * (v0 + idle)) / 2
        if (s <= g - r) return p + (s - r) * idle
        p += (g - 2 * r) * idle
        val q = s - (g - r)
        return p + q * (idle + ((v1 - idle) * q) / (2 * r))
    }

    private fun buildRows(words: List<DpWord>, from: Int, to: Int, hero: Int, layout: DpLayout): List<DpRow> {
        val rows = ArrayList<DpRow>()
        if (layout == DpLayout.LADDER || layout == DpLayout.STAIR) {
            for (i in from..to) {
                val isHero = i == hero
                val filler = isFiller(words[i].text)
                val tier = if (isHero) 0 else if (filler) 2 else 1
                val heavy = if (isHero) true else tier == 1 && hash32(i, words[i].text) % 2 == 0L
                rows += DpRow(i, i, max(1.0, glyphUnits(words[i].text)), tier, heavy)
            }
            return rows
        }
        val maxPerRow = if (to - from + 1 <= 4) 2 else 3
        fun len(i: Int) = glyphUnits(words[i].text)
        fun close(a: Int, b: Int, chars: Double) {
            var allFiller = true
            for (i in a..b) if (!isFiller(words[i].text)) allFiller = false
            val tier = if (layout == DpLayout.HERO) 2 else if (allFiller) 2 else 1
            rows += DpRow(a, b, max(1.0, chars), tier, tier == 1 && hash32(a, words[a].text) % 2 == 0L)
        }
        var open = -1
        var chars = 0.0
        for (i in from..to) {
            if (i == hero) {
                if (open >= 0) close(open, i - 1, chars)
                open = -1
                rows += DpRow(i, i, max(1.0, len(i)), 0, true)
                continue
            }
            if (open >= 0 && (i - open >= maxPerRow || chars + 1 + len(i) > 14)) {
                close(open, i - 1, chars)
                open = -1
            }
            if (open < 0) {
                open = i
                chars = len(i)
            } else {
                chars += 1 + len(i)
            }
        }
        if (open >= 0) close(open, to, chars)
        return rows
    }

    fun buildTrack(words: List<DpWord>, opt: DotOptions = DotOptions()): DpTrack {
        val amount = if (opt.amount.isNaN()) 1.0 else clamp(opt.amount, 0.0, 1.0)
        val n = words.size
        val start = DoubleArray(n)
        val gap = DoubleArray(n)
        val energy = DoubleArray(n)
        val vel = DoubleArray(n + 1)
        val nudge = DoubleArray(n)
        val phase = DoubleArray(n + 1)
        val accent = DoubleArray(n)
        val cardOf = IntArray(n)
        val cards = ArrayList<DpCard>()
        val motion = ArrayList<DpMotion>()
        if (n == 0) return DpTrack(0, start, gap, energy, vel, nudge, phase, accent, cardOf, cards, motion, amount)

        for (i in 0 until n) {
            start[i] = words[i].start
            gap[i] = if (i + 1 < n) words[i + 1].start - words[i].start else max(words[i].end - words[i].start, 0.3)
        }

        // lines that were split evenly carry no real tempo
        val byLine = LinkedHashMap<Int, MutableList<Int>>()
        for (i in 0 until n) byLine.getOrPut(words[i].line) { ArrayList() }.add(i)
        val synthetic = HashSet<Int>()
        for ((line, idx) in byLine) {
            if (idx.size < 2) continue
            val d0 = words[idx[0]].end - words[idx[0]].start
            var even = true
            var k = 0
            while (k < idx.size && even) {
                val w = words[idx[k]]
                if (abs(w.end - w.start - d0) > 0.001) even = false
                if (k + 1 < idx.size && abs(words[idx[k + 1]].start - w.end) > 0.001) even = false
                k++
            }
            if (even) synthetic.add(line)
        }

        val valid = BooleanArray(n)
        val d = DoubleArray(n)
        for (i in 0 until n) {
            valid[i] = !synthetic.contains(words[i].line) && gap[i] >= SIMUL && gap[i] <= D_MAX
            d[i] = if (valid[i]) clamp(gap[i], D_MIN, D_MAX) else if (i > 0) d[i - 1] else 0.5
        }

        var rate = 1 / d[0]
        for (i in 0 until n) {
            if (i > 0) rate += EMA * (1 / d[i] - rate)
            energy[i] = smoothstep(RATE_LO, RATE_HI, rate)
        }

        val idle = 1 / IDLE_HALF
        var interval = 0.5
        var logVel = 0.0
        for (i in 0 until n) {
            val window = ArrayList<Double>()
            for (k in max(0, i - 3)..min(n - 1, i + 4)) if (valid[k]) window.add(gap[k])
            if (window.size >= 3) interval = median(window)
            val target = -ln(swingHalf(interval))
            if (i == 0) logVel = target
            else if (gap[i - 1] >= SIMUL) logVel += VEL_EASE * (target - logVel)
            vel[i] = exp(logVel)
        }
        vel[n] = idle

        for (i in 0 until n) {
            var adv = sweep(vel[i], vel[i + 1], gap[i], gap[i])
            if (i + 1 < n && words[i + 1].first && gap[i] >= 0.5) {
                val target = Math.round(phase[i] + adv - 0.5) + 0.5
                val up = min(0.5, 0.4 * adv)
                val slowest = min(min(vel[i], vel[i + 1]), if (gap[i] > D_MAX) idle else Double.POSITIVE_INFINITY)
                val down = min(up, 0.5 * slowest * gap[i])
                nudge[i] = clamp(target - (phase[i] + adv), -down, up)
                adv += nudge[i]
            }
            phase[i + 1] = phase[i] + adv
        }

        // accent score
        val songRef = median(words.map { it.end - it.start })
        val lineRef = HashMap<Int, Double>()
        for ((line, idx) in byLine) {
            lineRef[line] = if (idx.size < 3) songRef else median(idx.map { words[it].end - words[it].start })
        }
        for (i in 0 until n) {
            val w = words[i]
            if (isFiller(w.text)) continue
            val dur = w.end - w.start
            val ref = lineRef[w.line] ?: songRef
            var score = 0.0
            if (dur >= 1.6 * ref && dur >= 0.45) score += 0.5
            if (w.first) score += 0.3
            if (w.last) score += 0.2
            if (letterCount(w.text) >= 7) score += 0.15
            if (i > 0 && gap[i - 1] > 1.5) score += 0.3
            accent[i] = score
        }
        fun isAccent(i: Int) = accent[i] >= 0.5

        val recentLayouts = ArrayList<DpLayout>()
        val recentMoves = ArrayList<DpMove>()
        var prevAlign = 1

        fun closeCard(from: Int, to: Int) {
            var hero = -1
            var ghost = from
            for (i in from..to) {
                if (isAccent(i)) {
                    val better = hero < 0 || accent[i] > accent[hero] ||
                        (accent[i] == accent[hero] && words[i].end - words[i].start > words[hero].end - words[hero].start)
                    if (better) hero = i
                }
                if (letterCount(words[i].text) > letterCount(words[ghost].text)) ghost = i
            }
            val h = hash32(from, words[from].text)
            val count = to - from + 1

            val candidates = ArrayList<DpLayout>()
            candidates += DpLayout.STACK
            if (hero >= 0 && count <= 3) candidates += DpLayout.HERO
            if (count in 3..5) { candidates += DpLayout.LADDER; candidates += DpLayout.STAIR }
            if (count >= 4) candidates += DpLayout.SPLIT
            if (hero >= 0 && count >= 3 && glyphUnits(words[hero].text) <= 10) candidates += DpLayout.SIDE

            val preferred = opt.layouts?.takeIf { it.isNotEmpty() }
            val layout: DpLayout
            if (hero >= 0 && count <= 2 && !recentLayouts.contains(DpLayout.HERO) &&
                (preferred == null || preferred.contains(DpLayout.HERO))
            ) {
                layout = DpLayout.HERO
            } else {
                val pool = candidates.filter { !recentLayouts.contains(it) }
                var effective = if (pool.isNotEmpty()) pool else candidates
                if (preferred != null) {
                    // stay inside the mood's layouts, repeating one rather than leaving them
                    val fresh = effective.filter { preferred.contains(it) }
                    val any = candidates.filter { preferred.contains(it) }
                    if (fresh.isNotEmpty()) effective = fresh else if (any.isNotEmpty()) effective = any
                }
                layout = effective[(h % effective.size).toInt()]
            }
            recentLayouts += layout
            if (recentLayouts.size > 2) recentLayouts.removeAt(0)

            var align = ((prevAlign + 1 + (h % 2).toInt()) % 3)
            if (layout == DpLayout.SIDE && align == 1) {
                align = if (((h ushr 7) % 2).toInt() != 0) 0 else 2
            }
            prevAlign = align

            val e = energy[from]
            val moveCandidates = if (e < 0.35) listOf(DpMove.PUSH, DpMove.PULL, DpMove.RISE, DpMove.SWAY)
            else if (e < 0.7) listOf(DpMove.SWAY, DpMove.PUSH, DpMove.PULL, DpMove.DUTCH)
            else listOf(DpMove.SWAY, DpMove.DUTCH, DpMove.PULL, DpMove.PUSH)

            val heroHeld = hero >= 0 && words[hero].end - words[hero].start >= 0.6
            val lastMove = recentMoves.lastOrNull()
            val move: DpMove
            if ((layout == DpLayout.HERO || heroHeld) && lastMove != DpMove.PUSH) {
                move = DpMove.PUSH
            } else {
                val pool = moveCandidates.filter { it != lastMove }
                val effective = if (pool.isNotEmpty()) pool else moveCandidates
                move = effective[((h ushr 9) % effective.size).toInt()]
            }
            recentMoves += move
            if (recentMoves.size > 1) recentMoves.removeAt(0)

            for (i in from..to) cardOf[i] = cards.size
            cards += DpCard(
                from = from, to = to, start = start[from], end = words[to].end,
                layout = layout, move = move, align = align,
                shift = ((h ushr 3) % 3).toInt(),
                tilt = hero >= 0 && ((h ushr 5) % 4).toInt() == 0,
                hero = hero, ghost = if (hero >= 0) hero else ghost,
                whip = energy[from] >= 0.3,
                rows = buildRows(words, from, to, hero, layout),
            )
        }

        fun capFor(i: Int) = if (energy[i] < 0.35) 3 else if (energy[i] < 0.7) 4 else 6
        var from = 0
        var cap = capFor(0)
        for (i in 1 until n) {
            val size = i - from
            val full = size >= cap && !(size == cap && words[i].last && !isAccent(i))
            if (words[i].line != words[i - 1].line ||
                start[i] - words[i - 1].end > PAUSE_BREAK ||
                (isAccent(i - 1) && size >= 2) || full
            ) {
                closeCard(from, i - 1)
                from = i
                cap = capFor(i)
            }
        }
        closeCard(from, n - 1)

        // how each word arrives
        for (i in 0 until n) {
            val card = cards[cardOf[i]]
            val e = energy[i]
            val dd = d[i]
            val dur = words[i].end - words[i].start
            val prev = if (i > 0) motion[i - 1].entrance else null
            val entrance: DpEntrance
            if (i == card.hero) {
                entrance = DpEntrance.SNAP
            } else if (e < 0.3) {
                entrance = DpEntrance.SOFT
            } else {
                val basePool = if (!opt.entrances.isNullOrEmpty()) opt.entrances
                else if (dd < 0.16 || e > 0.75) listOf(DpEntrance.CUT, DpEntrance.STRETCH, DpEntrance.ZOOM)
                else if (i == card.from) listOf(DpEntrance.SLAM, DpEntrance.DROP, DpEntrance.ZOOM)
                else listOf(DpEntrance.PUNCH, DpEntrance.RISE, DpEntrance.SLAM, DpEntrance.DROP, DpEntrance.SKEW, DpEntrance.FLIP, DpEntrance.STRETCH)
                var pool = basePool.filter { it != prev }
                if (pool.isEmpty()) pool = basePool
                entrance = pool[(hash32(i, words[i].text) % pool.size).toInt()]
            }
            val time = when (entrance) {
                DpEntrance.CUT -> 0.06
                DpEntrance.SNAP -> clamp(0.4 * dd, 0.14, 0.36)
                DpEntrance.SOFT -> clamp(0.5 * dd, 0.35, 0.6)
                DpEntrance.STRETCH, DpEntrance.ZOOM -> clamp(0.3 * dd, 0.07, 0.22)
                else -> clamp(0.35 * dd, 0.09, 0.32)
            }
            var lead = if (entrance == DpEntrance.CUT) LEAD_MIN else clamp(LAND * time, LEAD_MIN, LEAD_MAX)
            if (i > 0) lead = min(lead, max(0.0, 0.5 * gap[i - 1]))
            motion += DpMotion(
                entrance, time, lead,
                if (cos(Math.PI * phase[i]) >= 0) -1 else 1,
                if (i == card.hero && dur >= 0.6) min(dur, gap[i]) else 0.0,
            )
        }
        return DpTrack(n, start, gap, energy, vel, nudge, phase, accent, cardOf, cards, motion, amount)
    }

    private class Loc(val i: Int, val u: Double, val phi: Double)

    private fun locate(t: DpTrack, time: Double): Loc {
        val idle = 1 / IDLE_HALF
        if (time < t.start[0]) {
            val dt = t.start[0] - time
            val r = min(dt, RAMP)
            return Loc(-1, 0.0, t.phase[0] - r * (t.vel[0] + ((idle - t.vel[0]) * r) / (2 * RAMP)) - (dt - r) * idle)
        }
        var lo = 0
        var hi = t.n - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) shr 1
            if (t.start[mid] <= time) lo = mid else hi = mid - 1
        }
        val i = lo
        val tau = time - t.start[i]
        val u = if (t.gap[i] > 0) clamp(tau / t.gap[i], 0.0, 1.0) else 1.0
        var phi = t.phase[i] + sweep(t.vel[i], t.vel[i + 1], t.gap[i], tau) + t.nudge[i] * u * u * (3 - 2 * u)
        if (i == t.n - 1) phi += max(0.0, tau - t.gap[i]) * idle
        return Loc(i, u, phi)
    }

    /** The word to show at song time `time`: each word arrives `lead` early. -1 before the first. */
    fun leadIndex(t: DpTrack, time: Double): Int {
        if (t.n == 0) return -1
        var lo = -1
        var hi = t.n - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) shr 1
            if (t.start[mid] - t.motion[mid].lead <= time) lo = mid else hi = mid - 1
        }
        return lo
    }

    class Cam(val x: Double, val y: Double, val tilt: Double, val roll: Double, val scale: Double)

    /** Camera pose at song time. x and y are in 'half widths' (-1..1) like the original. */
    fun cameraAt(t: DpTrack, time: Double): Cam {
        if (t.n == 0) return Cam(0.0, 0.0, 0.0, 0.0, 1.0)
        val loc = locate(t, time)
        val i = loc.i
        val e = if (i < 0) t.energy[0] else lerp(t.energy[i], t.energy[min(i + 1, t.n - 1)], loc.u)
        val s = sin(Math.PI * loc.phi)
        var x = sign(s) * abs(s).pow(lerp(1.0, SNAP_EXP, e)) * lerp(AMP_SLOW, AMP_FAST, e)
        val tilt = -x * TILT_DEG
        var y = 0.0
        var roll = 0.0
        var scale = 1.0
        if (i >= 0) {
            val c = t.cards[t.cardOf[i]]
            val p = clamp((time - c.start) / max(c.end - c.start, 0.4), 0.0, 1.0)
            val ease = p * p * (3 - 2 * p)
            val kick = if (c.hero >= 0 && time >= t.start[c.hero]) exp(-(time - t.start[c.hero]) / KICK_TAU) else 0.0
            when (c.move) {
                DpMove.SWAY -> scale = 1 + PUSH * p + KICK * kick
                DpMove.PUSH -> scale = 1 + 0.08 * ease + KICK * kick
                DpMove.PULL -> scale = 1.08 - 0.08 * ease + KICK * kick
                DpMove.RISE -> { y = 2 - 4 * ease; scale = 1 + PUSH * p }
                DpMove.DUTCH -> { roll = (if (c.align == 2) -1 else 1) * 2.5 * ease; scale = 1 + PUSH * p + KICK * kick }
            }
        }
        val a = t.amount
        if (a >= 0.5 && i >= 0) {
            val c = t.cards[t.cardOf[i]]
            if (c.hero >= 0 && time >= t.start[c.hero] && t.energy[c.hero] >= 0.75) {
                val dt = time - t.start[c.hero]
                val sh = exp(-dt / 0.1)
                x += 0.05 * sh * sin(dt * 70)
                y += 0.3 * sh * sin(dt * 53)
            }
        }
        return Cam(x * a, y * a, tilt * a, roll * a, 1 + (scale - 1) * a)
    }

    /** A camera hit taken from the words alone, 0..1: a full hit when a card's hero lands, a lighter one at each cut. */
    fun wordHit(t: DpTrack, time: Double): Double {
        if (t.n == 0 || time < t.start[0]) return 0.0
        val c = t.cards[t.cardOf[locate(t, time).i]]
        val cut = CUT_HIT * t.energy[c.from] * exp(-max(0.0, time - c.start) / KICK_TAU)
        val hero = if (c.hero >= 0 && time >= t.start[c.hero]) exp(-(time - t.start[c.hero]) / KICK_TAU) else 0.0
        return max(cut, hero)
    }

    // ---------------------------------------------------------------- cascade cube

    class CubeRow(val row: DpRow, var hero: Int)
    class CubeLine(val from: Int, var to: Int, val start: Double, var end: Double, val rows: MutableList<CubeRow>, var turn: Double)
    class CubeTrack(val lines: List<CubeLine>, val lineOf: IntArray)

    const val TURN_SHARE = 0.22
    const val TURN_MIN = 0.16
    const val TURN_MAX = 0.5

    /** Groups the cards into lyric lines (a card never crosses a line). */
    fun buildCube(words: List<DpWord>, track: DpTrack): CubeTrack {
        val lines = ArrayList<CubeLine>()
        val lineOf = IntArray(words.size)
        for (card in track.cards) {
            val rows = card.rows.map { CubeRow(it, card.hero) }.toMutableList()
            val last = lines.lastOrNull()
            if (last != null && words[last.from].line == words[card.from].line) {
                last.to = card.to
                last.end = words[card.to].end
                last.rows.addAll(rows)
            } else {
                lines += CubeLine(card.from, card.to, words[card.from].start, words[card.to].end, rows, 0.0)
            }
            for (i in card.from..card.to) lineOf[i] = lines.size - 1
        }
        for (line in lines) {
            line.turn = clamp(TURN_SHARE * (line.end - line.start), TURN_MIN, TURN_MAX)
            var hero = -1
            for (r in line.rows) {
                if (r.hero >= 0 && (hero < 0 || track.accent[r.hero] > track.accent[hero])) hero = r.hero
            }
            for (r in line.rows) r.hero = hero
        }
        return CubeTrack(lines, lineOf)
    }

    /** The line whose face is at the front at `time`, when word `active` is being sung. */
    fun cubeFaceAt(cube: CubeTrack, active: Int, time: Double): Int {
        val cur = if (active >= 0 && active < cube.lineOf.size) cube.lineOf[active] else -1
        val next = cube.lines.getOrNull(cur + 1) ?: return cur
        val gap = if (cur >= 0) max(0.0, next.start - cube.lines[cur].end) else Double.POSITIVE_INFINITY
        return if (time >= next.start - min(next.turn, gap)) cur + 1 else cur
    }
}
