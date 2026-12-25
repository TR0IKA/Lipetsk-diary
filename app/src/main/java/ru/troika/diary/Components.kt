package ru.troika.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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

val isMd3 @Composable get() = LocalSettings.current.ui == Ui.MD3

@Composable
fun cardShape() = RoundedCornerShape(LocalSettings.current.radius.dp)

enum class Tone { PLAIN, ACCENT }

/** Карточка: стекло или контур в Nothing UI, тональная поверхность в MD3. [index] задаёт очередь появления. */
@Composable
fun DiaryCard(
    index: Int = 0,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.PLAIN,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val s = LocalSettings.current
    val appear = remember { Animatable(if (s.stagger && s.duration > 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) {
            delay(index.coerceAtMost(9) * s.duration / 10L)
            appear.animateTo(1f, tween(s.duration, easing = s.easing()))
        }
    }
    val wallpaper = LocalWallpaper.current
    val md3 = isMd3
    val fill = when {
        md3 && tone == Tone.ACCENT -> colors.primaryContainer
        md3 -> colors.surfaceContainerHigh
        tone == Tone.ACCENT -> colors.primary
        else -> colors.surface
    }
    val contentColor = when {
        md3 && tone == Tone.ACCENT -> colors.onPrimaryContainer
        md3 -> colors.onSurface
        tone == Tone.ACCENT -> colors.onPrimary
        else -> colors.onSurface
    }
    val glass = !md3 && s.glass && tone == Tone.PLAIN && wallpaper != null
    val base = modifier
        .fillMaxWidth()
        .padding(bottom = 10.dp)
        .graphicsLayer { alpha = appear.value.coerceIn(0f, 1f); translationY = (1f - appear.value) * 70f }
    val surface = if (glass) {
        Modifier.liquidGlass(wallpaper!!, s.radius.dp, colors.surface.copy(alpha = 0.45f))
    } else {
        Modifier.clip(cardShape()).background(fill)
            .then(if (!md3 && tone == Tone.PLAIN) Modifier.border(1.dp, colors.outline, cardShape()) else Modifier)
    }
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Column(
            base.then(surface)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(if (s.compact) 10.dp else 16.dp),
            content = content,
        )
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (isMd3) {
        FilterChip(selected = selected, onClick = onClick, label = { Text(text) }, modifier = modifier)
        return
    }
    val content = LocalContentColor.current
    // на инвертированной карточке цвета меняются местами, чтобы выбранный чип было видно
    val inverted = content == colors.onPrimary
    val fill = if (inverted) colors.onPrimary else colors.primary
    val onFill = if (inverted) colors.primary else colors.onPrimary
    Box(
        modifier.clip(CircleShape)
            .background(if (selected) fill else Color.Transparent)
            .border(1.dp, if (selected) fill else content.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) onFill else content, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Segmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    if (isMd3) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            items.forEachIndexed { i, title ->
                SegmentedButton(
                    selected = i == selected, onClick = { onSelect(i) },
                    shape = SegmentedButtonDefaults.itemShape(i, items.size), icon = {},
                ) { Text(title, maxLines = 1) }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(CircleShape).background(colors.surface).border(1.dp, colors.outline, CircleShape).padding(3.dp)) {
        items.forEachIndexed { i, title ->
            Box(
                Modifier.weight(1f).clip(CircleShape)
                    .background(if (i == selected) colors.primary else Color.Transparent)
                    .clickable { onSelect(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(title, color = if (i == selected) colors.onPrimary else colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
fun Toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun Title(text: String) {
    Text(
        text, style = MaterialTheme.typography.headlineLarge, fontWeight = if (isMd3) FontWeight.Normal else FontWeight.Bold,
        modifier = Modifier.padding(bottom = 12.dp),
    )
}

@Composable
fun Section(text: String) {
    val md3 = isMd3
    Row(Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!md3) Box(Modifier.padding(end = 8.dp).size(6.dp).background(colors.tertiary, CircleShape))
        Text(
            if (md3) text else text.uppercase(),
            style = if (md3) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
            color = if (md3) colors.primary else colors.onBackground,
        )
    }
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.65f), modifier = modifier)
}

@Composable
fun MarkBadge(value: Int) {
    val content = LocalContentColor.current
    if (isMd3) {
        val (fill, text) = when (value) {
            5 -> colors.primary to colors.onPrimary
            4 -> colors.secondaryContainer to colors.onSecondaryContainer
            3 -> colors.tertiaryContainer to colors.onTertiaryContainer
            else -> colors.errorContainer to colors.onErrorContainer
        }
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(fill), contentAlignment = Alignment.Center) {
            Text("$value", color = text, fontWeight = FontWeight.Bold)
        }
        return
    }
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
    Box(Modifier.size(38.dp).clip(CircleShape).background(fill).border(1.dp, content.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
        Text("$value", color = text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}
