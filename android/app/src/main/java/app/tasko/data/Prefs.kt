package app.tasko.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

object Prefs {
    private const val FILE = "tasko"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_NAME = "name"
    private const val KEY_THEME = "theme"
    private const val KEY_ASKED = "asked_notifications"
    private const val KEY_POSTPONE_A = "postpone_a"
    private const val KEY_POSTPONE_B = "postpone_b"
    private const val KEY_TOKEN = "account_token"
    private const val KEY_WIDGET_TAB = "widget_tab"
    private const val KEY_ANYTIME = "show_anytime"
    private const val KEY_GROUP_TASKS = "group_tasks"
    private const val KEY_COMPLETED_EXPANDED = "completed_expanded"
    private const val KEY_SWIPE_START = "swipe_start"
    private const val KEY_SWIPE_END = "swipe_end"
    private const val KEY_AGENDA = "agenda_on"
    private const val KEY_AGENDA_TIME = "agenda_time"
    private const val KEY_DAY_EXPANDED = "day_expanded"
    private const val KEY_NAV_ORDER = "nav_order"

    val POSTPONE_CHOICES = listOf(5, 10, 15, 30, 45, 60, 90, 120)

    fun baseUrl(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_BASE_URL, "").orEmpty()

    fun setBaseUrl(context: Context, url: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_BASE_URL, url).apply()
    }

    fun name(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_NAME, "").orEmpty()

    fun setName(context: Context, name: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_NAME, name).apply()
    }

    fun accountToken(context: Context): String =
        prefs(context).getString(KEY_TOKEN, "").orEmpty()

    fun setAccountToken(context: Context, token: String) {
        prefs(context).edit().putString(KEY_TOKEN, token).apply()
    }

    fun clearAccount(context: Context) {
        prefs(context).edit().remove(KEY_TOKEN).apply()
    }

    fun boardConnection(context: Context) = callbackFlow {
        val store = prefs(context)
        fun sendConnection() {
            trySend(baseUrl(context) to accountToken(context))
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == KEY_BASE_URL || key == KEY_TOKEN) sendConnection()
        }
        store.registerOnSharedPreferenceChangeListener(listener)
        sendConnection()
        awaitClose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun widgetTab(context: Context): String =
        if (prefs(context).getString(KEY_WIDGET_TAB, "task") == "habit") "habit" else "task"

    fun setWidgetTab(context: Context, tab: String) {
        prefs(context).edit().putString(KEY_WIDGET_TAB, if (tab == "habit") "habit" else "task").commit()
    }

    val SWIPE_ACTIONS = listOf("done", "actions", "wontdo", "open", "off")

    fun swipeStart(context: Context): String = swipeAction(context, KEY_SWIPE_START, "done")

    fun swipeEnd(context: Context): String = swipeAction(context, KEY_SWIPE_END, "actions")

    fun setSwipeStart(context: Context, action: String) {
        if (action in SWIPE_ACTIONS) prefs(context).edit().putString(KEY_SWIPE_START, action).apply()
    }

    fun setSwipeEnd(context: Context, action: String) {
        if (action in SWIPE_ACTIONS) prefs(context).edit().putString(KEY_SWIPE_END, action).apply()
    }

    fun swipeLabel(action: String): String = when (action) {
        "actions" -> "Actions"
        "wontdo" -> "Won't do"
        "open" -> "Open"
        "off" -> "Off"
        else -> "Done"
    }

    private fun swipeAction(context: Context, key: String, fallback: String): String {
        val value = prefs(context).getString(key, fallback)
        return if (value in SWIPE_ACTIONS) value!! else fallback
    }

    fun agendaEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AGENDA, true)

    fun setAgendaEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_AGENDA, on).apply()
    }

    fun agendaTime(context: Context): String {
        val value = prefs(context).getString(KEY_AGENDA_TIME, "07:30")
        return if (value != null && Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(value)) value else "07:30"
    }

    fun setAgendaTime(context: Context, value: String) {
        if (Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(value)) prefs(context).edit().putString(KEY_AGENDA_TIME, value).apply()
    }

    fun showAnytime(context: Context): Boolean = prefs(context).getBoolean(KEY_ANYTIME, true)

    fun groupHabits(context: Context): Boolean = prefs(context).getBoolean("group_habits", true)

    fun setGroupHabits(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("group_habits", enabled).apply()
    }

    fun groupTasks(context: Context): Boolean = prefs(context).getBoolean(KEY_GROUP_TASKS, true)

    fun wontExpanded(context: Context): Boolean = prefs(context).getBoolean("wont_expanded", false)

    fun setWontExpanded(context: Context, expanded: Boolean) {
        prefs(context).edit().putBoolean("wont_expanded", expanded).apply()
    }

    fun completedExpanded(context: Context): Boolean = prefs(context).getBoolean(KEY_COMPLETED_EXPANDED, false)

    fun setCompletedExpanded(context: Context, expanded: Boolean) {
        prefs(context).edit().putBoolean(KEY_COMPLETED_EXPANDED, expanded).apply()
    }

    fun setGroupTasks(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GROUP_TASKS, enabled).apply()
    }

    fun setShowAnytime(context: Context, show: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANYTIME, show).apply()
    }

    fun theme(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_THEME, "system") ?: "system"

    fun setTheme(context: Context, theme: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_THEME, theme).apply()
    }

    fun askedNotifications(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_ASKED, false)

    fun setAskedNotifications(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_ASKED, true).apply()
    }

    fun postponeFirst(context: Context): Int = postpone(context, KEY_POSTPONE_A, 30)

    fun postponeSecond(context: Context): Int = postpone(context, KEY_POSTPONE_B, 60)

    fun setPostponeFirst(context: Context, minutes: Int) {
        if (minutes in POSTPONE_CHOICES) prefs(context).edit().putInt(KEY_POSTPONE_A, minutes).apply()
    }

    fun setPostponeSecond(context: Context, minutes: Int) {
        if (minutes in POSTPONE_CHOICES) prefs(context).edit().putInt(KEY_POSTPONE_B, minutes).apply()
    }

    fun postponeLabel(minutes: Int): String = when (minutes) {
        60 -> "1 hour"
        120 -> "2 hours"
        else -> "$minutes min"
    }

    fun postponeAction(minutes: Int): String = when (minutes) {
        60 -> "Postpone 1 hour"
        120 -> "Postpone 2 hours"
        else -> "Postpone $minutes mins"
    }

    fun minutesForLabel(label: String): Int? = POSTPONE_CHOICES.firstOrNull { postponeLabel(it) == label }

    private fun postpone(context: Context, key: String, fallback: Int): Int {
        val value = prefs(context).getInt(key, fallback)
        return if (value in POSTPONE_CHOICES) value else fallback
    }

    val NAV_ITEMS = listOf("projects", "tasks", "habits", "day")

    fun navOrder(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_NAV_ORDER, null)
        val list = raw?.split(",")?.map { it.trim() }?.filter { it in NAV_ITEMS } ?: emptyList()
        val result = list.toMutableList()
        NAV_ITEMS.forEach { if (it !in result) result += it }
        return result
    }

    fun setNavOrder(context: Context, order: List<String>) {
        val valid = order.filter { it in NAV_ITEMS }
        prefs(context).edit().putString(KEY_NAV_ORDER, valid.joinToString(",")).apply()
    }

    fun dayExpanded(context: Context): Boolean = prefs(context).getBoolean(KEY_DAY_EXPANDED, true)

    fun setDayExpanded(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_DAY_EXPANDED, on).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun normalize(raw: String): String? {
        val text = raw.trim().trimEnd('/')
        if (text.isEmpty()) return null
        return if (text.startsWith("http://") || text.startsWith("https://")) text else "http://$text"
    }
}
