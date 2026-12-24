package ru.troika.diary

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

private val ACCENTS = listOf(0xFFFF3B30, 0xFFFF9F0A, 0xFF30D158, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF375F).map { it.toInt() }

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val accent = MaterialTheme.colorScheme.tertiary
    Muted(title)
    Slider(value, onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent), modifier = Modifier.semantics { contentDescription = title })
}

@Composable
fun SettingsScreen(s: Settings, onChange: (Settings) -> Unit, onBackground: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) message = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(s.toJson().toString(2).toByteArray()) }
            "Настройки сохранены в файл"
        }.getOrDefault("Не получилось сохранить файл")
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val text = context.contentResolver.openInputStream(uri)!!.use { input ->
                val buffer = ByteArray(64 * 1024)
                var length = 0
                while (length < buffer.size) {
                    val n = input.read(buffer, length, buffer.size - length)
                    if (n < 0) break
                    length += n
                }
                String(buffer, 0, length)
            }
            Settings.fromJson(JSONObject(text))
        }.onSuccess { onChange(it); message = "Настройки применены" }
            .onFailure { message = "Не получилось: это не файл настроек «Точек»" }
    }
    val picture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                File(context.filesDir, BACKGROUND_FILE).outputStream().use { input.copyTo(it) }
            }
        }.onSuccess { onBackground() }.onFailure { message = "Не получилось открыть картинку" }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onChange(s.copy(remind = true)) else message = "Без разрешения уведомления не придут"
    }

    Title("Настройки")
    Section("Интерфейс")
    Segmented(Ui.entries.map { it.title }, s.ui.ordinal) { onChange(s.copy(ui = Ui.entries[it])) }

    Section("Анимации")
    DiaryCard {
        Chips {
            Preset.entries.forEach { p -> Chip(p.title, s.preset == p) { onChange(s.apply(p)) } }
            if (s.preset == null) Chip("Своя", true) {}
        }
        SliderRow("Длительность: ${s.duration} мс", s.duration.toFloat(), 0f..1200f) { onChange(s.copy(duration = it.toInt())) }
        SliderRow("Пружинистость", s.spring, 0f..1f) { onChange(s.copy(spring = it)) }
        SliderRow("Движение капель", s.flow, 0f..3f) { onChange(s.copy(flow = it)) }
        Muted("Переход между экранами", Modifier.padding(bottom = 6.dp))
        Chips { Transition.entries.forEach { t -> Chip(t.title, s.transition == t) { onChange(s.copy(transition = t)) } } }
        Muted("Эффекты", Modifier.padding(vertical = 6.dp))
        Chips {
            Chip("Точки-частицы", s.particles) { onChange(s.copy(particles = !s.particles)) }
            Chip("Карточки по очереди", s.stagger) { onChange(s.copy(stagger = !s.stagger)) }
        }
    }

    Section("Цвета и темы")
    DiaryCard {
        Chips { ThemeMode.entries.forEach { t -> Chip(t.title, s.theme == t) { onChange(s.copy(theme = t)) } } }
        Box(Modifier.padding(top = 12.dp)) {
            Chips {
                ACCENTS.forEach { c ->
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Color(c))
                            .border(3.dp, if (s.accent == c) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                            .clickable { onChange(s.copy(accent = c)) }.semantics { contentDescription = "Акцентный цвет" },
                    )
                }
            }
        }
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(s.accent, it) }
        SliderRow("Свой оттенок", hsv[0], 0f..359f) { onChange(s.copy(accent = Color.hsv(it, 0.8f, 1f).toArgb())) }
    }

    Section("Шрифты и формы")
    DiaryCard {
        SliderRow("Скругление", s.radius, 4f..40f) { onChange(s.copy(radius = it)) }
        SliderRow("Размер текста", s.textScale, 0.85f..1.3f) { onChange(s.copy(textScale = it)) }
        Chips {
            AppFont.entries.forEach { f -> Chip(f.title, s.font == f) { onChange(s.copy(font = f)) } }
            Chip("Компактно", s.compact) { onChange(s.copy(compact = !s.compact)) }
        }
    }

    Section("Стена")
    DiaryCard {
        s.blocks.forEachIndexed { i, block ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(block.title, Modifier.weight(1f))
                val visible = block !in s.hidden
                Chip(if (visible) "Видно" else "Скрыто", visible) { onChange(s.copy(hidden = if (visible) s.hidden + block else s.hidden - block)) }
                Chip("↑", modifier = Modifier.padding(start = 6.dp).semantics { contentDescription = "Выше" }) {
                    if (i > 0) onChange(s.copy(blocks = s.blocks.toMutableList().apply { add(i - 1, removeAt(i)) }))
                }
            }
        }
    }

    Section("Фон и иконка")
    DiaryCard {
        Chips {
            Chip("Выбрать фон") { picture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            Chip("Убрать фон") { File(context.filesDir, BACKGROUND_FILE).delete(); onBackground() }
        }
        Muted("Иконка приложения", Modifier.padding(vertical = 8.dp))
        Chips { AppIcon.entries.forEach { i -> Chip(i.title, s.icon == i) { onChange(s.copy(icon = i)) } } }
    }

    Section("Напоминания")
    DiaryCard {
        Chips {
            Chip("Напоминать о домашке", s.remind) {
                if (!s.remind && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else onChange(s.copy(remind = !s.remind))
            }
            if (s.remind) Chip("Проверить сейчас") { showReminder(context) }
        }
        if (s.remind) SliderRow("Время: около ${s.remindHour}:00", s.remindHour.toFloat(), 0f..23f) { onChange(s.copy(remindHour = it.toInt())) }
        Muted("Виджет добавляется с главного экрана телефона: долгое нажатие → Виджеты → Точки.", Modifier.padding(top = 8.dp))
    }

    Section("Импорт и экспорт настроек")
    DiaryCard {
        Chips {
            Chip("Экспорт в файл") { export.launch("tochki-settings.json") }
            Chip("Импорт из файла") { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            Chip("Сбросить") { onChange(Settings()); message = "Настройки сброшены" }
        }
    }

    Section("Обновления")
    DiaryCard {
        OutlinedTextField(s.updateRepo, { onChange(s.copy(updateRepo = it.trim())) }, label = { Text("Репозиторий GitHub") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        Chips {
            Chip("Проверить обновление") {
                message = "Проверяю…"
                release = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { latestRelease(s.updateRepo) } }
                    result.onSuccess {
                        if (isNewer(it.version, BuildConfig.VERSION_NAME)) {
                            release = it
                            message = "Доступна версия ${it.version}"
                        } else message = "У тебя последняя версия"
                    }.onFailure { message = "Не удалось проверить: нет сети или релизов" }
                }
            }
            release?.let { r -> Chip("Скачать ${r.version}", true) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.url))) } }
        }
    }
    if (message.isNotEmpty()) Text(message, Modifier.padding(vertical = 8.dp))
    Muted("Версия ${BuildConfig.VERSION_NAME} · демо-данные\nАвторы: Troika и Claude Sonnet 5.6", Modifier.padding(top = 12.dp))
}
