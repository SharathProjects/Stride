package com.stride.steptracker.data

import android.util.Xml
import androidx.room.withTransaction
import com.stride.steptracker.StepTrackingService
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.time.LocalDate

/*
 * A backup is flat JSON using the same keys as Stride's original preferences file
 * (steps_2026-12-25, hourly_2026-12-25_07, daily_goal). Restore therefore also accepts
 * that XML file, which is how history is carried over from versions before 2.1.
 */

private val SETTING_RANGES = mapOf(
    StepTrackingService.KEY_GOAL to 2000L..20000L,
    StepTrackingService.KEY_MILESTONE_INTERVAL to 1000L..10000L,
    StepTrackingService.KEY_MILESTONES_ENABLED to 0L..1L,
    StepTrackingService.KEY_WEEKLY_SUMMARY to 0L..1L,
    StepTrackingService.KEY_HEIGHT to 130L..210L,
    StepTrackingService.KEY_WEIGHT to 35L..150L,
    "dark_mode" to 0L..1L
)

class Restored(val days: Int, val settings: Map<String, Long>)

suspend fun StrideDatabase.exportBackup(settings: Map<String, Long>): String = withTransaction {
    JSONObject(settings).apply {
        dao().allDaily().forEach { put("steps_${it.dateKey}", it.steps) }
        dao().allHourly().forEach { put("hourly_${it.dateKey}_${it.hour.toString().padStart(2, '0')}", it.steps) }
    }.toString(1)
}

/** Never lowers a day: a day is replaced, with its hours, only when the backup has more steps. */
suspend fun StrideDatabase.restoreBackup(text: String): Restored {
    val values = if (text.trimStart().startsWith("<")) parsePreferencesXml(text) else parseJson(text)
    val daily = values.mapNotNull { (key, steps) ->
        val date = key.removePrefix("steps_")
        if (key.startsWith("steps_") && isDate(date) && steps >= 0) date to steps else null
    }.toMap()
    require(daily.isNotEmpty()) { "No step history in file" }
    val hourly = values.mapNotNull { (key, steps) ->
        val parts = key.removePrefix("hourly_").split("_")
        val hour = parts.getOrNull(1)?.toIntOrNull()
        if (key.startsWith("hourly_") && hour in 0..23 && steps >= 0) HourlyStepsEntity(parts[0], hour!!, steps) else null
    }.groupBy { it.dateKey }
    val settings = values.filter { (key, value) -> SETTING_RANGES[key]?.contains(value) == true }

    val days = withTransaction {
        val better = daily.filter { (date, steps) -> steps > (dao().dailySteps(date) ?: 0L) }
        better.forEach { (date, steps) ->
            dao().saveDaily(DailyStepsEntity(date, steps))
            dao().deleteHours(date)
            hourly[date]?.forEach { dao().saveHourly(it) }
        }
        settings.forEach { (key, value) -> dao().saveSetting(AppSettingEntity(key, value)) }
        better.size
    }
    return Restored(days, settings)
}

private fun isDate(text: String) = runCatching { LocalDate.parse(text) }.isSuccess

private fun parseJson(text: String): Map<String, Long> {
    val json = JSONObject(text)
    return json.keys().asSequence().associateWith { json.optLong(it, -1L) }
}

private fun parsePreferencesXml(text: String): Map<String, Long> = buildMap {
    val parser = Xml.newPullParser().apply { setInput(text.reader()) }
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType != XmlPullParser.START_TAG) continue
        val name = parser.getAttributeValue(null, "name") ?: continue
        val value = parser.getAttributeValue(null, "value") ?: continue
        put(name, if (parser.name == "boolean") (if (value == "true") 1L else 0L) else value.toLongOrNull() ?: continue)
    }
}
