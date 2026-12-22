package app.tasko.data

data class Mark(val start: Int, val end: Int, val field: String)

data class Draft(
    val title: String,
    val notes: String,
    val dueOn: String?,
    val priority: Int,
    val repeat: String?,
    val group: String?,
    val remindAt: String?,
    val remindEarly: Int?,
    val heardDate: Boolean,
    val heardRepeat: Boolean,
    val heardPriority: Boolean,
    val heardGroup: Boolean,
    val heardNotes: Boolean,
    val heardRemind: Boolean,
    val kind: String,
    val marks: List<Mark>,
)

private data class Hit(val start: Int, val end: Int, val field: String, val rank: Int, val role: String? = null, val apply: (Work) -> Unit)

private class Work {
    var dueOn: String? = null
    var priority: Int = 0
    var repeat: String? = null
    var group: String? = null
    var inbox: Boolean = false
    var asHabit: Boolean = false
    var remindAt: String? = null
    var remindEarly: Int? = null
    var heardDate = false
    var heardRepeat = false
    var heardPriority = false
    var heardGroup = false
    var heardNotes = false
    var heardRemind = false
}

private const val DAY = "(?:sun(?:day)?|mon(?:day)?|tue(?:s(?:day)?)?|wed(?:nesday)?|thu(?:rs(?:day)?)?|fri(?:day)?|sat(?:urday)?)"

private val DAY_INDEX = mapOf(
    "sun" to 0, "sunday" to 0, "mon" to 1, "monday" to 1, "tue" to 2, "tues" to 2, "tuesday" to 2,
    "wed" to 3, "wednesday" to 3, "thu" to 4, "thurs" to 4, "thursday" to 4, "fri" to 5, "friday" to 5,
    "sat" to 6, "saturday" to 6,
)

fun parseSentence(text: String, today: String, groups: List<String>, prefer: String): Draft {
    val newline = text.indexOf('\n')
    val head = if (newline == -1) text else text.take(newline)
    var notes = if (newline == -1) "" else text.substring(newline + 1).trim()
    val work = Work()
    val occupied = BooleanArray(text.length)
    val colon = findColon(head)
    if (colon > 0 && head.substring(colon + 1).trim().isNotEmpty()) {
        val extra = head.substring(colon + 1).trim()
        notes = if (notes.isEmpty()) extra else "$extra\n$notes"
        occupy(occupied, colon, head.length)
        work.heardNotes = true
    }
    val source = if (colon == -1) head else head.take(colon)
    val hits = collect(source, today, groups)
    var chosen = choose(hits, occupied)
    if (chosen.none { it.role == "time" }) chosen = chosen.filter { it.role != "early" }
    for (field in listOf("date", "repeat", "priority", "group", "kind", "remind")) {
        chosen.filter { it.field == field }.forEach { it.apply(work) }
    }
    if (work.remindAt != null && work.remindEarly == null) work.remindEarly = 0
    if (work.remindAt == null) work.remindEarly = null
    val marks = chosen.map { Mark(it.start, it.end, it.field) }.toMutableList()
    if (work.heardNotes && colon > 0) marks.add(Mark(colon, head.length, "notes"))
    val kind = if (work.asHabit || prefer == "habit") "habit" else "task"
    return Draft(
        title = titleFrom(text, marks),
        notes = notes,
        dueOn = work.dueOn,
        priority = work.priority,
        repeat = work.repeat,
        group = if (work.inbox) null else work.group,
        remindAt = work.remindAt,
        remindEarly = work.remindEarly,
        heardDate = work.heardDate,
        heardRepeat = work.heardRepeat,
        heardPriority = work.heardPriority,
        heardGroup = work.heardGroup,
        heardNotes = work.heardNotes,
        heardRemind = work.heardRemind,
        kind = kind,
        marks = marks,
    )
}

fun omitMarks(text: String, marks: List<Mark>, fields: Set<String>): String {
    val drop = marks.filter { fields.contains(it.field) }.sortedBy { it.start }
    if (drop.isEmpty()) return text
    val out = StringBuilder()
    var cursor = 0
    for (mark in drop) {
        if (mark.start < cursor) continue
        out.append(text.substring(cursor, mark.start))
        cursor = mark.end
    }
    out.append(text.substring(cursor))
    return out.toString().replace(Regex("[ \\t]{2,}"), " ").replace(Regex("^[ \\t]+|[ \\t]+$"), "").trim()
}

