package com.stride.steptracker.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.stride.steptracker.HealthConnectDay
import com.stride.steptracker.R
import com.stride.steptracker.data.mondayOf
import com.stride.steptracker.data.pretty
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val WEEKS_SHOWN = 6L

private class ChartBar(val date: LocalDate, val label: String, val description: String, val value: Long, val enabled: Boolean)

/** Mean steps per day for the week starting [monday], ignoring days that haven't happened yet. */
fun weeklyAverage(monday: LocalDate, today: LocalDate, daily: Map<LocalDate, Long>): Long {
    val days = (0L..6L).map(monday::plusDays).filterNot { it.isAfter(today) }
    return if (days.isEmpty()) 0L else days.sumOf { daily[it] ?: 0L } / days.size
}

@Composable
fun HistoryScreen(
    today: LocalDate,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    daily: Map<LocalDate, Long>,
    hourly: List<Long>,
    goal: Int,
    healthDay: HealthConnectDay?
) {
    var byWeek by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val monday = mondayOf(selected)
    val step = if (byWeek) WEEKS_SHOWN else 1L
    val dayMonth = DateTimeFormatter.ofPattern("d MMM")

    val bars = if (byWeek) {
        (WEEKS_SHOWN - 1 downTo 0L).map { ago ->
            val start = monday.minusWeeks(ago)
            ChartBar(start, start.format(dayMonth), "Week of ${start.format(dayMonth)}", weeklyAverage(start, today, daily), true)
        }
    } else {
        (0L..6L).map { offset ->
            val day = monday.plusDays(offset)
            ChartBar(day, day.format(DateTimeFormatter.ofPattern("EEE")), day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), daily[day] ?: 0L, !day.isAfter(today))
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("History", style = MaterialTheme.typography.headlineLarge)
            TextButton({ picking = true }) { Text("Pick a date") }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            listOf("Days", "Weeks").forEachIndexed { index, label ->
                SegmentedButton(byWeek == (index == 1), { byWeek = index == 1 }, SegmentedButtonDefaults.itemShape(index, 2), icon = {}) { Text(label) }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${bars.first().date.format(dayMonth)} to ${monday.plusDays(6).format(dayMonth)}",
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium
            )
            IconButton({ onSelect(selected.minusWeeks(step)) }) {
                Icon(painterResource(R.drawable.ic_prev), if (byWeek) "Earlier weeks" else "Previous week")
            }
            IconButton({ onSelect(minOf(selected.plusWeeks(step), today)) }, enabled = monday < mondayOf(today)) {
                Icon(painterResource(R.drawable.ic_next), if (byWeek) "Later weeks" else "Next week")
            }
        }
        StepBars(
            bars, goal, isSelected = { if (byWeek) it.date == monday else it.date == selected },
            onSelect = {
                // Tapping a week opens its days, ending on Sunday or today.
                if (byWeek) { byWeek = false; onSelect(minOf(it.date.plusDays(6), today)) } else onSelect(it.date)
            }
        )

        val counted = bars.filter { it.enabled }
        Row(Modifier.fillMaxWidth().padding(top = 24.dp)) {
            if (byWeek) {
                Stat("Best week", counted.maxOf { it.value }.pretty(), Modifier.weight(1f))
                Stat("Average a day", (counted.sumOf { it.value } / counted.size).pretty(), Modifier.weight(1f))
                Stat("Weeks at goal", "${counted.count { it.value >= goal }} of ${counted.size}", Modifier.weight(1f))
            } else {
                Stat("Week total", counted.sumOf { it.value }.pretty(), Modifier.weight(1f))
                Stat("Average a day", weeklyAverage(monday, today, daily).pretty(), Modifier.weight(1f))
                Stat("Days at goal", "${counted.count { it.value >= goal }} of ${counted.size}", Modifier.weight(1f))
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            if (selected == today) "Today" else selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")),
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("${(daily[selected] ?: 0L).pretty()} steps", style = MaterialTheme.typography.headlineMedium)
        HourlyChart(hourly, Modifier.padding(top = 4.dp))

        healthDay?.let { day ->
            Spacer(Modifier.height(32.dp))
            Text("From Health Connect", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${day.total.pretty()} steps", style = MaterialTheme.typography.headlineMedium)
            HourlyChart(day.hourly, Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (picking) DayPicker(selected, today, { picking = false }) { byWeek = false; onSelect(it) }
}

@Composable
private fun StepBars(bars: List<ChartBar>, goal: Int, isSelected: (ChartBar) -> Boolean, onSelect: (ChartBar) -> Unit) {
    val top = maxOf(goal.toLong(), bars.maxOf { it.value })
    Row(Modifier.fillMaxWidth().height(216.dp), Arrangement.spacedBy(8.dp)) {
        bars.forEach { bar ->
            val chosen = isSelected(bar)
            Column(
                Modifier.weight(1f).selectable(
                    selected = chosen, enabled = bar.enabled, onClick = { onSelect(bar) },
                    interactionSource = remember { MutableInteractionSource() }, indication = null
                ).clearSemanticsTo("${bar.description}, ${bar.value.pretty()} steps"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (bar.value == 0L) "" else compact(bar.value), style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Bar(
                    fraction = bar.value.toFloat() / top,
                    color = when {
                        chosen -> MaterialTheme.colorScheme.primary
                        bar.value > 0 -> MaterialTheme.colorScheme.primary.copy(alpha = .35f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp)
                )
                Text(
                    bar.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
                    color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun Modifier.clearSemanticsTo(text: String) = this.then(Modifier.clearAndSetSemantics { contentDescription = text })

private fun compact(steps: Long): String = if (steps < 1000) "$steps" else String.format(java.util.Locale.US, "%.1fk", steps / 1000.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(selected: LocalDate, today: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    // The Material picker works in UTC midnights.
    fun LocalDate.utcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = selected.utcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.utcMillis()
            override fun isSelectableYear(year: Int) = year <= today.year
        }
    )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton({
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onClose()
            }) { Text("Show day") }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } }
    ) { DatePicker(state, showModeToggle = false) }
}
