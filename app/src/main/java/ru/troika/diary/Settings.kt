package ru.troika.diary

import org.json.JSONArray
import org.json.JSONObject

enum class Ui(val title: String) { NOTHING("⠿ Nothing UI"), MD3("Material 3") }
enum class ThemeMode(val title: String) { BLACK("Чёрная"), GRAPHITE("Графит"), LIGHT("Светлая") }
enum class Transition(val title: String) { SLIDE("Сдвиг"), SCALE("Масштаб"), FADE("Растворение") }
enum class AppFont(val title: String) { SYSTEM("Системный"), MONO("Моно"), SERIF("С засечками") }
enum class Block(val title: String) { SUMMARY("Сводка"), TODAY("Уроки сегодня"), TASKS("Ближайшие задания"), MARKS("Новые оценки") }
enum class AppIcon(val title: String, val alias: String) { DOTS("Чёрная", "IconDots"), RED("Красная", "IconRed"), LIGHT("Светлая", "IconLight") }

enum class Preset(val title: String, val duration: Int, val spring: Float, val transition: Transition, val flow: Float) {
    OFF("Выкл", 0, 0f, Transition.FADE, 0f),
    SOFT("Мягкая", 420, 0.15f, Transition.FADE, 0.6f),
    NOTHING("Nothing", 520, 0.45f, Transition.SLIDE, 1f),
    SPRING("Пружина", 650, 0.9f, Transition.SCALE, 1.2f),
    SNAPPY("Резкая", 180, 0.05f, Transition.SLIDE, 1.6f),
    CINEMA("Кино", 950, 0.25f, Transition.SCALE, 0.4f),
}

data class Settings(
    val ui: Ui = Ui.NOTHING,
    val theme: ThemeMode = ThemeMode.BLACK,
    val accent: Int = 0xFFFF3B30.toInt(),
    val radius: Float = 26f,
    val textScale: Float = 1f,
    val font: AppFont = AppFont.SYSTEM,
    val compact: Boolean = false,
    val icon: AppIcon = AppIcon.DOTS,
    val duration: Int = Preset.NOTHING.duration,
    val spring: Float = Preset.NOTHING.spring,
    val transition: Transition = Preset.NOTHING.transition,
    val flow: Float = Preset.NOTHING.flow,
    val particles: Boolean = true,
    val stagger: Boolean = true,
    val blocks: List<Block> = Block.entries,
    val hidden: Set<Block> = emptySet(),
    val remind: Boolean = false,
    val remindHour: Int = 17,
    val updateRepo: String = "TR0IKA/Lipetsk-diary",
    val glass: Boolean = true,
    val dynamicColor: Boolean = false,
    /** Средний балл, с которого в четверти выходит 5, 4 и 3. */
    val need5: Float = 4.5f,
    val need4: Float = 3.5f,
    val need3: Float = 2.5f,
) {
    fun apply(p: Preset) = copy(duration = p.duration, spring = p.spring, transition = p.transition, flow = p.flow, particles = p != Preset.OFF, stagger = p != Preset.OFF)

    /** Пресет, которому соответствуют текущие значения, или null для своих настроек. */
    val preset: Preset?
        get() = Preset.entries.firstOrNull { it.duration == duration && it.spring == spring && it.transition == transition && it.flow == flow }

    fun toJson(): JSONObject = JSONObject()
        .put("app", APP_ID).put("ui", ui.name).put("theme", theme.name).put("accent", accent)
        .put("radius", radius.toDouble()).put("textScale", textScale.toDouble()).put("font", font.name)
        .put("compact", compact).put("icon", icon.name).put("duration", duration).put("spring", spring.toDouble())
        .put("transition", transition.name).put("flow", flow.toDouble()).put("particles", particles)
        .put("stagger", stagger).put("blocks", JSONArray(blocks.map { it.name }))
        .put("hidden", JSONArray(hidden.map { it.name })).put("remind", remind).put("remindHour", remindHour)
        .put("updateRepo", updateRepo).put("glass", glass).put("dynamicColor", dynamicColor)
        .put("need5", need5.toDouble()).put("need4", need4.toDouble()).put("need3", need3.toDouble())

    companion object {
        const val APP_ID = "troika.diary"

        /** Читает настройки; незнакомые и испорченные значения заменяются значениями по умолчанию. */
        fun fromJson(o: JSONObject): Settings {
            require(o.optString("app") == APP_ID) { "Это не файл настроек «Отличника»" }
            val d = Settings()
            fun num(key: String, def: Float, min: Float, max: Float): Float {
                val v = o.optDouble(key, def.toDouble()).toFloat()
                return if (v.isNaN()) def else v.coerceIn(min, max)
            }
            fun names(key: String): List<Block> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { i -> Block.entries.firstOrNull { it.name == a.optString(i) } }.distinct()
            }
            val order = names("blocks")
            val repo = o.optString("updateRepo", d.updateRepo)
            return Settings(
                ui = o.enum("ui", d.ui), theme = o.enum("theme", d.theme), accent = o.optInt("accent", d.accent) or 0xFF000000.toInt(),
                radius = num("radius", d.radius, 4f, 40f), textScale = num("textScale", d.textScale, 0.85f, 1.3f),
                font = o.enum("font", d.font), compact = o.optBoolean("compact", d.compact), icon = o.enum("icon", d.icon),
                duration = num("duration", d.duration.toFloat(), 0f, 1200f).toInt(), spring = num("spring", d.spring, 0f, 1f),
                transition = o.enum("transition", d.transition), flow = num("flow", d.flow, 0f, 3f),
                particles = o.optBoolean("particles", d.particles), stagger = o.optBoolean("stagger", d.stagger),
                blocks = order + Block.entries.filter { it !in order }, hidden = names("hidden").toSet(),
                remind = o.optBoolean("remind", d.remind), remindHour = num("remindHour", d.remindHour.toFloat(), 0f, 23f).toInt(),
                updateRepo = if (Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+").matches(repo)) repo else d.updateRepo,
                glass = o.optBoolean("glass", d.glass), dynamicColor = o.optBoolean("dynamicColor", d.dynamicColor),
                need5 = num("need5", d.need5, 2f, 4.99f), need4 = num("need4", d.need4, 2f, 4.99f), need3 = num("need3", d.need3, 2f, 4.99f),
            )
        }

        private inline fun <reified T : Enum<T>> JSONObject.enum(key: String, def: T): T =
            enumValues<T>().firstOrNull { it.name == optString(key) } ?: def
    }
}
