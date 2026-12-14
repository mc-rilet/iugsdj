package com.example.rasp
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class ScheduleWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = render(c, m, ids)

    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == Intent.ACTION_TIME_CHANGED || i.action == Intent.ACTION_TIMEZONE_CHANGED) {
            val m = AppWidgetManager.getInstance(c)
            render(c, m, m.getAppWidgetIds(ComponentName(c, ScheduleWidget::class.java)))
        }
    }

    private fun nextSchoolDate(from: LocalDate): LocalDate {
        var date = from.plusDays(1)
        while (DAYS[date.dayOfWeek].isNullOrEmpty()) date = date.plusDays(1)
        return date
    }

    private fun render(c: Context, m: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val now = LocalDateTime.now()
        val t = now.toLocalTime()
        val today = now.toLocalDate()
        val day = DAYS[today.dayOfWeek] ?: emptyList()
        val cur = day.indices.firstOrNull { t >= SLOTS[it].first && t < SLOTS[it].second } ?: -1
        val nxt = if (cur >= 0) cur + 1 else day.indices.firstOrNull { t < SLOTS[it].first } ?: -1

        // До первого урока показываем план на сегодня.
        // После последнего урока и в выходные — ближайший следующий учебный день.
        val previewDate = when {
            day.isEmpty() -> nextSchoolDate(today)
            cur < 0 && nxt == 0 -> today
            cur < 0 && nxt == -1 -> nextSchoolDate(today)
            else -> null
        }
        val previewLessons = previewDate?.let { DAYS[it.dayOfWeek] ?: emptyList() } ?: emptyList()

        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        fun hm(x: LocalTime) = x.format(fmt)
        val v = RemoteViews(c.packageName, R.layout.widget)
        var trigger: LocalDateTime

        if (cur >= 0) {
            v.setViewVisibility(R.id.daySchedule, View.GONE)
            v.setViewVisibility(R.id.name, View.VISIBLE)
            v.setViewVisibility(R.id.time, View.VISIBLE)
            v.setViewVisibility(R.id.next, View.VISIBLE)
            val (s, e) = SLOTS[cur]
            val (name, info) = day[cur]
            v.setTextViewText(R.id.head, "Сейчас · ${cur + 1}-й урок")
            v.setTextViewText(R.id.name, name)
            v.setTextViewText(R.id.time, "${hm(s)}–${hm(e)} · $info")
            v.setViewVisibility(R.id.timer, View.VISIBLE)
            v.setViewVisibility(R.id.bar, View.VISIBLE)
            v.setChronometerCountDown(R.id.timer, true)
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + Duration.between(t, e).toMillis(), "осталось %s", true)
            v.setProgressBar(R.id.bar, Duration.between(s, e).toMinutes().toInt(), Duration.between(s, t).toMinutes().toInt(), false)
            trigger = minOf(today.atTime(e), now.plusMinutes(1))
        } else if (previewDate != null && previewLessons.isNotEmpty()) {
            v.setViewVisibility(R.id.timer, View.GONE)
            v.setViewVisibility(R.id.bar, View.GONE)
            v.setViewVisibility(R.id.name, View.GONE)
            v.setViewVisibility(R.id.time, View.GONE)
            v.setViewVisibility(R.id.next, View.GONE)
            v.setViewVisibility(R.id.daySchedule, View.VISIBLE)

            val dayName = previewDate.dayOfWeek
                .getDisplayName(TextStyle.FULL, Locale("ru"))
                .replaceFirstChar { it.titlecase(Locale("ru")) }
            val heading = when (previewDate) {
                today -> "Расписание на сегодня"
                today.plusDays(1) -> "Расписание на завтра"
                else -> "Следующий учебный день · $dayName"
            }
            v.setTextViewText(R.id.head, heading)

            val fullSchedule = previewLessons.mapIndexed { index, lesson ->
                val (start, end) = SLOTS[index]
                "${index + 1}. ${hm(start)}–${hm(end)}  ${lesson.first}"
            }.joinToString("\n")
            v.setTextViewText(R.id.daySchedule, fullSchedule)

            // Утренний список переключается на режим текущего урока в 08:00.
            // Вечерний/выходной список становится расписанием текущего дня после полуночи.
            trigger = if (previewDate == today) {
                today.atTime(SLOTS[0].first)
            } else {
                previewDate.atStartOfDay().plusMinutes(1)
            }
        } else {
            v.setViewVisibility(R.id.daySchedule, View.GONE)
            v.setViewVisibility(R.id.name, View.VISIBLE)
            v.setViewVisibility(R.id.time, View.VISIBLE)
            v.setViewVisibility(R.id.next, View.VISIBLE)
            v.setViewVisibility(R.id.timer, View.GONE)
            v.setViewVisibility(R.id.bar, View.GONE)
            v.setTextViewText(R.id.head, if (nxt > 0) "Перемена" else "Уроки закончились")
            v.setTextViewText(R.id.name, "")
            v.setTextViewText(R.id.time, "")
            trigger = if (nxt >= 0) today.atTime(SLOTS[nxt].first) else today.plusDays(1).atStartOfDay().plusMinutes(1)
        }

        val nextText = if (nxt >= 0 && nxt < day.size) {
            "Далее: ${day[nxt].first} · ${hm(SLOTS[nxt].first)} · ${day[nxt].second}"
        } else {
            val nextDate = nextSchoolDate(today)
            val nextDay = DAYS[nextDate.dayOfWeek].orEmpty()
            "Дальше · ${nextDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ru"))}: ${nextDay.firstOrNull()?.first.orEmpty()} · ${hm(SLOTS[0].first)}"
        }
        v.setTextViewText(R.id.next, nextText)

        val pi = PendingIntent.getBroadcast(
            c, 0,
            Intent(c, ScheduleWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        c.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.RTC, trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000, pi
        )
        v.setOnClickPendingIntent(R.id.root, pi)
        ids.forEach { m.updateAppWidget(it, v) }
    }
}