private fun collect(head: String, today: String, groups: List<String>): List<Hit> {
    val hits = mutableListOf<Hit>()
    fun add(start: Int, end: Int, field: String, rank: Int, role: String? = null, apply: (Work) -> Unit) {
        if (end > start) hits.add(Hit(start, end, field, rank, role, apply))
    }
    val patterns = listOf(
        Regex("\\b(?:twice\\s+(?:(?:a|per|each)\\s+day|daily)|2\\s+times\\s+(?:a|per)\\s+day)\\b", RegexOption.IGNORE_CASE) to Pair("repeat", 6),
        Regex("\\b(?:every\\s+single\\s+day|every\\s+day|each\\s+day|everyday|every\\s+morning|every\\s+evening|every\\s+night|daily)\\b", RegexOption.IGNORE_CASE) to Pair("repeat", 4),
        Regex("\\b(?:every\\s+weekday|each\\s+weekday|weekdays|on\\s+weekdays)\\b", RegexOption.IGNORE_CASE) to Pair("repeat", 4),
        Regex("\\bevery\\s+(\\d+)\\s+(day|week|month|year)s?\\b", RegexOption.IGNORE_CASE) to Pair("repeat", 5),
        Regex("\\bevery\\s+other\\s+(day|week|month|year)\\b", RegexOption.IGNORE_CASE) to Pair("repeat", 5),
        Regex("\\bevery\\s+($DAY(?:\\s*(?:,|and|&)\\s*$DAY)*)\\b", RegexOption.IGNORE_CASE) to Pair("repeat", 5),
        Regex("\\b(?:today|tonight)\\b", RegexOption.IGNORE_CASE) to Pair("date", 3),
        Regex("\\b(?:tomorrow|tmrw|tmr)\\b", RegexOption.IGNORE_CASE) to Pair("date", 3),
        Regex("\\bnext\\s+week\\b", RegexOption.IGNORE_CASE) to Pair("date", 3),
        Regex("\\bin\\s+(\\d+)\\s+days?\\b", RegexOption.IGNORE_CASE) to Pair("date", 4),
        Regex("\\b($DAY)\\b", RegexOption.IGNORE_CASE) to Pair("date", 2),
        Regex("\\b(?:priority\\s+(high|medium|low|urgent|important)|(high|medium|low|urgent|important)\\s+priority)\\b", RegexOption.IGNORE_CASE) to Pair("priority", 4),
        Regex("\\b(high|medium|low|urgent|important)\\b", RegexOption.IGNORE_CASE) to Pair("priority", 2),
    )
    for ((regex, meta) in patterns) {
        regex.findAll(head).forEach { match ->
            val field = meta.first
            if (field == "priority" && meta.second == 2 && !priorityCanStand(head, match.range.last + 1)) return@forEach
            add(match.range.first, match.range.last + 1, field, meta.second) { draft ->
                when (field) {
                    "repeat" -> {
                        val unit = match.groupValues.getOrNull(1)?.lowercase()
                        val counted = match.groupValues.getOrNull(1)?.toIntOrNull()
                        val countedUnit = match.groupValues.getOrNull(2)?.lowercase()
                        val interval = when {
                            match.value.contains("other", true) && unit in setOf("day", "week", "month", "year") ->
                                "every:2:$unit:${draft.dueOn ?: today}"
                            counted != null && countedUnit in setOf("day", "week", "month", "year") ->
                                "every:$counted:$countedUnit:${draft.dueOn ?: today}"
                            else -> null
                        }
                        if (interval != null) setRepeat(draft, interval, false)
                        else {
                            val rule = when {
                                match.value.contains("twice", true) || match.value.contains("times", true) -> "daily:2"
                                match.value.contains("weekday", true) -> "weekdays"
                                match.groupValues.getOrNull(1)?.isNotBlank() == true && DAY_INDEX.keys.any { match.value.contains(it, true) } -> daysRule(match.groupValues[1])
                                else -> "daily"
                            }
                            setRepeat(draft, rule, true)
                        }
                    }
                    "date" -> {
                        val due = when {
                            match.value.equals("tomorrow", true) || match.value.equals("tmr", true) || match.value.equals("tmrw", true) -> addDays(today, 1)
                            match.value.equals("next week", true) -> addDays(today, 7)
                            match.groupValues.size > 1 && match.groupValues[1].toIntOrNull() != null && match.value.contains("day", true) -> addDays(today, match.groupValues[1].toInt())
                            DAY_INDEX.containsKey(match.value.lowercase()) -> namedDay(today, DAY_INDEX.getValue(match.value.lowercase()))
                            else -> today
                        }
                        setDate(draft, due)
                    }
                    "priority" -> setPriority(draft, match.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: match.value)
                }
            }
        }
    }
    collectTimes(head, hits)
    collectGroups(head, groups, hits)
    return hits
}

