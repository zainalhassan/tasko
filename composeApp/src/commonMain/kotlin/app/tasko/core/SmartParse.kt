package app.tasko.core

import kotlinx.datetime.LocalDate

/** One thing smart add found in the typed title. */
data class Tok(
    val kind: String,
    val raw: String,
    val date: String? = null,
    val time: String? = null,
    val prio: String? = null,
    val cat: String? = null,
    val loc: String? = null,
    val target: Int = 0,
    val period: String? = null,
    val label: String? = null,
    val tonight: Boolean = false,
)

data class Parsed(val clean: String, val toks: List<Tok>)

private val MON3 = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
private val WDAY = mapOf("sun" to 0, "mon" to 1, "tue" to 2, "wed" to 3, "thu" to 4, "fri" to 5, "sat" to 6)
private val I = setOf(RegexOption.IGNORE_CASE)

/** Pulls dates, times, priority, @category / @place and repeats out of typed text. */
fun smartParse(text: String, keep: List<String>, cats: List<Cat>, today: LocalDate, typeHint: String): Parsed {
    var rest = " $text "
    val toks = mutableListOf<Tok>()

    fun take(kind: String, re: Regex, fn: (MatchResult) -> Tok?) {
        if (toks.any { it.kind == kind }) return
        var m = re.find(rest)
        while (m != null) {
            val raw = m.value.trim()
            if (!keep.contains(kind + ":" + raw.lowercase())) {
                val v = fn(m)
                if (v != null) {
                    toks.add(v.copy(kind = kind, raw = raw))
                    rest = rest.substring(0, m.range.first) + " ".repeat(m.value.length) + rest.substring(m.range.last + 1)
                    return
                }
            }
            m = m.next()
        }
    }

    fun per(w: String) = if (w.startsWith("d")) "day" else if (w.startsWith("w")) "week" else "month"
    fun perLabel(n: Int, p: String) = "$n\u00d7 a $p"
    val blank = Tok("", "")

    take("repeat", Regex("""(?:^|\s)(\d{1,2})\s*(?:x|times?)\s*(?:a|an|per|each|every)?\s*(day|daily|week|weekly|month|monthly)\b""", I)) { m ->
        val n = m.groupValues[1].toInt()
        val p = per(m.groupValues[2].lowercase())
        if (n in 1..20) blank.copy(target = n, period = p, label = perLabel(n, p)) else null
    }
    take("repeat", Regex("""\b(once|twice|thrice)\s*(?:a|an|per|each|every)\s*(day|week|month)\b""", I)) { m ->
        val n = mapOf("once" to 1, "twice" to 2, "thrice" to 3).getValue(m.groupValues[1].lowercase())
        val p = per(m.groupValues[2].lowercase())
        blank.copy(target = n, period = p, label = perLabel(n, p))
    }
    take("repeat", Regex("""\b(every\s*day|daily|every\s*week|weekly|every\s*month|monthly)\b""", I)) { m ->
        val p = per(m.groupValues[1].lowercase().replace(Regex("""every\s*"""), ""))
        blank.copy(target = 1, period = p, label = if (p == "day") "Every day" else if (p == "week") "Every week" else "Every month")
    }
    val habit = toks.isNotEmpty() || typeHint == "habit"
    fun at(d: LocalDate) = blank.copy(date = d.key)

    if (!habit) {
        take("date", Regex("""\b(today|tonight|tod)\b""", I)) { m -> at(today).copy(tonight = m.groupValues[1].lowercase() == "tonight") }
        take("date", Regex("""\b(tomorrow|tmrw|tmr)\b""", I)) { at(today.addDays(1)) }
        take("date", Regex("""\bnext\s+week\b""", I)) { at(today.addDays(7)) }
        take("date", Regex("""\bin\s+(\d{1,2})\s+(days?|weeks?)\b""", I)) { m ->
            at(today.addDays(m.groupValues[1].toInt() * (if (m.groupValues[2].lowercase().startsWith("w")) 7 else 1)))
        }
        take("date", Regex("""\b(?:on\s+|next\s+|this\s+)?(mon|tue|wed|thu|fri|sat|sun)(?:day|sday|nesday|rsday|urday|s|rs|r)?\b""", I)) { m ->
            val w = WDAY.getValue(m.groupValues[1].lowercase())
            var n = (w - today.dow + 7) % 7
            if (n == 0) n = 7
            at(today.addDays(n))
        }
        fun mk(dd: Int, mo: Int): Tok? {
            if (mo < 0 || dd < 1 || dd > daysIn(today.year, mo + 1)) return null
            var d = LocalDate(today.year, mo + 1, dd)
            if (d < today) {
                if (dd > daysIn(today.year + 1, mo + 1)) return null
                d = LocalDate(today.year + 1, mo + 1, dd)
            }
            return at(d)
        }
        take("date", Regex("""\b(\d{1,2})(?:st|nd|rd|th)?\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\b""", I)) { m ->
            mk(m.groupValues[1].toInt(), MON3.indexOf(m.groupValues[2].lowercase()))
        }
        take("date", Regex("""\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+(\d{1,2})(?:st|nd|rd|th)?\b""", I)) { m ->
            mk(m.groupValues[2].toInt(), MON3.indexOf(m.groupValues[1].lowercase()))
        }
    }
    fun tm(h: Int, mi: Int) = if (h in 0..23 && mi in 0..59) blank.copy(time = pad(h) + ":" + pad(mi)) else null
    take("time", Regex("""(?:\bat\s+)?\b(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm)\b""", I)) { m ->
        val raw = m.groupValues[1].toInt()
        var h = raw % 12
        if (m.groupValues[3].lowercase() == "pm") h += 12
        if (raw <= 12) tm(h, m.groupValues[2].ifEmpty { "0" }.toInt()) else null
    }
    take("time", Regex("""(?:\bat\s+)?\b([01]?\d|2[0-3]):([0-5]\d)\b""", I)) { m -> tm(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }
    take("time", Regex("""(?:\bat\s+)?\b(noon|midday|midnight)\b""", I)) { m -> tm(if (m.groupValues[1].lowercase() == "midnight") 0 else 12, 0) }
    take("time", Regex("""\bat\s+(\d{1,2})\b""", I)) { m ->
        val h = m.groupValues[1].toInt()
        if (h > 23) null else tm(if (h in 1..6) h + 12 else h, 0)
    }
    if (!habit) {
        take("prio", Regex("""(?:^|\s)(!{1,3})(?=\s)""")) { m -> blank.copy(prio = listOf("low", "med", "high")[m.groupValues[1].length - 1]) }
        take("prio", Regex("""\bp([1-3])\b""", I)) { m -> blank.copy(prio = listOf("high", "med", "low")[m.groupValues[1].toInt() - 1]) }
        take("prio", Regex("""\b(?:priority\s+)?(high|urgent|important|medium|med|low)(?:\s+priority)?\b""", I)) { m ->
            val w = m.groupValues[1].lowercase()
            blank.copy(prio = if (w == "high" || w == "urgent" || w == "important") "high" else if (w.startsWith("med")) "med" else "low")
        }
    }
    fun findCat(w: String): Cat? {
        val q = w.lowercase()
        return cats.firstOrNull { it.name.lowercase() == q } ?: if (q.length >= 3) cats.firstOrNull { it.name.lowercase().startsWith(q) } else null
    }
    take("cat", Regex("""(?:^|\s)[#@]([\w\u00c0-\u024f-]+)""")) { m -> findCat(m.groupValues[1])?.let { blank.copy(cat = it.id) } }
    if (!habit) {
        take("loc", Regex("""(?:^|\s)@([\w\u00c0-\u024f'-]+(?:\s+(?:st|street|rd|road)\b)?)""")) { m ->
            val v = m.groupValues[1]
            blank.copy(loc = v.replaceFirstChar { it.uppercase() })
        }
    }
    val di = toks.indexOfFirst { it.kind == "date" }
    if (di >= 0 && toks[di].tonight && toks.none { it.kind == "time" }) toks[di] = toks[di].copy(time = "20:00")

    var clean = rest.replace(Regex("""\s+"""), " ").trim()
        .replace(Regex("""^(?:(?:on|at|by|for|in)\s+)+|(?:\s+(?:on|at|by|for|in|,|-))+$""", I), "").trim()
    clean = clean.replaceFirstChar { it.uppercase() }
    return Parsed(clean, toks)
}
