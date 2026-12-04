package com.example.rasp
import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContentView(TextView(this).apply {
            text = "Расписание 10Б\n\nДолгое нажатие на рабочем столе → Виджеты → Расписание 10Б"
            textSize = 18f; setPadding(48, 96, 48, 48)
        })
    }
}
