package com.example.rasp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalTime

data class Lesson(val start: String, val end: String, val subject: String, val details: String = "") {
    fun startTime() = LocalTime.parse(start)
    fun endTime() = LocalTime.parse(end)
}

object ScheduleStore {
    private const val PREFS = "user_schedule"
    private const val KEY = "days"
    val days = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    val dayNames = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")

    fun read(context: Context): Map<DayOfWeek, List<Lesson>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw == null) return defaultSchedule()
        return try {
            val root = JSONObject(raw)
            days.mapIndexedNotNull { i, day ->
                val arr = root.optJSONArray(day.value.toString()) ?: return@mapIndexedNotNull null
                day to (0 until arr.length()).mapNotNull { j ->
                    val o = arr.optJSONObject(j) ?: return@mapNotNull null
                    Lesson(o.optString("start"), o.optString("end"), o.optString("subject"), o.optString("details"))
                }
            }.toMap()
        } catch (_: Exception) { defaultSchedule() }
    }

    fun save(context: Context, data: Map<DayOfWeek, List<Lesson>>) {
        val root = JSONObject()
        days.forEach { day ->
            val arr = JSONArray()
            data[day].orEmpty().forEach { lesson ->
                arr.put(JSONObject().put("start", lesson.start).put("end", lesson.end)
                    .put("subject", lesson.subject).put("details", lesson.details))
            }
            root.put(day.value.toString(), arr)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, root.toString()).apply()
    }

    fun replaceDay(context: Context, day: DayOfWeek, lessons: List<Lesson>) {
        val data = read(context).toMutableMap()
        data[day] = lessons.sortedBy { it.startTime() }
        save(context, data)
    }

    fun defaultSchedule(): Map<DayOfWeek, List<Lesson>> = DAYS.mapValues { (_, entries) ->
        entries.mapIndexed { i, pair ->
            Lesson(SLOTS[i].first.toString(), SLOTS[i].second.toString(), pair.first, pair.second)
        }
    }
}