private fun collectTimes(head: String, hits: MutableList<Hit>) {
    fun add(start: Int, end: Int, role: String, rank: Int, apply: (Work) -> Unit) {
        hits.add(Hit(start, end, "remind", rank, role, apply))
    }
    data class Clock(val regex: Regex, val rank: Int, val read: (MatchResult) -> String?)
    val clocks = listOf(
        Clock(Regex("\\b(?:at\\s+|by\\s+|@\\s*)?(noon|midnight)\\b", RegexOption.IGNORE_CASE), 5) { match ->
            if (match.groupValues[1].equals("noon", true)) "12:00" else "00:00"
        },
        Clock(Regex("\\b(?:at\\s+|by\\s+|@\\s*)?(\\d{1,2})(?::(\\d{2}))?\\s*(a\\.?m\\.?|p\\.?m\\.?)\\b", RegexOption.IGNORE_CASE), 6) { match ->
            clockFrom(match.groupValues[1].toInt(), match.groupValues[2].toIntOrNull() ?: 0, match.groupValues[3])
        },
        Clock(Regex("\\b(?:at\\s+|by\\s+|@\\s*)?(\\d{1,2}):(\\d{2})\\b"), 5) { match ->
            clockFrom(match.groupValues[1].toInt(), match.groupValues[2].toInt(), null)
        },
        Clock(Regex("\\bat\\s+(\\d{1,2})\\b", RegexOption.IGNORE_CASE), 3) { match ->
            clockFrom(match.groupValues[1].toInt(), 0, null)
        },
    )
    for (clock in clocks) {
        val regex = clock.regex
        val rank = clock.rank
        val read = clock.read
        regex.findAll(head).forEach { match ->
            val time = read(match) ?: return@forEach
            add(match.range.first, match.range.last + 1, "time", rank) { setTime(it, time) }
        }
    }
    val early = listOf(
        Regex("\\b(\\d+)\\s*(?:minutes?|mins?)\\s+early\\b", RegexOption.IGNORE_CASE) to { match: MatchResult -> match.groupValues[1].toInt() },
        Regex("\\bhalf\\s+an\\s+hour\\s+early\\b", RegexOption.IGNORE_CASE) to { _: MatchResult -> 30 },
        Regex("\\b(?:an|one|1)\\s+hour\\s+early\\b", RegexOption.IGNORE_CASE) to { _: MatchResult -> 60 },
        Regex("\\b(\\d+)\\s+hours?\\s+early\\b", RegexOption.IGNORE_CASE) to { match: MatchResult -> match.groupValues[1].toInt() * 60 },
        Regex("\\b(?:a|one|1)\\s+day\\s+early\\b", RegexOption.IGNORE_CASE) to { _: MatchResult -> 1440 },
    )
    for ((regex, minutes) in early) {
        regex.findAll(head).forEach { match ->
            val value = normalizeEarly(minutes(match)) ?: return@forEach
            add(match.range.first, match.range.last + 1, "early", 4) { setEarly(it, value) }
        }
    }
}

private fun collectGroups(head: String, groups: List<String>, hits: MutableList<Hit>) {
    Regex("\\b(?:in|for)\\s+inbox\\b", RegexOption.IGNORE_CASE).findAll(head).forEach { match ->
        hits.add(Hit(match.range.first, match.range.last + 1, "group", 4, null) { setGroup(it, null, true) })
    }
    for (name in groups.sortedByDescending { it.length }) {
        val escaped = Regex.escape(name)
        Regex("\\b(?:in|for)\\s+$escaped\\b", RegexOption.IGNORE_CASE).findAll(head).forEach { match ->
            hits.add(Hit(match.range.first, match.range.last + 1, "group", 4, null) { setGroup(it, name, false) })
        }
        Regex("(?:^|\\s)$escaped\\s*$", RegexOption.IGNORE_CASE).find(head)?.let { match ->
            if (!head.trim().equals(name, true)) {
                val lead = if (match.value.first().isWhitespace()) 1 else 0
                val start = match.range.first + lead
                hits.add(Hit(start, start + name.length, "group", 2, null) { setGroup(it, name, false) })
            }
        }
    }
}

