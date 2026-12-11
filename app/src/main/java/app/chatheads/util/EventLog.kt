package app.chatheads.util

import android.content.Context
import org.json.JSONArray

/** Small rolling log of what the listener did with each notification, shown under Home → Diagnostics. */
object EventLog {
    private const val PREFS = "event_log"
    private const val KEY = "events"
    private const val MAX = 150

    data class Event(val time: Long, val pkg: String, val message: String)

    @Synchronized
    fun add(context: Context, pkg: String, message: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        arr.put(JSONArray().put(System.currentTimeMillis()).put(pkg).put(message))
        val trimmed = JSONArray()
        val start = (arr.length() - MAX).coerceAtLeast(0)
        for (i in start until arr.length()) trimmed.put(arr.get(i))
        prefs.edit().putString(KEY, trimmed.toString()).apply()
    }

    fun read(context: Context): List<Event> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            runCatching { arr.getJSONArray(i).let { Event(it.getLong(0), it.getString(1), it.getString(2)) } }.getOrNull()
        }.reversed()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
