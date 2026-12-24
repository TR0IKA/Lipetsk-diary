package ru.troika.diary

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class UserData(
    val done: Set<String> = emptySet(),
    val marks: List<Mark> = emptyList(),
    val homework: List<Homework> = emptyList(),
)

/** Всё хранится на устройстве, поэтому дневник открывается без интернета. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("diary", Context.MODE_PRIVATE)

    fun settings(): Settings = runCatching { Settings.fromJson(JSONObject(prefs.getString("settings", null)!!)) }.getOrDefault(Settings())

    fun save(s: Settings) = prefs.edit().putString("settings", s.toJson().toString()).apply()

    fun data(): UserData = runCatching {
        val o = JSONObject(prefs.getString("data", null)!!)
        fun <T> list(key: String, read: (JSONObject) -> T): List<T> {
            val a = o.getJSONArray(key)
            return (0 until a.length()).map { read(a.getJSONObject(it)) }
        }
        val done = o.getJSONArray("done")
        UserData(
            done = (0 until done.length()).map { done.getString(it) }.toSet(),
            marks = list("marks") { Mark(it.getString("subject"), it.getInt("value"), LocalDate.parse(it.getString("date")), true) },
            homework = list("homework") { Homework(it.getString("id"), it.getString("subject"), it.getString("text"), LocalDate.parse(it.getString("date"))) },
        )
    }.getOrDefault(UserData())

    fun save(d: UserData) {
        val o = JSONObject()
            .put("done", JSONArray(d.done.toList()))
            .put("marks", JSONArray(d.marks.map { JSONObject().put("subject", it.subject).put("value", it.value).put("date", it.date.toString()) }))
            .put("homework", JSONArray(d.homework.map { JSONObject().put("id", it.id).put("subject", it.subject).put("text", it.text).put("date", it.date.toString()) }))
        prefs.edit().putString("data", o.toString()).apply()
    }
}
