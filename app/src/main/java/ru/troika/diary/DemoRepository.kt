package ru.troika.diary

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Выдуманные данные, чтобы показать интерфейс без входа в дневник. */
object DemoRepository : DiaryRepository {
    private fun l(time: String, subject: String, room: String, hw: String = "", mark: Int? = null) = Lesson(time, subject, room, hw, mark)

    private val week = listOf(
        listOf(l("08:30", "Алгебра", "214", "№ 412, 415 (а, б)", 4), l("09:25", "Русский язык", "108", "Упр. 207"), l("10:30", "Физика", "312", "§ 24, вопросы 1–5"), l("11:35", "История", "201", mark = 5)),
        listOf(l("08:30", "Информатика", "305", "Программа «калькулятор»", 5), l("09:25", "Английский", "110", "p. 54, ex. 3"), l("10:30", "Алгебра", "214", "№ 420")),
        listOf(l("08:30", "Литература", "108", "Читать главы 5–7"), l("09:25", "Физика", "312", "Задачи 3, 4", 3), l("10:30", "История", "201", "§ 18")),
        listOf(l("08:30", "Английский", "110", "Выучить слова", 4), l("09:25", "Алгебра", "214", "№ 431"), l("10:30", "Информатика", "305")),
        listOf(l("08:30", "Русский язык", "108", "Сочинение", 4), l("09:25", "Литература", "108", "Выучить отрывок"), l("10:30", "Физика", "312", "§ 25")),
        listOf(l("08:30", "История", "201", "Повторить § 15–18"), l("09:25", "Английский", "110", mark = 5)),
    )

    private val history = mapOf(
        "Алгебра" to listOf(5, 4, 3, 4), "Русский язык" to listOf(4, 4, 5, 3), "Физика" to listOf(3, 4, 3),
        "История" to listOf(5, 5, 4), "Информатика" to listOf(5, 5), "Английский" to listOf(4, 3, 4), "Литература" to listOf(5, 4, 4),
    )

    override val subjects: List<String> = history.keys.toList()

    override fun lessons(date: LocalDate): List<Lesson> =
        if (date.dayOfWeek == DayOfWeek.SUNDAY) emptyList() else week[date.dayOfWeek.value - 1]

    private fun monday(today: LocalDate) = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Задания этой и следующей недели. */
    override fun homework(today: LocalDate): List<Homework> = (0..13L).flatMap { offset ->
        val date = monday(today).plusDays(offset)
        lessons(date).filter { it.homework.isNotEmpty() }.map { Homework("$date/${it.subject}", it.subject, it.homework, date) }
    }

    override fun marks(today: LocalDate): List<Mark> {
        val old = history.flatMap { (subject, values) ->
            values.mapIndexed { i, v -> Mark(subject, v, today.minusWeeks((values.size - i).toLong())) }
        }
        val current = (0..6L).flatMap { offset ->
            val date = monday(today).plusDays(offset)
            if (date > today) emptyList() else lessons(date).mapNotNull { l -> l.mark?.let { Mark(l.subject, it, date) } }
        }
        return (old + current).sortedBy { it.date }
    }
}
