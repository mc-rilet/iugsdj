package com.example.rasp

import androidx.activity.ComponentActivity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.view.View
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var selectedDay = DayOfWeek.MONDAY
    private lateinit var content: LinearLayout
    private lateinit var dayButtons: LinearLayout
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val openFile = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri(uri)
    }
    private val openBackground = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.openInputStream(uri)?.let { WidgetStyle.saveBackground(this, it) }
                updateWidget()
                Toast.makeText(this, "Фон виджета изменён", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Не удалось загрузить изображение", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float, color: Int = 0xFF292321.toInt()) =
        TextView(this).apply { text = value; textSize = size; setTextColor(color); setPadding(dp(4), dp(6), dp(4), dp(6)) }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(12))
            setBackgroundColor(0xFFF2F0E9.toInt())
        }
        root.addView(text("Моё расписание", 27f, 0xFF332923.toInt()))
        root.addView(text("Загрузи фото, PDF или таблицу — либо редактируй уроки вручную.", 14f, 0xFF75685F.toInt()))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        actions.addView(Button(this).apply { text = "Загрузить файл"; setOnClickListener {
            openFile.launch(arrayOf("image/*", "application/pdf", "text/*", "text/csv", "application/vnd.ms-excel"))
        } }, LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(Button(this).apply { text = "Обновить виджет"; setOnClickListener { updateWidget(); Toast.makeText(this@MainActivity, "Виджет обновлён", Toast.LENGTH_SHORT).show() } }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(actions)
        root.addView(Button(this).apply {
            text = "Оформление виджета"
            setOnClickListener { showAppearanceDialog() }
        })
        dayButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val horizontal = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(dayButtons) }
        root.addView(horizontal)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(Button(this).apply { text = "+ Добавить урок"; setOnClickListener { editLesson(null) } })
        root.addView(text("Поддерживаются фото расписания (распознавание текста), PDF и CSV/TXT. После импорта проверь распознанные уроки и нажми «Обновить виджет».", 12f, 0xFF75685F.toInt()))
        setContentView(root)
        renderDays()
        renderLessons()
    }

    private fun renderDays() {
        dayButtons.removeAllViews()
        ScheduleStore.days.forEachIndexed { index, day ->
            dayButtons.addView(Button(this).apply {
                text = ScheduleStore.dayNames[index].take(2)
                isAllCaps = false
                alpha = if (selectedDay == day) 1f else .55f
                setOnClickListener { selectedDay = day; renderDays(); renderLessons() }
            })
        }
    }

    private fun renderLessons() {
        content.removeAllViews()
        content.addView(text(ScheduleStore.dayNames[ScheduleStore.days.indexOf(selectedDay)], 21f))
        val lessons = ScheduleStore.read(this)[selectedDay].orEmpty()
        if (lessons.isEmpty()) content.addView(text("Пока нет уроков. Добавь урок или загрузи расписание.", 15f))
        lessons.forEachIndexed { index, lesson ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            card.addView(text("${index + 1}. ${lesson.subject}", 18f, 0xFF292321.toInt()))
            card.addView(text("${lesson.start}–${lesson.end}    ${lesson.details}", 14f, 0xFF75685F.toInt()))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(Button(this).apply { text = "Изменить"; setOnClickListener { editLesson(lesson) } }, LinearLayout.LayoutParams(0, dp(42), 1f))
            row.addView(Button(this).apply { text = "Удалить"; setOnClickListener {
                val changed = lessons.toMutableList().also { it.removeAt(index) }
                ScheduleStore.replaceDay(this@MainActivity, selectedDay, changed); renderLessons()
            } }, LinearLayout.LayoutParams(0, dp(42), 1f))
            card.addView(row)
            content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
    }

    private fun editLesson(existing: Lesson?) {
        val fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
        val subject = EditText(this).apply { hint = "Предмет"; setText(existing?.subject.orEmpty()) }
        val start = EditText(this).apply { hint = "Начало, например 08:00"; setText(existing?.start ?: "08:00") }
        val end = EditText(this).apply { hint = "Конец, например 08:40"; setText(existing?.end ?: "08:40") }
        val details = EditText(this).apply { hint = "Кабинет и учитель (необязательно)"; setText(existing?.details.orEmpty()) }
        listOf(subject, start, end, details).forEach { fields.addView(it) }
        AlertDialog.Builder(this).setTitle(if (existing == null) "Новый урок" else "Изменить урок")
            .setView(fields).setNegativeButton("Отмена", null).setPositiveButton("Сохранить") { _, _ ->
                try {
                    LocalTime.parse(start.text.toString().trim()); LocalTime.parse(end.text.toString().trim())
                    val item = Lesson(start.text.toString().trim(), end.text.toString().trim(),
                        subject.text.toString().trim(), details.text.toString().trim())
                    val list = ScheduleStore.read(this)[selectedDay].orEmpty().toMutableList()
                    if (existing != null) list.remove(existing)
                    list.add(item)
                    ScheduleStore.replaceDay(this, selectedDay, list)
                    renderLessons()
                } catch (_: Exception) { Toast.makeText(this, "Проверь время в формате ЧЧ:ММ", Toast.LENGTH_LONG).show() }
            }.show()
    }

    private fun importUri(uri: Uri) {
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val type = contentResolver.getType(uri).orEmpty()
        if (type.startsWith("image/")) {
            try {
                val image = InputImage.fromFilePath(this, uri)
                recognizer.process(image).addOnSuccessListener { parseRecognized(it.text) }
                    .addOnFailureListener { Toast.makeText(this, "Не удалось распознать изображение", Toast.LENGTH_LONG).show() }
            } catch (_: Exception) { Toast.makeText(this, "Не удалось открыть изображение", Toast.LENGTH_LONG).show() }
        } else if (type == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")) {
            try {
                val fd: ParcelFileDescriptor = contentResolver.openFileDescriptor(uri, "r") ?: return
                val renderer = PdfRenderer(fd)
                val pageTexts = StringBuilder()
                for (i in 0 until minOf(renderer.pageCount, 10)) {
                    val page = renderer.openPage(i)
                    val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    // PDF pages are rendered then OCR'd through ML Kit.
                    val latch = java.util.concurrent.CountDownLatch(1)
                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                        .addOnSuccessListener { pageTexts.append(it.text).append("\n") }
                        .addOnCompleteListener { bitmap.recycle(); latch.countDown() }
                    latch.await()
                }
                renderer.close(); fd.close(); parseRecognized(pageTexts.toString())
            } catch (_: Exception) { Toast.makeText(this, "Не удалось прочитать PDF", Toast.LENGTH_LONG).show() }
        } else {
            try {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                parseTable(raw)
            } catch (_: Exception) { Toast.makeText(this, "Не удалось прочитать файл", Toast.LENGTH_LONG).show() }
        }
    }

    private fun parseRecognized(raw: String) {
        if (raw.isBlank()) { Toast.makeText(this, "Текст на изображении не найден", Toast.LENGTH_LONG).show(); return }
        parseTable(raw)
    }

    private fun parseTable(raw: String) {
        val dayMap = mapOf("понедельник" to DayOfWeek.MONDAY, "пн" to DayOfWeek.MONDAY,
            "вторник" to DayOfWeek.TUESDAY, "вт" to DayOfWeek.TUESDAY,
            "среда" to DayOfWeek.WEDNESDAY, "ср" to DayOfWeek.WEDNESDAY,
            "четверг" to DayOfWeek.THURSDAY, "чт" to DayOfWeek.THURSDAY,
            "пятница" to DayOfWeek.FRIDAY, "пт" to DayOfWeek.FRIDAY,
            "суббота" to DayOfWeek.SATURDAY, "сб" to DayOfWeek.SATURDAY,
            "воскресенье" to DayOfWeek.SUNDAY, "вс" to DayOfWeek.SUNDAY)
        val parsed = mutableMapOf<DayOfWeek, MutableList<Lesson>>()
        var day = selectedDay
        val timeRegex = Regex("(\\d{1,2}:\\d{2})\\s*[–—-]\\s*(\\d{1,2}:\\d{2})")
        raw.lines().forEach { line ->
            val normalized = line.lowercase(Locale("ru")).trim()
            dayMap.entries.firstOrNull { normalized == it.key || normalized.startsWith(it.key + " ") || normalized.startsWith(it.key + ":") }?.let { day = it.value }
            val match = timeRegex.find(line) ?: return@forEach
            val times = match.groupValues
            val subject = line.substring(match.range.last + 1).replace(Regex("^[\\s.,;:|]+"), "").trim()
                .ifBlank { line.substringBefore(match.value).trim() }
            if (subject.isNotBlank()) {
                try {
                    LocalTime.parse(times[1]); LocalTime.parse(times[2])
                    parsed.getOrPut(day) { mutableListOf() }.add(Lesson(times[1].padStart(5, '0'), times[2].padStart(5, '0'), subject))
                } catch (_: Exception) { }
            }
        }
        if (parsed.isEmpty()) {
            Toast.makeText(this, "Не нашёл строки со временем. Добавь уроки вручную или загрузи CSV: день,начало,конец,предмет,кабинет", Toast.LENGTH_LONG).show()
            return
        }
        val existing = ScheduleStore.read(this).toMutableMap()
        parsed.forEach { (d, lessons) -> existing[d] = lessons.sortedBy { it.startTime() } }
        ScheduleStore.save(this, existing)
        selectedDay = parsed.keys.first()
        renderDays(); renderLessons()
        Toast.makeText(this, "Импортировано дней: ${parsed.size}. Проверь распознавание и обнови виджет.", Toast.LENGTH_LONG).show()
    }


    private fun showAppearanceDialog() {
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        fields.addView(text("Цвет текста в HEX (например, #292321 или #FFFFFF)", 13f))
        val colorInput = EditText(this).apply {
            hint = "#292321"
            setSingleLine(true)
            setText(String.format("#%08X", WidgetStyle.textColor(this@MainActivity)))
        }
        fields.addView(colorInput)
        AlertDialog.Builder(this)
            .setTitle("Оформление виджета")
            .setMessage("Можно поставить любую картинку из галереи и выбрать цвет текста. Для фото обычно лучше подходит белый цвет.")
            .setView(fields)
            .setPositiveButton("Сохранить цвет") { _, _ ->
                try {
                    val raw = colorInput.text.toString().trim()
                    val normalized = if (raw.startsWith("#")) raw else "#\${raw}"
                    val color = Color.parseColor(normalized)
                    WidgetStyle.setTextColor(this, color)
                    updateWidget()
                    Toast.makeText(this, "Цвет текста сохранён", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(this, "Введи цвет в формате #RRGGBB или #AARRGGBB", Toast.LENGTH_LONG).show()
                }
            }
            .setNeutralButton("Выбрать фон") { _, _ -> openBackground.launch(arrayOf("image/*")) }
            .setNegativeButton("Убрать фото") { _, _ ->
                WidgetStyle.clearBackground(this)
                updateWidget()
            }
            .show()
    }

    private fun updateWidget() {
        val intent = Intent(this, ScheduleWidget::class.java).apply { action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE }
        sendBroadcast(intent)
    }
}
