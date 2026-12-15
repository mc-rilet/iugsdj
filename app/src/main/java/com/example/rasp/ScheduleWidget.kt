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
        if (i.action == Intent.ACTION_TIME_CHANGED || i.action == Intent.ACTION_TIMEZONE_CHANGED ||
            i.action == "com.example.rasp.SCHEDULE_CHANGED") {
            val m = AppWidgetManager.getInstance(c)
            render(c, m, m.getAppWidgetIds(ComponentName(c, ScheduleWidget::class.java)))
        }
    }
    private fun nextSchoolDate(from: LocalDate, data: Map<java.time.DayOfWeek, List<Lesson>>): LocalDate {
        var date = from.plusDays(1)
        while (data[date.dayOfWeek].isNullOrEmpty()) date = date.plusDays(1)
        return date
    }
    private fun render(c: Context, m: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val data = ScheduleStore.read(c)
        val now = LocalDateTime.now(); val t = now.toLocalTime(); val today = now.toLocalDate()
        val day = data[today.dayOfWeek].orEmpty()
        val cur = day.indices.firstOrNull { t >= day[it].startTime() && t < day[it].endTime() } ?: -1
        val nxt = if (cur >= 0) cur + 1 else day.indices.firstOrNull { t < day[it].startTime() } ?: -1
        val previewDate = when {
            day.isEmpty() -> nextSchoolDate(today, data)
            cur < 0 && nxt == 0 -> today
            cur < 0 && nxt == -1 -> nextSchoolDate(today, data)
            else -> null
        }
        val preview = previewDate?.let { data[it.dayOfWeek].orEmpty() }.orEmpty()
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        fun hm(x: LocalTime) = x.format(fmt)
        val v = RemoteViews(c.packageName, R.layout.widget)
        val chosenTextColor = WidgetStyle.textColor(c)
        listOf(R.id.head, R.id.daySchedule, R.id.name, R.id.time, R.id.timer, R.id.next).forEach { viewId ->
            v.setTextColor(viewId, chosenTextColor)
        }
        val customBackground = WidgetStyle.background(c)
        if (customBackground != null) {
            v.setImageViewBitmap(R.id.backgroundImage, customBackground)
            v.setViewVisibility(R.id.backgroundImage, View.VISIBLE)
            v.setViewVisibility(R.id.backgroundOverlay, View.VISIBLE)
        } else {
            v.setViewVisibility(R.id.backgroundImage, View.GONE)
            v.setViewVisibility(R.id.backgroundOverlay, View.GONE)
        }
        var trigger: LocalDateTime
        if (cur >= 0) {
            val lesson = day[cur]
            v.setViewVisibility(R.id.daySchedule, View.GONE); v.setViewVisibility(R.id.name, View.VISIBLE)
            v.setViewVisibility(R.id.time, View.VISIBLE); v.setViewVisibility(R.id.next, View.VISIBLE)
            v.setTextViewText(R.id.head, "Сейчас · ${cur + 1}-й урок")
            v.setTextViewText(R.id.name, lesson.subject)
            v.setTextViewText(R.id.time, "${hm(lesson.startTime())}–${hm(lesson.endTime())} · ${lesson.details}")
            v.setViewVisibility(R.id.timer, View.VISIBLE); v.setViewVisibility(R.id.bar, View.VISIBLE)
            v.setChronometerCountDown(R.id.timer, true)
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + Duration.between(t, lesson.endTime()).toMillis(), "осталось %s", true)
            v.setProgressBar(R.id.bar, Duration.between(lesson.startTime(), lesson.endTime()).toMinutes().toInt(),
                Duration.between(lesson.startTime(), t).toMinutes().toInt(), false)
            trigger = minOf(today.atTime(lesson.endTime()), now.plusMinutes(1))
        } else if (previewDate != null && preview.isNotEmpty()) {
            v.setViewVisibility(R.id.timer, View.GONE); v.setViewVisibility(R.id.bar, View.GONE)
            v.setViewVisibility(R.id.name, View.GONE); v.setViewVisibility(R.id.time, View.GONE)
            v.setViewVisibility(R.id.next, View.GONE); v.setViewVisibility(R.id.daySchedule, View.VISIBLE)
            val dayName = previewDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ru"))
            v.setTextViewText(R.id.head, if (previewDate == today) "Расписание на сегодня" else "Расписание на день · $dayName")
            v.setTextViewText(R.id.daySchedule, preview.mapIndexed { index, lesson ->
                "${index + 1}. ${lesson.start}–${lesson.end}  ${lesson.subject}"
            }.joinToString("\n"))
            trigger = if (previewDate == today) today.atTime(preview.first().startTime())
                else previewDate.atStartOfDay().plusMinutes(1)
        } else {
            v.setViewVisibility(R.id.daySchedule, View.GONE); v.setViewVisibility(R.id.name, View.VISIBLE)
            v.setViewVisibility(R.id.time, View.VISIBLE); v.setViewVisibility(R.id.next, View.VISIBLE)
            v.setViewVisibility(R.id.timer, View.GONE); v.setViewVisibility(R.id.bar, View.GONE)
            v.setTextViewText(R.id.head, if (nxt > 0) "Перемена" else "Расписание на день")
            v.setTextViewText(R.id.name, ""); v.setTextViewText(R.id.time, "")
            trigger = if (nxt >= 0) today.atTime(day[nxt].startTime()) else nextSchoolDate(today, data).atStartOfDay().plusMinutes(1)
        }
        val nextText = if (nxt >= 0 && nxt < day.size) "Далее: ${day[nxt].subject} · ${day[nxt].start} · ${day[nxt].details}"
            else {
                val d = nextSchoolDate(today, data); val next = data[d.dayOfWeek].orEmpty().firstOrNull()
                "Дальше · ${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ru"))}: ${next?.subject.orEmpty()} · ${next?.start.orEmpty()}"
            }
        v.setTextViewText(R.id.next, nextText)
        val pi = PendingIntent.getBroadcast(c, 0,
            Intent(c, ScheduleWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.root, pi)
        c.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC,
            trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000, pi)
        ids.forEach { m.updateAppWidget(it, v) }
    }
}
