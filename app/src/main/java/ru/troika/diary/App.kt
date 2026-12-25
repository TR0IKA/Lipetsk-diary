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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.unit.dp
import java.io.File

const val BACKGROUND_FILE = "background.img"

object Screen {
    const val HOME = 0
    const val TASKS = 1
    const val LESSONS = 2
    const val MARKS = 3
    const val SETTINGS = 4
    const val ADD = 5
    const val WEB = 6
}

private val TABS = listOf("Главная", "Задания", "Уроки", "Оценки")
private val TAB_ICONS = listOf(Icons.Filled.Home, Icons.Filled.CheckCircle, Icons.Filled.DateRange, Icons.Filled.Star)

@Composable
fun App(settings: Settings, data: UserData, onSettings: (Settings) -> Unit, onData: (UserData) -> Unit) {
    var screen by rememberSaveable { mutableIntStateOf(Screen.HOME) }
    var burst by remember { mutableStateOf<Burst?>(null) }
    var lastTouch by remember { mutableStateOf(Offset.Zero) }
    var backgroundVersion by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val background = remember(backgroundVersion) { loadBackground(File(context.filesDir, BACKGROUND_FILE)) }
    val wallpaper = rememberBackdrop()
    val scene = rememberBackdrop()
    val spark = { burst = Burst(lastTouch, System.nanoTime()) }
    fun go(to: Int) {
        screen = to
        spark()
    }

    if (screen == Screen.WEB) {
        WebDiary { screen = Screen.HOME }
        return
    }
    BackHandler(screen != Screen.HOME) { screen = Screen.HOME }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                lastTouch = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
            }
        },
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            // всё внутри scene видно сквозь стеклянную панель навигации
            Box(Modifier.fillMaxSize().backdropSource(scene)) {
                Box(Modifier.fillMaxSize().backdropSource(wallpaper)) {
                    Wallpaper()
                    if (background != null) {
                        Image(background, contentDescription = null, contentScale = ContentScale.Crop, alpha = 0.45f, modifier = Modifier.fillMaxSize())
                    }
                }
                CompositionLocalProvider(LocalWallpaper provides wallpaper) {
                    AnimatedContent(
                        targetState = screen,
                        modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding(),
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            val spec = tween<Float>(settings.duration, easing = settings.easing())
                            val move = tween<androidx.compose.ui.unit.IntOffset>(settings.duration, easing = settings.easing())
                            val exit = fadeOut(tween(settings.duration / 3))
                            when (settings.transition) {
                                Transition.SLIDE -> (slideInHorizontally(move) { dir * it / 2 } + fadeIn(spec)) togetherWith (slideOutHorizontally(move) { -dir * it / 2 } + exit)
                                Transition.SCALE -> (scaleIn(spec, initialScale = 0.88f) + fadeIn(spec)) togetherWith exit
                                Transition.FADE -> fadeIn(spec) togetherWith exit
                            }
                        },
                        label = "screen",
                    ) { target ->
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                            TopBar(target, { go(Screen.SETTINGS) }, { go(Screen.HOME) })
                            when (target) {
                                Screen.HOME -> HomeScreen(data, ::go)
                                Screen.TASKS -> HomeworkScreen(data) { onData(it); spark() }
                                Screen.LESSONS -> LessonsScreen()
                                Screen.MARKS -> MarksScreen(data)
                                Screen.SETTINGS -> SettingsScreen(settings, onSettings, { go(Screen.WEB) }) { backgroundVersion++ }
                                Screen.ADD -> AddScreen(data, onData) { go(it) }
                            }
                            Spacer(Modifier.navigationBarsPadding().height(170.dp))
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                BottomBar(screen, scene, ::go)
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
private fun TopBar(screen: Int, onSettings: () -> Unit, onBack: () -> Unit) {
    val inner = screen == Screen.SETTINGS || screen == Screen.ADD
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (inner) IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Назад") }
        Spacer(Modifier.weight(1f))
        if (!inner) IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Настройки") }
    }
}

@Composable
private fun BottomBar(screen: Int, scene: Backdrop, go: (Int) -> Unit) {
    val s = LocalSettings.current
    val colors = MaterialTheme.colorScheme
    val showAdd = screen < Screen.SETTINGS
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        if (showAdd) {
            if (s.ui == Ui.MD3) {
                FloatingActionButton(
                    onClick = { go(Screen.ADD) }, containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.padding(end = 16.dp, bottom = 12.dp),
                ) { Icon(Icons.Filled.Add, "Добавить") }
            } else {
                Box(
                    Modifier.padding(end = 16.dp, bottom = 8.dp).size(56.dp).clip(CircleShape).background(colors.tertiary).clickable { go(Screen.ADD) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Add, "Добавить", tint = Color.White) }
            }
        }
        if (s.ui == Ui.MD3) {
            val glass = if (s.glass) Modifier.liquidGlass(scene, 0.dp, colors.surfaceContainer.copy(alpha = 0.7f), 18.dp) else Modifier
            NavigationBar(modifier = glass, containerColor = if (s.glass) Color.Transparent else colors.surfaceContainer) {
                TABS.forEachIndexed { i, title ->
                    NavigationBarItem(selected = screen == i, onClick = { go(i) }, icon = { Icon(TAB_ICONS[i], null) }, label = { Text(title) })
                }
            }
        } else {
            val shell = if (s.glass) {
                Modifier.liquidGlass(scene, 36.dp, colors.surface.copy(alpha = 0.4f), 4.dp)
            } else {
                Modifier.clip(CircleShape).background(colors.surface)
            }
            Box(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().height(72.dp).then(shell).padding(6.dp)) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val tab = maxWidth / TABS.size
                    val inTabs = screen < TABS.size
                    val position by animateFloatAsState(if (inTabs) screen.toFloat() else 0f, tween(s.duration, easing = s.easing()), label = "indicator")
                    if (inTabs) Box(Modifier.offset(x = tab * position).width(tab).fillMaxHeight().background(colors.onSurface.copy(alpha = 0.14f), CircleShape))
                    Row(Modifier.fillMaxSize()) {
                        TABS.forEachIndexed { i, title ->
                            Column(
                                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { go(i) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                            ) {
                                val color = if (screen == i) colors.onSurface else colors.onSurface.copy(alpha = 0.55f)
                                Icon(TAB_ICONS[i], null, tint = color, modifier = Modifier.size(22.dp))
                                Text(title, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
