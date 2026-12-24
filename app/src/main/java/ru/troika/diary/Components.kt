package ru.troika.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val colors @Composable get() = MaterialTheme.colorScheme

@Composable
fun cardShape() = RoundedCornerShape((LocalSettings.current.radius * if (LocalSettings.current.ui == Ui.MD3) 0.55f else 1f).dp)

@Composable
fun pillShape() = if (LocalSettings.current.ui == Ui.MD3) RoundedCornerShape(10.dp) else CircleShape

/** Карточка. [inverted] делает её белой на тёмной теме, как в Nothing UI. [index] задаёт очередь появления. */
@Composable
fun DiaryCard(index: Int = 0, inverted: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalSettings.current
    val appear = remember { Animatable(if (s.stagger && s.duration > 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) {
            delay(index.coerceAtMost(9) * s.duration / 10L)
            appear.animateTo(1f, tween(s.duration, easing = s.easing()))
        }
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f); translationY = (1f - appear.value) * 90f }
            .clip(cardShape())
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = cardShape(),
        color = if (inverted) colors.primary else colors.surface,
        contentColor = if (inverted) colors.onPrimary else colors.onSurface,
        border = if (s.ui == Ui.NOTHING && !inverted) BorderStroke(1.dp, colors.outline) else null,
    ) {
        Column(Modifier.padding(if (s.compact) 9.dp else 16.dp), content = content)
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val content = androidx.compose.material3.LocalContentColor.current
    // внутри инвертированной карточки выбранный чип тоже должен оставаться видимым
    val fill = if (content == colors.onPrimary) colors.onPrimary else colors.primary
    val onFill = if (content == colors.onPrimary) colors.primary else colors.onPrimary
    Box(
        modifier
            .clip(pillShape())
            .background(if (selected) fill else Color.Transparent)
            .border(1.dp, if (selected) fill else content.copy(alpha = 0.35f), pillShape())
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) onFill else content, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
fun Segmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).border(1.dp, colors.outline, pillShape()).padding(3.dp)) {
        items.forEachIndexed { i, title ->
            Box(
                Modifier.weight(1f).clip(pillShape())
                    .background(if (i == selected) colors.primary else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(title, color = if (i == selected) colors.onPrimary else colors.onBackground, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
fun Section(text: String) {
    val nothing = LocalSettings.current.ui == Ui.NOTHING
    Text(
        if (nothing) "∷ ${text.uppercase()}" else text,
        style = if (nothing) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp),
    )
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.6f), modifier = modifier)
}

@Composable
fun MarkBadge(value: Int) {
    val content = androidx.compose.material3.LocalContentColor.current
    val inverted = content == colors.onPrimary
    val fill = when (value) {
        5 -> if (inverted) colors.onPrimary else colors.primary
        2 -> colors.tertiary
        else -> Color.Transparent
    }
    val text = when (value) {
        5 -> if (inverted) colors.primary else colors.onPrimary
        2 -> Color.White
        else -> content
    }
    val shape = if (LocalSettings.current.ui == Ui.MD3) RoundedCornerShape(8.dp) else CircleShape
    Box(Modifier.size(38.dp).clip(shape).background(fill).border(1.dp, content.copy(alpha = 0.35f), shape), contentAlignment = Alignment.Center) {
        Text("$value", color = text, fontWeight = FontWeight.ExtraBold)
    }
}
