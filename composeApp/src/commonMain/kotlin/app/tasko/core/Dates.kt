package app.tasko.core

import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
val DAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

fun pad(n: Int): String = n.toString().padStart(2, '0')

/** Day of week with Sunday = 0, as in JavaScript. */
val LocalDate.dow: Int get() = dayOfWeek.isoDayNumber % 7

val LocalDate.key: String get() = toString()

fun day(k: String): LocalDate = LocalDate.parse(k)

fun LocalDate.addDays(n: Int): LocalDate = if (n >= 0) plus(n, DateTimeUnit.DAY) else minus(-n, DateTimeUnit.DAY)

fun daysIn(year: Int, month: Int): Int {
    val first = LocalDate(year, month, 1)
    return first.daysUntil(first.plus(1, DateTimeUnit.MONTH))
}

fun firstOfMonth(d: LocalDate): LocalDate = LocalDate(d.year, d.monthNumber, 1)

fun LocalDate.addMonths(n: Int): LocalDate {
    val base = firstOfMonth(this).let { if (n >= 0) it.plus(n, DateTimeUnit.MONTH) else it.minus(-n, DateTimeUnit.MONTH) }
    return LocalDate(base.year, base.monthNumber, minOf(dayOfMonth, daysIn(base.year, base.monthNumber)))
}

/** Whole days from [b] to [a] (positive when a is later). */
fun dayDiff(a: LocalDate, b: LocalDate): Int = b.daysUntil(a)

fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

fun nowMin(): Int {
    val t = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return t.hour * 60 + t.minute
}

fun nowHour(): Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour

fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

fun mins(t: String): Int {
    val p = t.split(":")
    return p[0].toInt() * 60 + p[1].toInt()
}

fun weekStartOf(d: LocalDate, ws: Int): LocalDate = d.addDays(-((d.dow - ws + 7) % 7))

class MonthGrid(val rows: Int, val cells: List<LocalDate>, val month: Int, val rowIdx: Int)

/** Calendar page for the month containing [a], starting weeks on [ws] (1 = Monday). */
fun grid(a: LocalDate, ws: Int): MonthGrid {
    val first = firstOfMonth(a)
    val off = (first.dow - ws + 7) % 7
    val dim = daysIn(a.year, a.monthNumber)
    val rows = (off + dim + 6) / 7
    val start = first.addDays(-off)
    return MonthGrid(rows, List(rows * 7) { start.addDays(it) }, a.monthNumber, (off + a.dayOfMonth - 1) / 7)
}

fun shortDay(d: LocalDate): String = DAYS[d.dow].take(3) + " " + d.dayOfMonth + " " + MONTHS[d.monthNumber - 1].take(3)

/** "Today · Fri 1 Jan", "Tomorrow · …", "Yesterday · …" or just "Mon 18 Jan". */
fun relDay(k: String, today: LocalDate): String {
    val d = day(k)
    val base = shortDay(d)
    return when (dayDiff(d, today)) {
        0 -> "Today · $base"
        1 -> "Tomorrow · $base"
        -1 -> "Yesterday · $base"
        else -> base
    }
}

fun relHead(k: String, today: LocalDate): String = relDay(k, today).split(" · ").first()
fun relTail(k: String, today: LocalDate): String = relDay(k, today).split(" · ").last()

fun periodKey(h: Habit, d: LocalDate, weekStart: Int): String = when (h.period) {
    "week" -> h.id + "|w" + weekStartOf(d, weekStart).key
    "month" -> h.id + "|m" + d.year + "-" + d.monthNumber
    else -> h.id + "|" + d.key
}
