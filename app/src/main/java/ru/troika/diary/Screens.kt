package ru.troika.diary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val RU = Locale("ru")
private val DAY_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM", RU)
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
        else -> "через $days дн."
    }
}

private fun average(values: List<Int>) = if (values.isEmpty()) 0.0 else values.average()
private fun fmt(value: Double) = String.format(Locale.US, "%.2f", value)
private fun cap(text: String) = text.replaceFirstChar { it.uppercase() }

@Composable
private fun quarter(value: Double): Int {
    val s = LocalSettings.current
    return quarterMark(value, s.need5, s.need4, s.need3)
}

/** Большое число: точками в Nothing UI, крупным шрифтом в MD3. */
@Composable
private fun BigNumber(text: String, large: Boolean = true) {
    if (isMd3) Text(text, style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displaySmall)
    else DotText(text, if (large) 9.dp else 6.dp)
}

@Composable
fun HomeScreen(data: UserData, go: (Int) -> Unit) {
    val s = LocalSettings.current
    val today = LocalDate.now()
    val open = allHomework(data).filter { it.id !in data.done && it.date >= today }
    val marks = allMarks(data)
    val lessons = repo.lessons(today)

    Muted(cap(today.format(DAY_FORMAT)))
    Title(nowText())

    DiaryCard(modifier = Modifier.fillMaxWidth(), tone = Tone.ACCENT, onClick = { go(Screen.WEB) }) {
        Text("Войти через Госуслуги", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Muted("Настоящий дневник с сайта. Экраны ниже пока показывают демо-данные.")
    }

    s.blocks.filter { it !in s.hidden }.forEachIndexed { index, block ->
        when (block) {
            Block.SUMMARY -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val value = average(marks.map { it.value })
                DiaryCard(index, Modifier.weight(1.4f).fillMaxHeight(), onClick = { go(Screen.MARKS) }) {
                    Muted("Средний балл")
                    Spacer(Modifier.height(10.dp))
                    BigNumber(fmt(value), large = false)
                }
                DiaryCard(index + 1, Modifier.weight(1f).fillMaxHeight(), onClick = { go(Screen.TASKS) }) {
                    Muted("Заданий")
                    Spacer(Modifier.height(10.dp))
                    BigNumber("${open.size}", large = false)
                }
            }
            Block.TODAY -> {
                Section("Сегодня")
                DiaryCard(index, Modifier.fillMaxWidth(), onClick = { go(Screen.LESSONS) }) {
                    if (lessons.isEmpty()) Text("Уроков нет")
                    lessons.forEach { l ->
                        val start = LocalTime.parse(l.time)
                        val current = LocalTime.now() >= start && LocalTime.now() < start.plusMinutes(45)
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(if (current) MaterialTheme.colorScheme.tertiary else LocalContentColor.current.copy(alpha = 0.3f), CircleShape))
                            Text(l.time, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp))
                            Text(l.subject, Modifier.weight(1f), fontWeight = if (current) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Muted(l.room)
                        }
                    }
                }
            }
            Block.TASKS -> {
                Section("Ближайшие задания")
                DiaryCard(index, Modifier.fillMaxWidth(), onClick = { go(Screen.TASKS) }) {
                    if (open.isEmpty()) Text("Всё сделано")
                    open.take(3).forEach { h ->
                        Column(Modifier.padding(vertical = 5.dp)) {
                            Text(h.subject, fontWeight = FontWeight.Bold)
                            Muted("${due(h.date)} · ${h.text}")
                        }
                    }
                }
            }
            Block.MARKS -> {
                Section("Новые оценки")
                DiaryCard(index, Modifier.fillMaxWidth(), onClick = { go(Screen.MARKS) }) {
                    Chips { marks.takeLast(6).reversed().forEach { MarkBadge(it.value) } }
                }
            }
        }
    }
}

