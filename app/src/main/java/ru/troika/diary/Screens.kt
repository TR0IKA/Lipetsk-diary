package ru.troika.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val RU = Locale("ru")
private val DAY_FORMAT = DateTimeFormatter.ofPattern("EE, d MMMM", RU)
private val DAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб")
private val repo: DiaryRepository = DemoRepository

fun nowText(): String {
    val now = LocalTime.now()
    for (l in repo.lessons(LocalDate.now())) {
        val start = LocalTime.parse(l.time)
        if (now < start) return "${l.subject} в ${l.time}"
        val end = start.plusMinutes(45)
        if (now < end) return "${l.subject}, ещё ${ChronoUnit.MINUTES.between(now, end) + 1} мин"
    }
    return "Уроки окончены"
}

private fun allHomework(data: UserData) = (repo.homework(LocalDate.now()) + data.homework).sortedBy { it.date }
private fun allMarks(data: UserData) = (repo.marks(LocalDate.now()) + data.marks).sortedBy { it.date }

private fun due(date: LocalDate): String {
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    return when {
        days < 0 -> "прошло"
        days == 0L -> "сегодня"
        days == 1L -> "завтра"
        else -> "$days дн"
    }
}

private fun average(values: List<Int>) = if (values.isEmpty()) 0.0 else values.average()
private fun fmt(value: Double) = String.format(Locale.US, "%.2f", value)

@Composable
fun WallScreen(data: UserData, openHomework: () -> Unit) {
    val s = LocalSettings.current
    val today = LocalDate.now()
    val open = allHomework(data).filter { it.id !in data.done && it.date >= today }
    s.blocks.filter { it !in s.hidden }.forEach { block ->
        when (block) {
            Block.CLOCK -> {
                val week = today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Muted(today.format(DAY_FORMAT).uppercase())
                    Muted("НЕДЕЛЯ $week · ${if (week % 2 == 0) "ЧЁТ" else "НЕЧЁТ"}")
                }
                DotClock()
                Spacer(Modifier.height(8.dp))
            }
            Block.NOW -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Text("СЕЙЧАС", style = MaterialTheme.typography.labelMedium, modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, pillShape()).padding(horizontal = 14.dp, vertical = 6.dp))
                Spacer(Modifier.width(10.dp))
                Text(nowText(), fontWeight = FontWeight.Bold)
            }
            Block.DROPS -> {
                Section("Капли · домашка · ${open.size}")
                if (open.isEmpty()) Muted("Всё сделано")
                else Drops(open.take(9).map { Drop(it.subject.take(4), due(it.date)) }, openHomework)
            }
            Block.FRESH -> {
                Section("Новые оценки")
                DiaryCard { Chips { allMarks(data).takeLast(6).forEach { MarkBadge(it.value) } } }
            }
        }
    }
}

@Composable
fun HomeworkScreen(data: UserData, onData: (UserData) -> Unit) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    Title("Домашка")
    Segmented(listOf("Активные", "Все", "Готово"), filter) { filter = it }
    val today = LocalDate.now()
    val list = allHomework(data).filter {
        when (filter) {
            0 -> it.id !in data.done && it.date >= today
            1 -> true
            else -> it.id in data.done
        }
    }
    if (list.isEmpty()) Muted("Здесь пусто")
    var previous: LocalDate? = null
    list.forEachIndexed { index, h ->
        if (h.date != previous) Section(h.date.format(DAY_FORMAT))
        previous = h.date
        val done = h.id in data.done
        DiaryCard(index, inverted = h.date == today && !done, onClick = { onData(data.copy(done = if (done) data.done - h.id else data.done + h.id)) }) {
            Row {
                val content = androidx.compose.material3.LocalContentColor.current
                Box(Modifier.size(24.dp).border(2.dp, content, CircleShape), contentAlignment = Alignment.Center) { if (done) Text("✓", fontSize = 13.sp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    val decoration = if (done) TextDecoration.LineThrough else null
                    Text(h.subject, fontWeight = FontWeight.Bold, textDecoration = decoration)
                    Text(h.text, textDecoration = decoration)
                    Muted(due(h.date))
                }
            }
        }
    }
}

@Composable
fun LessonsScreen() {
    val today = LocalDate.now()
    var day by rememberSaveable { mutableIntStateOf(if (today.dayOfWeek == DayOfWeek.SUNDAY) 0 else today.dayOfWeek.value - 1) }
    Title("Уроки")
    Segmented(DAYS, day) { day = it }
    val date = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(day.toLong())
    Section(date.format(DAY_FORMAT))
    repo.lessons(date).forEachIndexed { i, l ->
        DiaryCard(i) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(30.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.subject, fontWeight = FontWeight.Bold)
                    Muted("${l.time} · кабинет ${l.room}")
                }
                if (date <= today) l.mark?.let { MarkBadge(it) }
            }
        }
    }
}

