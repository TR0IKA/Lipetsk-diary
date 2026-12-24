package ru.troika.diary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        scheduleReminder(this, store.settings())
        setContent {
            var settings by remember { mutableStateOf(store.settings()) }
            var data by remember { mutableStateOf(store.data()) }
            val light = settings.theme == ThemeMode.LIGHT
            LaunchedEffect(light) {
                val style = if (light) SystemBarStyle.light(0, 0) else SystemBarStyle.dark(0)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            DiaryTheme(settings) {
                App(
                    settings = settings,
                    data = data,
                    onSettings = { new ->
                        val old = settings
                        settings = new
                        store.save(new)
                        if (old.icon != new.icon) setIcon(this, new.icon)
                        if (old.remind != new.remind || old.remindHour != new.remindHour) scheduleReminder(this, new)
                    },
                    onData = {
                        data = it
                        store.save(it)
                        DiaryWidget.refresh(this)
                    },
                )
            }
        }
    }
}
