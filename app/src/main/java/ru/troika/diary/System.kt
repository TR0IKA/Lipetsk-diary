package ru.troika.diary

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val CHANNEL = "homework"

private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
    context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
)

private fun pending(context: Context): List<Homework> {
    val data = Store(context).data()
    val today = LocalDate.now()
    return (DemoRepository.homework(today) + data.homework)
        .filter { it.id !in data.done && it.date > today }
        .sortedBy { it.date }
}

/** Ставит или снимает ежедневное напоминание о домашке. */
fun scheduleReminder(context: Context, settings: Settings) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val intent = PendingIntent.getBroadcast(
        context, 1, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    alarms.cancel(intent)
    if (!settings.remind) return
    var time = LocalDateTime.of(LocalDate.now(), LocalTime.of(settings.remindHour, 0))
    if (time <= LocalDateTime.now()) time = time.plusDays(1)
    val millis = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    alarms.setInexactRepeating(AlarmManager.RTC_WAKEUP, millis, AlarmManager.INTERVAL_DAY, intent)
}

fun showReminder(context: Context) {
    if (Build.VERSION.SDK_INT >= 33 &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val list = pending(context)
    if (list.isEmpty()) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Домашние задания", NotificationManager.IMPORTANCE_DEFAULT))
    val text = list.take(5).joinToString("\n") { "${it.subject}: ${it.text}" }
    manager.notify(
        1,
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Несделанных заданий: ${list.size}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build(),
    )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = showReminder(context)
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            scheduleReminder(context, Store(context).settings())
        }
    }
}

class DiaryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val list = pending(context)
        val today = LocalDate.now()
        val next = DemoRepository.lessons(today).firstOrNull { LocalTime.parse(it.time).plusMinutes(45) > LocalTime.now() }
        val views = RemoteViews(context.packageName, R.layout.widget).apply {
            setTextViewText(R.id.widget_title, next?.let { "${it.subject} · ${it.time}" } ?: "Уроки окончены")
            setTextViewText(R.id.widget_text, list.firstOrNull()?.let { "Заданий: ${list.size}. ${it.subject}: ${it.text}" } ?: "Всё сделано")
            setOnClickPendingIntent(R.id.widget_root, openApp(context))
        }
        manager.updateAppWidget(ids, views)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DiaryWidget::class.java))
            if (ids.isNotEmpty()) DiaryWidget().onUpdate(context, manager, ids)
        }
    }
}

fun setIcon(context: Context, icon: AppIcon) {
    val pm = context.packageManager
    fun set(i: AppIcon, state: Int) = pm.setComponentEnabledSetting(
        ComponentName(context.packageName, "ru.troika.diary.${i.alias}"), state, PackageManager.DONT_KILL_APP,
    )
    // сначала включаем новую, чтобы приложение не осталось без иконки
    set(icon, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
    AppIcon.entries.filter { it != icon }.forEach { set(it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED) }
}

data class Release(val version: String, val url: String)

/** Последний релиз на GitHub. Вызывать не из главного потока. */
fun latestRelease(repo: String): Release {
    val connection = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    try {
        val o = JSONObject(connection.inputStream.bufferedReader().readText())
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") }
        val url = apk?.getString("browser_download_url") ?: o.getString("html_url")
        require(url.startsWith("https://github.com/"))
        return Release(o.getString("tag_name").removePrefix("v"), url)
    } finally {
        connection.disconnect()
    }
}