@Composable
fun MarksScreen(data: UserData) {
    var view by rememberSaveable { mutableIntStateOf(0) }
    Title("Оценки")
    Segmented(listOf("Предметы", "По датам", "Статистика"), view) { view = it }
    val marks = allMarks(data)
    val bySubject = repo.subjects.associateWith { s -> marks.filter { it.subject == s }.map { it.value } }
    when (view) {
        0 -> Subjects(bySubject)
        1 -> marks.reversed().groupBy { it.date }.forEach { (date, list) ->
            Section(date.format(DAY_FORMAT))
            list.forEachIndexed { i, m ->
                DiaryCard(i) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.subject, fontWeight = FontWeight.Bold)
                            if (m.manual) Muted("добавлена вручную")
                        }
                        MarkBadge(m.value)
                    }
                }
            }
        }
        else -> Statistics(marks, bySubject)
    }
}

@Composable
private fun Subjects(bySubject: Map<String, List<Int>>) {
    var subject by rememberSaveable { mutableStateOf(repo.subjects.first()) }
    var extra by remember(subject) { mutableStateOf(listOf<Int>()) }
    var target by rememberSaveable { mutableDoubleStateOf(4.5) }
    val values = bySubject.getValue(subject) + extra
    DiaryCard(inverted = true) {
        Muted("КАЛЬКУЛЯТОР · $subject")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fmt(average(values)), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            val needed = fivesNeeded(values, target)
            Muted(if (needed == 0) "Порог $target взят" else "До $target нужно пятёрок: $needed", Modifier.weight(1f))
        }
        Chips { values.forEach { MarkBadge(it) } }
        Muted("Что если получить…", Modifier.padding(vertical = 8.dp))
        Chips {
            listOf(5, 4, 3, 2).forEach { m -> Chip("+$m") { extra = extra + m } }
            Chip("Сбросить") { extra = emptyList() }
        }
        Muted("Цель", Modifier.padding(vertical = 8.dp))
        Chips { listOf(2.5 to "на 3", 3.5 to "на 4", 4.5 to "на 5").forEach { (t, label) -> Chip(label, target == t) { target = t } } }
    }
    bySubject.entries.forEachIndexed { i, (name, list) ->
        DiaryCard(i, onClick = { subject = name }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, fontWeight = FontWeight.Bold)
                    Muted(list.joinToString(" "))
                }
                Text(fmt(average(list)), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Statistics(marks: List<Mark>, bySubject: Map<String, List<Int>>) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now()
    // средний балл всех оценок, полученных к концу каждой из семи последних недель
    val points = (6 downTo 0).map { back -> average(marks.filter { it.date <= today.minusWeeks(back.toLong()) }.map { it.value }) }
    DiaryCard {
        Text("Средний балл за 7 недель", fontWeight = FontWeight.Bold)
        val ink = colors.onSurface
        val accent = colors.tertiary
        Canvas(Modifier.fillMaxWidth().height(150.dp).padding(top = 10.dp)) {
            points.forEachIndexed { i, v ->
                val x = size.width * (i + 0.5f) / points.size
                val y = size.height * (1f - ((v - 2.0) / 3.0).toFloat().coerceIn(0f, 1f))
                var dot = size.height
                while (dot > y + 12.dp.toPx()) {
                    drawCircle(ink.copy(alpha = 0.3f), 2.dp.toPx(), Offset(x, dot))
                    dot -= 9.dp.toPx()
                }
                drawCircle(if (i == points.lastIndex) accent else ink, 7.dp.toPx(), Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            points.forEach { Text(if (it == 0.0) "–" else String.format(Locale.US, "%.1f", it), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
    DiaryCard(1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf(5, 4, 3, 2).forEach { m ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MarkBadge(m)
                    Text("${marks.count { it.value == m }}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    DiaryCard(2) {
        bySubject.entries.sortedByDescending { average(it.value) }.forEach { (name, list) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name)
                Text(fmt(average(list)), fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(colors.outline)) {
                Box(Modifier.fillMaxWidth((average(list) / 5.0).toFloat()).fillMaxHeight().background(colors.tertiary))
            }
        }
    }
}

@Composable
fun AddScreen(data: UserData, onData: (UserData) -> Unit, done: (Int) -> Unit) {
    var subject by rememberSaveable { mutableStateOf(repo.subjects.first()) }
    var text by rememberSaveable { mutableStateOf("") }
    Title("Добавить")
    DiaryCard { Chips { repo.subjects.forEach { s -> Chip(s, s == subject) { subject = s } } } }
    DiaryCard(1) {
        Muted("Оценка", Modifier.padding(bottom = 8.dp))
        Chips {
            listOf(5, 4, 3, 2).forEach { m ->
                Chip("$m") {
                    onData(data.copy(marks = data.marks + Mark(subject, m, LocalDate.now(), true)))
                    done(3)
                }
            }
        }
    }
    DiaryCard(2) {
        OutlinedTextField(text, { text = it.take(300) }, label = { Text("Домашнее задание") }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        Chips {
            Chip("Добавить на завтра") {
                if (text.isNotBlank()) {
                    val item = Homework("own-${System.currentTimeMillis()}", subject, text.trim(), LocalDate.now().plusDays(1))
                    onData(data.copy(homework = data.homework + item))
                    done(1)
                }
            }
        }
    }
}
