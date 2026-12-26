package com.stride.steptracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.stride.steptracker.data.AppSettingEntity
import com.stride.steptracker.data.StrideDatabase
import com.stride.steptracker.data.exportBackup
import com.stride.steptracker.data.goalStreak
import com.stride.steptracker.data.importLegacyPreferences
import com.stride.steptracker.data.restoreBackup
import com.stride.steptracker.ui.HistoryScreen
import com.stride.steptracker.ui.SettingsScreen
import com.stride.steptracker.ui.StrideShell
import com.stride.steptracker.ui.StrideTheme
import com.stride.steptracker.ui.TodayScreen
import com.stride.steptracker.ui.Tracking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences(StepTrackingService.PREFS, MODE_PRIVATE) }
    private val database by lazy { StrideDatabase.get(this) }
    private val health by lazy { HealthConnectRepository(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { StrideApp() }
    }

    @Composable
    private fun StrideApp() {
        val scope = rememberCoroutineScope()
        var dark by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
        var goal by remember { mutableIntStateOf(prefs.getInt(StepTrackingService.KEY_GOAL, StepTrackingService.DEFAULT_GOAL)) }
        var milestones by remember { mutableStateOf(prefs.getBoolean(StepTrackingService.KEY_MILESTONES_ENABLED, true)) }
        var interval by remember { mutableIntStateOf(prefs.getInt(StepTrackingService.KEY_MILESTONE_INTERVAL, 5000)) }
        var height by remember { mutableIntStateOf(prefs.getInt(StepTrackingService.KEY_HEIGHT, StepTrackingService.DEFAULT_HEIGHT)) }
        var weight by remember { mutableIntStateOf(prefs.getInt(StepTrackingService.KEY_WEIGHT, StepTrackingService.DEFAULT_WEIGHT)) }
        var weekly by remember { mutableStateOf(prefs.getBoolean(StepTrackingService.KEY_WEEKLY_SUMMARY, true)) }
        fun save(key: String, value: Long) { scope.launch { database.dao().saveSetting(AppSettingEntity(key, value)) } }

        var today by remember { mutableStateOf(LocalDate.now()) }
        var selected by rememberSaveable { mutableStateOf(LocalDate.now()) }
        LaunchedEffect(Unit) {
            // Roll over at midnight, and re-check whenever the app comes back to the front.
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val now = LocalDateTime.now()
                    if (selected == today) selected = now.toLocalDate()
                    today = now.toLocalDate()
                    delay(Duration.between(now, today.plusDays(1).atStartOfDay()).toMillis() + 1)
                }
            }
        }

        // Room pushes new rows as the service saves them, so there is nothing to poll.
        val daily by remember {
            database.dao().observeDaily().map { rows -> rows.associate { LocalDate.parse(it.dateKey) to it.steps } }
        }.collectAsState(emptyMap())
        val todayHourly by remember(today) { hourly(today) }.collectAsState(NO_HOURS)
        val selectedHourly by remember(selected) { hourly(selected) }.collectAsState(NO_HOURS)

        var tracking by remember { mutableStateOf(trackingState()) }
        val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            tracking = trackingState()
            if (tracking == Tracking.ON) startTracking()
        }
        fun requestPermissions() {
            val missing = buildList {
                if (!canReadActivity()) add(Manifest.permission.ACTIVITY_RECOGNITION)
                if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (missing.isNotEmpty()) permissions.launch(missing.toTypedArray()) else if (tracking == Tracking.ON) startTracking()
        }
        LaunchedEffect(Unit) {
            // Import existing SharedPreferences history before starting the Room-backed tracker.
            database.importLegacyPreferences(this@MainActivity)
            requestPermissions()
        }

        var healthConnected by remember { mutableStateOf(false) }
        var healthStatus by remember { mutableStateOf("Not connected") }
        var healthDay by remember { mutableStateOf<HealthConnectDay?>(null) }
        val healthPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
            healthConnected = health.readStepsPermission in it
            if (!healthConnected) healthStatus = "Step access wasn't allowed"
        }
        LaunchedEffect(Unit) { healthConnected = runCatching { health.hasPermission() }.getOrDefault(false) }
        LaunchedEffect(healthConnected, selected) {
            healthDay = null
            if (healthConnected) runCatching { health.readDay(selected.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()) }
                .onSuccess { healthDay = it; healthStatus = "Connected" }
                .onFailure { healthStatus = "Couldn't read Health Connect. Open it and check Stride's access." }
        }

        var backupStatus by remember { mutableStateOf<String?>(null) }
        val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) scope.launch {
                backupStatus = runCatching {
                    val text = database.exportBackup(mapOf(
                        StepTrackingService.KEY_GOAL to goal.toLong(),
                        StepTrackingService.KEY_MILESTONE_INTERVAL to interval.toLong(),
                        StepTrackingService.KEY_MILESTONES_ENABLED to if (milestones) 1L else 0L,
                        StepTrackingService.KEY_WEEKLY_SUMMARY to if (weekly) 1L else 0L,
                        StepTrackingService.KEY_HEIGHT to height.toLong(),
                        StepTrackingService.KEY_WEIGHT to weight.toLong(),
                        "dark_mode" to if (dark) 1L else 0L
                    ))
                    withContext(Dispatchers.IO) { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }
                }.fold({ "Backup saved" }, { "Couldn't save there. Try another folder." })
            }
        }
        val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch {
                backupStatus = runCatching {
                    val text = withContext(Dispatchers.IO) { contentResolver.openInputStream(uri)!!.use { it.reader().readText() } }
                    database.restoreBackup(text)
                }.fold({ restored ->
                    val editor = prefs.edit()
                    restored.settings.forEach { (key, value) ->
                        when (key) {
                            StepTrackingService.KEY_GOAL -> { goal = value.toInt(); editor.putInt(key, goal) }
                            StepTrackingService.KEY_MILESTONE_INTERVAL -> { interval = value.toInt(); editor.putInt(key, interval) }
                            StepTrackingService.KEY_MILESTONES_ENABLED -> { milestones = value == 1L; editor.putBoolean(key, milestones) }
                            StepTrackingService.KEY_WEEKLY_SUMMARY -> { weekly = value == 1L; editor.putBoolean(key, weekly) }
                            StepTrackingService.KEY_HEIGHT -> { height = value.toInt(); editor.putInt(key, height) }
                            StepTrackingService.KEY_WEIGHT -> { weight = value.toInt(); editor.putInt(key, weight) }
                            "dark_mode" -> { dark = value == 1L; editor.putBoolean(key, dark) }
                        }
                    }
                    editor.apply()
                    when (restored.days) {
                        0 -> "Already up to date, no days changed"
                        1 -> "Restored 1 day"
                        else -> "Restored ${restored.days} days"
                    }
                }, { "That file isn't a Stride backup. Nothing was changed." })
            }
        }

        StrideTheme(dark) {
            StrideShell(
                dark = dark,
                today = {
                    val streak = remember(daily, goal, today) { goalStreak(daily, goal, today) }
                    TodayScreen(today, daily[today] ?: 0L, goal, todayHourly, height, weight, streak, tracking, ::requestPermissions)
                },
                history = {
                    HistoryScreen(today, selected, { selected = it }, daily, selectedHourly, goal, healthDay)
                },
                settings = {
                    SettingsScreen(
                        goal = goal,
                        onGoal = { goal = it; prefs.edit().putInt(StepTrackingService.KEY_GOAL, it).apply(); save(StepTrackingService.KEY_GOAL, it.toLong()) },
                        height = height,
                        onHeight = { height = it; prefs.edit().putInt(StepTrackingService.KEY_HEIGHT, it).apply(); save(StepTrackingService.KEY_HEIGHT, it.toLong()) },
                        weight = weight,
                        onWeight = { weight = it; prefs.edit().putInt(StepTrackingService.KEY_WEIGHT, it).apply(); save(StepTrackingService.KEY_WEIGHT, it.toLong()) },
                        weekly = weekly,
                        onWeekly = { weekly = it; prefs.edit().putBoolean(StepTrackingService.KEY_WEEKLY_SUMMARY, it).apply(); save(StepTrackingService.KEY_WEEKLY_SUMMARY, if (it) 1L else 0L) },
                        dark = dark,
                        onDark = { dark = it; prefs.edit().putBoolean("dark_mode", it).apply(); save("dark_mode", if (it) 1L else 0L) },
                        milestones = milestones,
                        onMilestones = { milestones = it; prefs.edit().putBoolean(StepTrackingService.KEY_MILESTONES_ENABLED, it).apply(); save(StepTrackingService.KEY_MILESTONES_ENABLED, if (it) 1L else 0L) },
                        interval = interval,
                        onInterval = { interval = it; prefs.edit().putInt(StepTrackingService.KEY_MILESTONE_INTERVAL, it).apply(); save(StepTrackingService.KEY_MILESTONE_INTERVAL, it.toLong()) },
                        backupStatus = backupStatus,
                        onSaveBackup = { saveBackup.launch("stride-backup-$today.json") },
                        onRestoreBackup = { restoreBackup.launch(arrayOf("*/*")) },
                        healthStatus = healthStatus,
                        healthConnected = healthConnected,
                        onConnectHealth = {
                            when (HealthConnectClient.getSdkStatus(this)) {
                                HealthConnectClient.SDK_AVAILABLE -> healthPermission.launch(setOf(health.readStepsPermission))
                                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> healthStatus = "Install or update Health Connect, then try again"
                                else -> healthStatus = "Health Connect isn't available on this phone"
                            }
                        }
                    )
                }
            )
        }
    }

    private fun hourly(date: LocalDate) = database.dao().observeHourly(date.toString()).map { rows ->
        val hours = LongArray(24)
        rows.forEach { hours[it.hour] = it.steps }
        hours.asList()
    }

    private fun granted(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun canReadActivity() = StepTrackingService.canReadActivity(this)

    private fun trackingState(): Tracking = when {
        !StepTrackingService.hasSensor(this) && canReadActivity() -> Tracking.NO_SENSOR
        !canReadActivity() -> Tracking.NEEDS_PERMISSION
        else -> Tracking.ON
    }

    private fun startTracking() = StepTrackingService.start(this)

    private companion object {
        val NO_HOURS = List(24) { 0L }
    }
}
