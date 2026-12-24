package ru.troika.diary

import java.time.LocalDate

data class Lesson(val time: String, val subject: String, val room: String, val homework: String = "", val mark: Int? = null)

data class Homework(val id: String, val subject: String, val text: String, val date: LocalDate)

data class Mark(val subject: String, val value: Int, val date: LocalDate, val manual: Boolean = false)

/** Источник данных дневника. Сейчас есть только демо; клиент ЭлЖур подключится через этот же интерфейс. */
interface DiaryRepository {
    val subjects: List<String>
    fun lessons(date: LocalDate): List<Lesson>
    fun homework(today: LocalDate): List<Homework>
    fun marks(today: LocalDate): List<Mark>
}
