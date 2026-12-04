package com.example.rasp
import java.time.DayOfWeek
import java.time.LocalTime

// Время звонков. 1-й урок (08:00–08:40) — предположение, поправьте при необходимости.
val SLOTS = listOf(
    LocalTime.of(8, 0) to LocalTime.of(8, 40), LocalTime.of(8, 55) to LocalTime.of(9, 35),
    LocalTime.of(9, 50) to LocalTime.of(10, 30), LocalTime.of(10, 40) to LocalTime.of(11, 20),
    LocalTime.of(11, 40) to LocalTime.of(12, 20), LocalTime.of(12, 40) to LocalTime.of(13, 20),
    LocalTime.of(13, 30) to LocalTime.of(14, 10), LocalTime.of(14, 20) to LocalTime.of(15, 0)
)
private val INF = "Информатика" to "каб. 228 · Щербинина"
private val FIZ = "Физика" to "каб. 220 · Тихонова"
private val ALG = "Алгебра" to "каб. 213 · Двойневская"
private val GEO = "Геометрия" to "каб. 213 · Двойневская"
private val LIT = "Литература" to "каб. 319 · Пекшина"
private val RUS = "Русский язык" to "каб. 319 · Пекшина"
private val OBS = "Обществознание" to "каб. 405 · Кучеренко"
private val HIS = "История" to "каб. 405 · Кучеренко"
private val ENG = "Английский язык" to "каб. 309/216 · Велигура/Свешникова"
private val PE = "Физкультура" to "спорт-центр · Парфенов"

val DAYS: Map<DayOfWeek, List<Pair<String, String>>> = mapOf(
    DayOfWeek.MONDAY to listOf("РОВ" to "каб. 109 · Смирнова", PE, HIS, INF, INF, OBS, FIZ, LIT),
    DayOfWeek.TUESDAY to listOf("Основы проект. деят." to "каб. 410 · Цуканов", ALG, GEO, ENG,
        "Химия" to "каб. 109 · Смирнова", RUS, LIT),
    DayOfWeek.WEDNESDAY to listOf(RUS, FIZ, LIT, HIS, PE, FIZ, "ВиС" to "каб. 213 · Двойневская"),
    DayOfWeek.THURSDAY to listOf(INF, ALG, OBS, "Биология" to "каб. 223 · Злобина", ENG,
        "РМГ" to "каб. 109 · Смирнова", GEO),
    DayOfWeek.FRIDAY to listOf(ENG, "Реш. экон. задач" to "каб. 213 · Двойневская", FIZ, FIZ,
        "ОБЗР" to "каб. 413 · Горбунов", "География" to "каб. 409 · Соболева", INF)
)
