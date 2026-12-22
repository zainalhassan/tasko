package app.tasko.data

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class Interval(val count: Int, val unit: String, val anchor: String)

private val WEEKDAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val SHORT = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

fun addDays(iso: String, count: Int): String = LocalDate.parse(iso).plusDays(count.toLong()).toString()

private fun validDay(iso: String): Boolean = runCatching { LocalDate.parse(iso) }.isSuccess

private fun shiftMonths(anchor: String, count: Int): String {
    val date = LocalDate.parse(anchor)
    val target = date.withDayOfMonth(1).plusMonths(count.toLong())
    return target.withDayOfMonth(minOf(date.dayOfMonth, target.lengthOfMonth())).toString()
}

private fun shiftYears(anchor: String, count: Int): String {
    val date = LocalDate.parse(anchor)
    val target = LocalDate.of(date.year + count, date.month, 1)
    return target.withDayOfMonth(minOf(date.dayOfMonth, target.lengthOfMonth())).toString()
}

private fun everyOf(rule: String): Interval? {
    val match = Regex("^every:(\\d+):(day|week|month|year):(\\d{4}-\\d{2}-\\d{2})$").matchEntire(rule) ?: return null
    val count = match.groupValues[1].toInt()
    val anchor = match.groupValues[3]
    if (count !in 1..99 || !validDay(anchor)) return null
    return Interval(count, match.groupValues[2], anchor)
}

private fun spanOf(every: Interval): Int = if (every.unit == "week") every.count * 7 else every.count

private fun hitsEvery(every: Interval, day: String): Boolean {
    if (day < every.anchor) return false
    if (every.unit == "day" || every.unit == "week") {
        val between = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(every.anchor), LocalDate.parse(day))
        return between % spanOf(every) == 0L
    }
    val date = LocalDate.parse(day)
    val start = LocalDate.parse(every.anchor)
    if (every.unit == "month") {
        val diff = (date.year - start.year) * 12 + (date.monthValue - start.monthValue)
        if (diff < 0 || diff % every.count != 0) return false
        return date.dayOfMonth == minOf(start.dayOfMonth, date.lengthOfMonth())
    }
    val diff = date.year - start.year
    if (diff < 0 || diff % every.count != 0) return false
    return date.monthValue == start.monthValue && date.dayOfMonth == minOf(start.dayOfMonth, date.lengthOfMonth())
}

private fun nextEvery(every: Interval, from: String): String {
    if (from < every.anchor) return every.anchor
    if (every.unit == "day" || every.unit == "week") {
        val between = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(every.anchor), LocalDate.parse(from))
        val steps = (between / spanOf(every)) + 1
        return addDays(every.anchor, (steps * spanOf(every)).toInt())
    }
    val date = LocalDate.parse(from)
    val start = LocalDate.parse(every.anchor)
    if (every.unit == "month") {
        val diff = maxOf(0, (date.year - start.year) * 12 + (date.monthValue - start.monthValue))
        val k = (diff / every.count) * every.count
        var cursor = shiftMonths(every.anchor, k)
        if (cursor <= from) cursor = shiftMonths(every.anchor, k + every.count)
        if (cursor <= from) cursor = shiftMonths(every.anchor, k + every.count * 2)
        return cursor
    }
    val diff = maxOf(0, date.year - start.year)
    val k = (diff / every.count) * every.count
    var cursor = shiftYears(every.anchor, k)
    if (cursor <= from) cursor = shiftYears(every.anchor, k + every.count)
    if (cursor <= from) cursor = shiftYears(every.anchor, k + every.count * 2)
    return cursor
}

fun intervalOf(repeat: String?): Interval? {
    val rule = normalizeRepeat(repeat) ?: return null
    return everyOf(rule)
}

fun intervalRule(count: Int, unit: String, start: String): String? = normalizeRepeat("every:${count.coerceIn(1, 99)}:$unit:$start")

fun weekday(iso: String): Int = LocalDate.parse(iso).dayOfWeek.value % 7

fun normalizeRepeat(value: String?): String? {
    val text = value?.trim()?.lowercase() ?: return null
    if (text == "daily" || text == "daily:2" || text == "weekdays") return text
    Regex("^monthly:(\\d{1,2})$").matchEntire(text)?.let { match ->
        val day = match.groupValues[1].toInt()
        return if (day in 1..31) "monthly:$day" else null
    }
    if (Regex("^every:(\\d+):(day|week|month|year):(\\d{4}-\\d{2}-\\d{2})$").matches(text)) return if (everyOf(text) != null) text else null
    val days = Regex("^days:([0-6](?:,[0-6])*)$").matchEntire(text) ?: return null
    val list = days.groupValues[1].split(",").map { it.toInt() }.toSortedSet()
    if (list.size == 7) return "daily"
    if (list.joinToString(",") == "1,2,3,4,5") return "weekdays"
    return "days:${list.joinToString(",")}"
}