private fun choose(hits: List<Hit>, occupied: BooleanArray): List<Hit> {
    val sorted = hits.sortedWith(compareBy<Hit> { it.start }.thenByDescending { it.rank }.thenByDescending { it.end })
    val taken = mutableListOf<Hit>()
    for (hit in sorted) {
        if ((hit.start until hit.end).any { it < occupied.size && occupied[it] }) continue
        if (taken.any { hit.start < it.end && it.start < hit.end }) continue
        taken.add(hit)
        for (index in hit.start until hit.end) if (index < occupied.size) occupied[index] = true
    }
    return taken
}

private fun setDate(draft: Work, value: String?) {
    if (draft.heardDate || value == null) return
    draft.dueOn = value
    draft.heardDate = true
}

private fun setRepeat(draft: Work, rule: String?, asHabit: Boolean) {
    val next = normalizeRepeat(rule) ?: return
    if (draft.heardRepeat) return
    draft.repeat = next
    draft.asHabit = asHabit
    draft.heardRepeat = true
}

private fun setPriority(draft: Work, word: String) {
    if (draft.heardPriority) return
    draft.priority = when (word.lowercase()) {
        "low" -> 1
        "medium" -> 2
        "high", "urgent", "important" -> 3
        else -> return
    }
    draft.heardPriority = true
}

private fun setGroup(draft: Work, name: String?, inbox: Boolean) {
    if (draft.heardGroup) return
    draft.group = name
    draft.inbox = inbox
    draft.heardGroup = true
}

private fun setTime(draft: Work, value: String) {
    val clock = normalizeClock(value) ?: return
    if (draft.remindAt != null) return
    draft.remindAt = clock
    draft.heardRemind = true
}

private fun setEarly(draft: Work, minutes: Int) {
    draft.remindEarly = normalizeEarly(minutes) ?: return
}

private fun clockFrom(hour: Int, minute: Int, meridian: String?): String? {
    if (minute !in 0..59) return null
    val next = if (meridian != null) {
        if (hour !in 1..12) return null
        val pm = meridian.replace(".", "").startsWith("p", true)
        (hour % 12) + if (pm) 12 else 0
    } else {
        if (hour !in 0..23) return null
        hour
    }
    return "%02d:%02d".format(next, minute)
}

private fun daysRule(text: String): String? {
    val days = Regex(DAY, RegexOption.IGNORE_CASE).findAll(text).mapNotNull { DAY_INDEX[it.value.lowercase()] }.toList()
    return repeatFromDays(days)
}

private fun namedDay(today: String, target: Int): String {
    val current = weekday(today)
    val delta = (target - current + 7) % 7
    return addDays(today, if (delta == 0) 7 else delta)
}

private fun priorityCanStand(head: String, end: Int): Boolean {
    val rest = head.substring(end).trim()
    if (rest.isEmpty()) return true
    val next = rest.substringBefore(' ').lowercase()
    return next in setOf("today", "tomorrow", "at", "every", "in", "for", "on")
}

private fun findColon(head: String): Int {
    var index = head.indexOf(':')
    while (index >= 0) {
        val before = head.getOrNull(index - 1)?.isDigit() == true
        val after = head.getOrNull(index + 1)?.isDigit() == true
        if (!(before && after)) return index
        index = head.indexOf(':', index + 1)
    }
    return -1
}

private fun occupy(occupied: BooleanArray, start: Int, end: Int) {
    for (index in start until end) if (index < occupied.size) occupied[index] = true
}

private fun titleFrom(text: String, marks: List<Mark>): String {
    val sorted = marks.sortedBy { it.start }
    val out = StringBuilder()
    var cursor = 0
    for (mark in sorted) {
        if (mark.start < cursor) continue
        out.append(text.substring(cursor, mark.start.coerceAtMost(text.length)))
        cursor = mark.end
    }
    if (cursor < text.length) out.append(text.substring(cursor))
    return out.toString().replace(Regex("[ \\t]{2,}"), " ").replace(Regex("^[ \\t]+|[ \\t]+$"), "").replace(Regex("\\s+"), " ").trim()
}
