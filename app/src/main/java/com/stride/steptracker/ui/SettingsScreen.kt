package com.stride.steptracker.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.stride.steptracker.data.pretty
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    goal: Int,
    onGoal: (Int) -> Unit,
    height: Int,
    onHeight: (Int) -> Unit,
    weight: Int,
    onWeight: (Int) -> Unit,
    weekly: Boolean,
    onWeekly: (Boolean) -> Unit,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    milestones: Boolean,
    onMilestones: (Boolean) -> Unit,
    interval: Int,
    onInterval: (Int) -> Unit,
    backupStatus: String?,
    onSaveBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    healthStatus: String,
    healthConnected: Boolean,
    onConnectHealth: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 24.dp)) {
        Text("Settings", Modifier.padding(top = 20.dp, bottom = 20.dp), style = MaterialTheme.typography.headlineLarge)

        Text("Daily goal", style = MaterialTheme.typography.titleMedium)
        StepSlider("Daily goal", goal, 2000..20000, 500, "steps", onGoal)
        Divider()

        Text("Height and weight", style = MaterialTheme.typography.titleMedium)
        Text(
            "Used to estimate your distance and calories",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StepSlider("Height", height, 130..210, 1, "cm", onHeight)
        StepSlider("Weight", weight, 35..150, 1, "kg", onWeight)
        Divider()

        SwitchRow("Milestone alerts", "A notification as your steps add up", milestones, onMilestones)
        AnimatedVisibility(milestones) {
            StepSlider("Milestone alerts", interval, 1000..10000, 1000, "steps between alerts", onInterval)
        }
        Divider()

        SwitchRow("Weekly summary", "Every Monday, how your week went", weekly, onWeekly)
        Divider()

        SwitchRow("Dark mode", "Easier on the eyes at night", dark, onDark)
        Divider()

        Text("Backup", style = MaterialTheme.typography.titleMedium)
        Text(
            "Save your history to a file before you change phones or uninstall Stride. Restoring never lowers a day's steps.",
            Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (backupStatus != null) Text(
            backupStatus, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary
        )
        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onSaveBackup) { Text("Save backup") }
            OutlinedButton(onRestoreBackup) { Text("Restore") }
        }
        Divider()

        Text("Health Connect", style = MaterialTheme.typography.titleMedium)
        Text(
            "See steps from your watch or other apps in History. They're shown separately, so nothing is counted twice.",
            Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(healthStatus, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (!healthConnected) OutlinedButton(onConnectHealth, Modifier.padding(top = 8.dp)) { Text("Connect") }
        Divider()

        Text(
            "Your steps stay on this phone. Stride has no account, ads, analytics or internet access.",
            Modifier.padding(bottom = 24.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(vertical = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = null)
    }
}

/** Keeps the value local while dragging and saves once on release, so dragging stays smooth. */
@Composable
private fun StepSlider(name: String, value: Int, range: IntRange, step: Int, unit: String, onSave: (Int) -> Unit) {
    var draft by remember(value) { mutableIntStateOf(value) }
    Column {
        Row(Modifier.padding(top = 8.dp)) {
            Text(draft.pretty(), Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineMedium)
            Text(
                unit, Modifier.alignByBaseline().padding(start = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = draft.toFloat(),
            onValueChange = { draft = (it / step).roundToInt() * step },
            onValueChangeFinished = { onSave(draft) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / step - 1,
            colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            modifier = Modifier.semantics { contentDescription = name; stateDescription = "${draft.pretty()} $unit" }
        )
    }
}
