package ru.troika.diary

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

const val BACKGROUND_FILE = "background.img"
private const val SETTINGS = 4
private const val ADD = 5
private val TABS = listOf("Стена", "ДЗ", "Уроки", "Оценки")
private val TAB_ICONS = listOf("⠿", "✎", "☰", "★")

@Composable
fun App(settings: Settings, data: UserData, onSettings: (Settings) -> Unit, onData: (UserData) -> Unit) {
    var screen by rememberSaveable { mutableIntStateOf(0) }
    var burst by remember { mutableStateOf<Burst?>(null) }
    var lastTouch by remember { mutableStateOf(Offset.Zero) }
    var backgroundVersion by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val background = remember(backgroundVersion) { loadBackground(File(context.filesDir, BACKGROUND_FILE)) }
    val spark = { burst = Burst(lastTouch, System.nanoTime()) }
    fun go(to: Int) {
        screen = to
        spark()
    }
    BackHandler(screen != 0) { screen = 0 }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) {
            awaitEachGesture {
                lastTouch = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
            }
        },
    ) {
        if (background != null) {
            Image(background, contentDescription = null, contentScale = ContentScale.Crop, alpha = 0.35f, modifier = Modifier.fillMaxSize())
        }
        Surface(color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                TopBar(data) { go(SETTINGS) }
                AnimatedContent(
                    targetState = screen,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        val spec = tween<Float>(settings.duration, easing = settings.easing())
                        val move = tween<androidx.compose.ui.unit.IntOffset>(settings.duration, easing = settings.easing())
                        val exit = fadeOut(tween(settings.duration / 3))
                        when (settings.transition) {
                            Transition.SLIDE -> (slideInHorizontally(move) { dir * it } + fadeIn(spec)) togetherWith (slideOutHorizontally(move) { -dir * it } + exit)
                            Transition.SCALE -> (scaleIn(spec, initialScale = 0.82f) + fadeIn(spec)) togetherWith exit
                            Transition.FADE -> fadeIn(spec) togetherWith exit
                        }
                    },
                    label = "screen",
                ) { target ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                        when (target) {
                            0 -> WallScreen(data) { go(1) }
                            1 -> HomeworkScreen(data) { onData(it); spark() }
                            2 -> LessonsScreen()
                            3 -> MarksScreen(data)
                            SETTINGS -> SettingsScreen(settings, onSettings) { backgroundVersion++ }
                            ADD -> AddScreen(data, onData) { go(it) }
                        }
                        Spacer(Modifier.height(if (settings.ui == Ui.MD3) 90.dp else 16.dp))
                    }
                }
                BottomBar(screen, ::go)
            }
        }
        BurstLayer(burst)
    }
}

private fun loadBackground(file: File) = runCatching {
    if (!file.exists()) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2000) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()

@Composable
private fun TopBar(data: UserData, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("⠿", fontSize = 22.sp, modifier = Modifier.width(40.dp))
        Row(
            Modifier.border(1.dp, MaterialTheme.colorScheme.outline, pillShape()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
            Spacer(Modifier.width(8.dp))
            Text(nowText(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .clickable(onClick = onSettings).semantics { contentDescription = "Настройки" },
            contentAlignment = Alignment.Center,
        ) { Text("⚙", fontSize = 18.sp) }
    }
}

@Composable
private fun BottomBar(screen: Int, go: (Int) -> Unit) {
    val s = LocalSettings.current
    val colors = MaterialTheme.colorScheme
    if (s.ui == Ui.MD3) {
        Box {
            NavigationBar {
                TABS.forEachIndexed { i, title ->
                    NavigationBarItem(selected = screen == i, onClick = { go(i) }, icon = { Text(TAB_ICONS[i]) }, label = { Text(title) })
                }
            }
            FloatingActionButton(
                onClick = { go(ADD) },
                containerColor = colors.primary, contentColor = colors.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-14).dp, y = (-68).dp),
            ) { Text("+", fontSize = 28.sp) }
        }
        return
    }
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f).height(54.dp).border(1.dp, colors.outline, CircleShape).padding(4.dp)) {
            val tab = maxWidth / TABS.size
            val inTabs = screen < TABS.size
            val position by animateFloatAsState(
                if (inTabs) screen.toFloat() else 0f, tween(s.duration, easing = s.easing()), label = "indicator",
            )
            if (inTabs) Box(Modifier.offset(x = tab * position).width(tab).fillMaxHeight().background(colors.primary, CircleShape))
            Row(Modifier.fillMaxSize()) {
                TABS.forEachIndexed { i, title ->
                    Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { go(i) }, contentAlignment = Alignment.Center) {
                        Text(title, color = if (screen == i) colors.onPrimary else colors.onBackground, fontWeight = if (screen == i) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(colors.primary).clickable { go(ADD) }.semantics { contentDescription = "Добавить" },
            contentAlignment = Alignment.Center,
        ) { Text("+", color = colors.onPrimary, fontSize = 28.sp) }
    }
}