fun repeatLabel(repeat: String?): String {
    val rule = normalizeRepeat(repeat) ?: "daily"
    if (rule == "daily:2") return "Twice a day"
    if (rule == "daily") return "Every day"
    if (rule == "weekdays") return "Weekdays"
    if (rule.startsWith("monthly:")) return "Every month"
    everyOf(rule)?.let { every ->
        return if (every.count == 1) "Every ${every.unit}" else "Every ${every.count} ${every.unit}s"
    }
    val nums = rule.removePrefix("days:").split(",").map { it.toInt() }
    if (nums.size == 1) return "Every ${WEEKDAYS[nums[0]]}"
    if (nums.size == 2) return "Every ${SHORT[nums[0]]} and ${SHORT[nums[1]]}"
    return "Every ${nums.dropLast(1).joinToString(", ") { SHORT[it] }} and ${SHORT[nums.last()]}"
}

fun priorityLabel(priority: Int): String? = when {
    priority >= 3 -> "High"
    priority == 2 -> "Medium"
    priority == 1 -> "Low"
    else -> null
}

fun occursOn(repeat: String?, day: String): Boolean {
    val rule = normalizeRepeat(repeat) ?: "daily"
    if (rule == "daily" || rule == "daily:2") return true
    val current = weekday(day)
    if (rule == "weekdays") return current in 1..5
    if (rule.startsWith("days:")) return rule.removePrefix("days:").split(",").map { it.toInt() }.contains(current)
    if (rule.startsWith("monthly:")) {
        val want = rule.removePrefix("monthly:").toInt()
        val date = LocalDate.parse(day)
        return date.dayOfMonth == minOf(want, date.lengthOfMonth())
    }
    everyOf(rule)?.let { return hitsEvery(it, day) }
    return true
}

fun nextAfter(repeat: String, from: String): String {
    val rule = normalizeRepeat(repeat) ?: "daily"
    if (rule == "daily" || rule == "daily:2") return addDays(from, 1)
    if (rule == "weekdays" || rule.startsWith("days:")) {
        val allowed = if (rule == "weekdays") setOf(1, 2, 3, 4, 5) else rule.removePrefix("days:").split(",").map { it.toInt() }.toSet()
        var cursor = addDays(from, 1)
        repeat(7) {
            if (allowed.contains(weekday(cursor))) return cursor
            cursor = addDays(cursor, 1)
        }
        return cursor
    }
    if (rule.startsWith("monthly:")) {
        val want = rule.removePrefix("monthly:").toInt()
        val date = LocalDate.parse(from)
        val target = minOf(want, date.lengthOfMonth())
        if (target > date.dayOfMonth) return date.withDayOfMonth(target).toString()
        val next = date.plusMonths(1)
        return next.withDayOfMonth(minOf(want, next.lengthOfMonth())).toString()
    }
    everyOf(rule)?.let { return nextEvery(it, from) }
    return addDays(from, 1)
}

fun onOrAfter(repeat: String, from: String): String = if (occursOn(repeat, from)) from else nextAfter(repeat, from)

fun daysOf(repeat: String?): List<Int> {
    val rule = normalizeRepeat(repeat) ?: return emptyList()
    if (rule == "daily" || rule == "daily:2") return listOf(0, 1, 2, 3, 4, 5, 6)
    if (rule == "weekdays") return listOf(1, 2, 3, 4, 5)
    if (rule.startsWith("days:")) return rule.removePrefix("days:").split(",").map { it.toInt() }
    return emptyList()
}

fun repeatFromDays(days: List<Int>): String? {
    val list = days.toSortedSet()
    if (list.isEmpty()) return null
    return normalizeRepeat("days:${list.joinToString(",")}")
}

val REMIND_EARLY = listOf(0, 5, 15, 30, 60, 1440)

fun normalizeClock(value: String?): String? {
    val match = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$").matchEntire(value?.trim() ?: return null) ?: return null
    return "${match.groupValues[1]}:${match.groupValues[2]}"
}

fun normalizeEarly(value: Int?): Int? = if (value != null && REMIND_EARLY.contains(value)) value else null

fun clockLabel(time: String): String {
    val hour = time.substringBefore(":").toInt()
    val minute = time.substringAfter(":")
    val suffix = if (hour >= 12) "PM" else "AM"
    val shown = if (hour % 12 == 0) 12 else hour % 12
    return "$shown:$minute $suffix"
}

fun earlyLabel(early: Int): String = when (early) {
    0 -> "On time"
    60 -> "1 hour early"
    1440 -> "1 day early"
    else -> "$early min early"
}

fun remindLabel(time: String?, early: Int?): String? {
    if (time == null || early == null) return null
    if (early == 0) return clockLabel(time)
    return "${clockLabel(time)} · ${earlyLabel(early)}"
}

fun dayName(focus: String, today: String): String = when (focus) {
    today -> "Today"
    addDays(today, 1) -> "Tomorrow"
    addDays(today, -1) -> "Yesterday"
    else -> LocalDate.parse(focus).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) + " " +
        LocalDate.parse(focus).month.getDisplayName(TextStyle.SHORT, Locale.US) + " " +
        LocalDate.parse(focus).dayOfMonth
}

fun weekdayLetter(iso: String): String = SHORT[weekday(iso)].take(1)

fun fireAt(anchor: String, time: String, early: Int): Pair<String, String> {
    val hour = time.substringBefore(":").toInt()
    val minute = time.substringAfter(":").toInt()
    var total = hour * 60 + minute - early
    var day = anchor
    while (total < 0) {
        total += 1440
        day = addDays(day, -1)
    }
    return day to "%02d:%02d".format(total / 60, total % 60)
}
