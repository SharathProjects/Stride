package com.stride.steptracker.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.stride.steptracker.data.pretty
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.atan2

private const val PRINTS = 40

@Composable
fun TodayScreen(
    today: LocalDate,
    steps: Long,
    goal: Int,
    hourly: List<Long>,
    height: Int,
    weight: Int,
    streak: Int,
    tracking: Tracking,
    onAllowTracking: () -> Unit
) {
    // One animated value drives both the number and the trail, so they always agree.
    val walked = remember { Animatable(0f) }
    LaunchedEffect(steps) {
        walked.animateTo(steps.toFloat(), tween(if (walked.value == 0f) 1200 else 600, easing = CubicBezierEasing(.2f, .7f, .2f, 1f)))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().background(Brand.Navy).statusBarsPadding().padding(horizontal = 24.dp)) {
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                Modifier.padding(top = 20.dp), color = Brand.OnNavyMuted, style = MaterialTheme.typography.titleMedium
            )
            when (tracking) {
                Tracking.ON -> {
                    StepCount(steps) { walked.value }
                    val left = goal - steps
                    Text(
                        if (left > 0) "${left.pretty()} steps to your ${goal.pretty()} goal"
                        else "Goal reached, ${(-left).pretty()} past ${goal.pretty()}",
                        color = Brand.OnNavy, style = MaterialTheme.typography.titleMedium
                    )
                }
                Tracking.NEEDS_PERMISSION -> Notice(
                    "Turn on step counting",
                    "Stride needs physical activity access to read this phone's step sensor. Your steps never leave the phone."
                ) {
                    Button(
                        onAllowTracking, Modifier.padding(top = 16.dp),
                        colors = ButtonDefaults.buttonColors(Brand.Lime, Brand.Navy)
                    ) { Text("Allow access") }
                }
                Tracking.NO_SENSOR -> Notice(
                    "No step sensor found",
                    "This phone doesn't report a step counter, so Stride can't count steps here. You can still view steps from Health Connect in History."
                )
            }
            Trail(goal, { walked.value }, Modifier.fillMaxWidth().padding(top = 24.dp).height(208.dp))
            Text(
                "Each print is ${(goal / PRINTS).pretty()} steps", Modifier.padding(top = 12.dp, bottom = 24.dp),
                color = Brand.OnNavyMuted, style = MaterialTheme.typography.bodyMedium
            )
        }

        Column(Modifier.padding(24.dp)) {
            Row {
                Stat("Distance", kilometres(steps, height), Modifier.weight(1f))
                Stat("Calories", calories(steps, height, weight), Modifier.weight(1f))
                Stat("Goal streak", if (streak == 1) "1 day" else "$streak days", Modifier.weight(1f))
            }
            Spacer(Modifier.height(32.dp))
            Text("Through the day", style = MaterialTheme.typography.titleLarge)
            HourlyChart(hourly)
        }
    }
}

/** Isolated so only this text recomposes while the number counts up. */
@Composable
private fun StepCount(steps: Long, walked: () -> Float) {
    val shown by remember { derivedStateOf { walked().toLong() } }
    Text(
        shown.pretty(), Modifier.padding(top = 4.dp).clearAndSetSemantics { contentDescription = "${steps.pretty()} steps today" },
        color = Brand.OnNavy, style = MaterialTheme.typography.displayLarge, maxLines = 1, softWrap = false
    )
}

@Composable
private fun Notice(title: String, body: String, action: @Composable () -> Unit = {}) {
    Text(title, Modifier.padding(top = 12.dp), color = Brand.OnNavy, style = MaterialTheme.typography.headlineLarge)
    Text(body, Modifier.padding(top = 8.dp), color = Brand.OnNavyMuted, style = MaterialTheme.typography.bodyLarge)
    action()
}

private class Print(val at: Offset, val degrees: Float, val left: Boolean, val color: Color)

/** A winding path of shoe prints from start (bottom left) to goal (top right). */
@Composable
private fun Trail(goal: Int, walked: () -> Float, modifier: Modifier) {
    Spacer(modifier.drawWithCache {
        // Layout maths runs once per size; each frame only draws ovals.
        val prints = layoutPrints(size, 7.dp.toPx())
        val length = 21.dp.toPx()
        onDrawBehind {
            val done = walked() / goal * PRINTS
            prints.forEachIndexed { i, print ->
                val landed = (done - i).coerceIn(0f, 1f)
                shoePrint(print, length, Color.White.copy(alpha = .16f))
                if (landed > 0f) shoePrint(print, length, print.color.copy(alpha = landed))
            }
        }
    })
}

private fun layoutPrints(size: Size, halfGait: Float): List<Print> {
    val inset = halfGait * 2.2f
    val gap = (size.height - inset * 2) / 2
    val r = gap / 2
    val bottom = size.height - inset
    val path = Path().apply {
        moveTo(inset, bottom)
        lineTo(size.width - inset - r, bottom)
        arcTo(Rect(Offset(size.width - inset - r, bottom - r), r), 90f, -180f, false)
        lineTo(inset + r, bottom - gap)
        arcTo(Rect(Offset(inset + r, bottom - gap - r), r), 90f, 180f, false)
        lineTo(size.width - inset, bottom - gap * 2)
    }
    val measure = PathMeasure().apply { setPath(path, false) }
    return List(PRINTS) { i ->
        val t = i / (PRINTS - 1f)
        val distance = measure.length * t
        val along = measure.getTangent(distance.coerceAtMost(measure.length - 1f))
        val left = i % 2 == 0
        val side = if (left) -halfGait else halfGait
        Print(
            at = measure.getPosition(distance.coerceAtMost(measure.length - 1f)) + Offset(-along.y, along.x) * side,
            degrees = Math.toDegrees(atan2(along.y, along.x).toDouble()).toFloat(),
            left = left,
            color = if (t < .5f) lerp(Brand.Lime, Brand.Green, t * 2) else lerp(Brand.Green, Brand.Cyan, t * 2 - 1)
        )
    }
}

private fun DrawScope.shoePrint(print: Print, length: Float, color: Color) = withTransform({
    translate(print.at.x, print.at.y)
    rotate(print.degrees + if (print.left) -8f else 8f, Offset.Zero)
}) {
    // Heel behind, wider forefoot ahead.
    drawOval(color, Offset(-length * .5f, -length * .16f), Size(length * .36f, length * .32f))
    drawOval(color, Offset(-length * .08f, -length * .21f), Size(length * .58f, length * .42f))
}
