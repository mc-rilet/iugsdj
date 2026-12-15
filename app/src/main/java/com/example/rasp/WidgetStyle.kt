package com.example.rasp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

object WidgetStyle {
    private const val PREFS = "widget_style"
    private const val TEXT_COLOR = "text_color"
    private const val BACKGROUND = "background_file"
    private const val DEFAULT_COLOR = 0xFF292321.toInt()

    fun textColor(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(TEXT_COLOR, DEFAULT_COLOR)

    fun setTextColor(context: Context, color: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(TEXT_COLOR, color).apply()
    }

    fun saveBackground(context: Context, input: java.io.InputStream) {
        val file = File(context.filesDir, "widget-background.jpg")
        input.use { source -> file.outputStream().use { target -> source.copyTo(target) } }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(BACKGROUND, file.absolutePath).apply()
    }

    fun clearBackground(context: Context) {
        File(context.filesDir, "widget-background.jpg").delete()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(BACKGROUND).apply()
    }

    fun background(context: Context, maxWidth: Int = 900, maxHeight: Int = 600): Bitmap? {
        val path = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(BACKGROUND, null) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxWidth * 2 || bounds.outHeight / sample > maxHeight * 2) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) { null }
    }

    fun hasBackground(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(BACKGROUND, null)?.let { File(it).exists() } == true
}