@Composable
fun HomeworkScreen(data: UserData, onData: (UserData) -> Unit) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    Title("Задания")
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
        DiaryCard(index, Modifier.fillMaxWidth(), onClick = { onData(data.copy(done = if (done) data.done - h.id else data.done + h.id)) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val ink = LocalContentColor.current
                val accent = MaterialTheme.colorScheme.tertiary
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(if (done) accent else androidx.compose.ui.graphics.Color.Transparent)
                        .border(2.dp, if (done) accent else ink.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (done) Text("✓", fontSize = 14.sp, color = MaterialTheme.colorScheme.onTertiary) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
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
    Title("Расписание")
    Segmented(DAYS, day) { day = it }
    val date = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(day.toLong())
    Section(date.format(DAY_FORMAT))
    repo.lessons(date).forEachIndexed { i, l ->
        DiaryCard(i, Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(34.dp))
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
    Segmented(listOf("Предметы", "По датам", "Графики"), view) { view = it }
    val marks = allMarks(data)
    val bySubject = repo.subjects.associateWith { s -> marks.filter { it.subject == s }.map { it.value } }
    when (view) {
        0 -> Subjects(bySubject)
        1 -> marks.reversed().groupBy { it.date }.entries.forEach { (date, list) ->
            Section(date.format(DAY_FORMAT))
            list.forEachIndexed { i, m ->
                DiaryCard(i, Modifier.fillMaxWidth()) {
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
    val s = LocalSettings.current
    var subject by rememberSaveable { mutableStateOf(repo.subjects.first()) }
    var extra by remember(subject) { mutableStateOf(listOf<Int>()) }
    var target by rememberSaveable { mutableIntStateOf(5) }
    val values = bySubject.getValue(subject) + extra
    val threshold = when (target) {
        5 -> s.need5
        4 -> s.need4
        else -> s.need3
    }
    DiaryCard(modifier = Modifier.fillMaxWidth(), tone = Tone.ACCENT) {
        Muted("$subject · в четверти выходит ${quarter(average(values))}")
        Spacer(Modifier.height(8.dp))
        BigNumber(fmt(average(values)))
        Spacer(Modifier.height(8.dp))
        val needed = fivesNeeded(values, threshold.toDouble())
        val limit = fmt(threshold.toDouble())
        Text(if (needed == 0) "Порог на «$target» ($limit) взят" else "Для «$target» нужно $limit — это ещё пятёрок: $needed")
        Spacer(Modifier.height(10.dp))
        Chips { values.forEach { MarkBadge(it) } }
        Muted("Что если получить…", Modifier.padding(vertical = 8.dp))
        Chips {
            listOf(5, 4, 3, 2).forEach { m -> Chip("+$m") { extra = extra + m } }
            Chip("Сбросить") { extra = emptyList() }
        }
        Muted("Цель в четверти", Modifier.padding(vertical = 8.dp))
        Chips { listOf(3, 4, 5).forEach { m -> Chip("на $m", target == m) { target = m } } }
    }
    Muted("Пороги меняются в настройках: «Оценки за четверть».", Modifier.padding(bottom = 8.dp, start = 4.dp))
    bySubject.entries.forEachIndexed { i, (name, list) ->
        DiaryCard(i, Modifier.fillMaxWidth(), onClick = { subject = name }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, fontWeight = FontWeight.Bold)
                    Muted(list.joinToString(" "))
                }
                Muted(fmt(average(list)), Modifier.padding(end = 12.dp))
                MarkBadge(quarter(average(list)))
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
    DiaryCard(modifier = Modifier.fillMaxWidth()) {
        Text("Средний балл за 7 недель", fontWeight = FontWeight.Bold)
        val ink = LocalContentColor.current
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
            points.forEach {
                Text(if (it == 0.0) "–" else String.format(Locale.US, "%.1f", it), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
    }
    DiaryCard(1, Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf(5, 4, 3, 2).forEach { m ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MarkBadge(m)
                    Text("${marks.count { it.value == m }}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    DiaryCard(2, Modifier.fillMaxWidth()) {
        bySubject.entries.sortedByDescending { average(it.value) }.forEach { (name, list) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name)
                Text(fmt(average(list)), fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(LocalContentColor.current.copy(alpha = 0.15f))) {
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
    DiaryCard(modifier = Modifier.fillMaxWidth()) { Chips { repo.subjects.forEach { s -> Chip(s, s == subject) { subject = s } } } }
    DiaryCard(1, Modifier.fillMaxWidth()) {
        Muted("Оценка", Modifier.padding(bottom = 8.dp))
        Chips {
            listOf(5, 4, 3, 2).forEach { m ->
                Chip("$m") {
                    onData(data.copy(marks = data.marks + Mark(subject, m, LocalDate.now(), true)))
                    done(Screen.MARKS)
                }
            }
        }
    }
    DiaryCard(2, Modifier.fillMaxWidth()) {
        OutlinedTextField(text, { text = it.take(300) }, label = { Text("Домашнее задание") }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        Chips {
            Chip("Добавить на завтра") {
                if (text.isNotBlank()) {
                    val item = Homework("own-${System.currentTimeMillis()}", subject, text.trim(), LocalDate.now().plusDays(1))
                    onData(data.copy(homework = data.homework + item))
                    done(Screen.TASKS)
                }
            }
        }
    }
}
