package com.freethisapp.expenses.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.Motion

data class Slice(val label: String, val value: Long, val color: Color)

/** Donut that sweeps in whenever its numbers change. Gaps between slices keep it light. */
@Composable
fun Donut(slices: List<Slice>, modifier: Modifier = Modifier, thickness: Dp = 18.dp, center: @Composable () -> Unit = {}) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(450, easing = Motion.Easing))
    }
    val track = FreeThemeExtras.colors.subtle
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = thickness.toPx()
            val arcSize = Size(size.minDimension - stroke, size.minDimension - stroke)
            val topLeft = Offset((size.width - arcSize.width) / 2, (size.height - arcSize.height) / 2)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.value }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 2.5f else 0f
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * (s.value / total) * progress.value
                if (sweep > gap) {
                    drawArc(s.color, start + gap / 2, sweep - gap, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                }
                start += sweep
            }
        }
        center()
    }
}

/** Monthly bars. The highlighted bar uses the accent; the rest stay quiet. */
@Composable
fun TrendBars(
    labels: List<String>,
    values: List<Long>,
    highlight: Int,
    modifier: Modifier = Modifier,
    onClick: (Int) -> Unit = {},
) {
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Row(
        modifier.fillMaxWidth().height(140.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEachIndexed { i, v ->
            val target = v.coerceAtLeast(0L).toFloat() / max
            val h by animateFloatAsState(target, Motion.base(), label = "bar$i")
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable { onClick(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(h.coerceIn(0.02f, 1f))
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (i == highlight) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                    )
                }
                Text(
                    labels[i],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == highlight) MaterialTheme.colorScheme.primary else FreeThemeExtras.colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Thin horizontal bar for ranked lists (top merchants, per-person spend). */
@Composable
fun MeterBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.base(), label = "meter")
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(FreeThemeExtras.colors.subtle)) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(color))
    }
}

@Composable
fun LegendDot(color: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
}
