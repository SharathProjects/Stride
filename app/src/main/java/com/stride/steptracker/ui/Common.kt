package com.stride.steptracker.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stride.steptracker.data.pretty
import java.util.Locale

// Estimates: a walking step is about 0.414 of your height, and walking burns about 0.82 kcal per kg per km.
private fun distanceKm(steps: Long, heightCm: Int) = steps * heightCm * 0.414 / 100_000
fun kilometres(steps: Long, heightCm: Int): String = String.format(Locale.US, "%.1f km", distanceKm(steps, heightCm))
fun calories(steps: Long, heightCm: Int, weightKg: Int): String = "${Math.round(distanceKm(steps, heightCm) * weightKg * 0.82)} kcal"

fun hourLabel(hour: Int): String = "${if (hour % 12 == 0) 12 else hour % 12} ${if (hour < 12) "AM" else "PM"}"

/** A bar that springs to its new height. The animation is read while drawing, so it never recomposes. */
@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier, corner: Dp = 6.dp) {
    val height by animateFloatAsState(
        fraction.coerceIn(0f, 1f), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "bar"
    )
    Box(modifier.drawBehind {
        // Empty bars keep a thin baseline so gaps read as "no steps", not missing data.
        val h = maxOf(size.height * height, 3.dp.toPx())
        val r = minOf(corner.toPx(), size.width / 2, h / 2)
        drawRoundRect(color, Offset(0f, size.height - h), Size(size.width, h), CornerRadius(r))
    })
}

@Composable
fun HourlyChart(hourly: List<Long>, modifier: Modifier = Modifier) {
    val peak = hourly.max()
    val busiest = hourly.indexOf(peak)
    val summary = if (peak == 0L) "No steps recorded" else "Busiest at ${hourLabel(busiest)}, ${peak.pretty()} steps"
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp).height(112.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            hourly.forEachIndexed { hour, steps ->
                Bar(
                    fraction = if (peak == 0L) 0f else steps.toFloat() / peak,
                    color = when {
                        steps == 0L -> MaterialTheme.colorScheme.surfaceVariant
                        hour == busiest -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = .45f)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    corner = 4.dp
                )
            }
        }
        // Four labels, each starting under its own hour's bar.
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (hour in 0..18 step 6) Text(
                hourLabel(hour), Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
