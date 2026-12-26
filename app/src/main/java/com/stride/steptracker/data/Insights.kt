package com.stride.steptracker.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** Days in a row at [goal]. Today counts once it's reached, and doesn't break the streak before then. */
fun goalStreak(daily: Map<LocalDate, Long>, goal: Int, today: LocalDate): Int {
    fun met(day: LocalDate) = (daily[day] ?: 0L) >= goal
    var day = if (met(today)) today else today.minusDays(1)
    var streak = 0
    while (met(day)) { streak++; day = day.minusDays(1) }
    return streak
}

class WeekSummary(val total: Long, val detail: String)

/** Sums up the week before the one starting [monday], or null if nothing was recorded. */
fun lastWeekSummary(daily: Map<LocalDate, Long>, goal: Int, monday: LocalDate): WeekSummary? {
    fun week(start: LocalDate) = (0L..6L).map { daily[start.plusDays(it)] ?: 0L }
    val last = week(monday.minusWeeks(1))
    val total = last.sum()
    if (total == 0L) return null
    val before = week(monday.minusWeeks(2)).sum()
    val goalDays = "You met your goal on ${last.count { it >= goal }} of 7 days."
    if (before == 0L) return WeekSummary(total, goalDays)
    val change = ((total - before) * 100.0 / before).roundToInt()
    val comparison = when {
        change == 0 -> "About the same as"
        change > 0 -> "$change% more than"
        else -> "${abs(change)}% fewer than"
    }
    return WeekSummary(total, "$comparison the week before. $goalDays")
}

fun Long.pretty(): String = String.format(Locale.US, "%,d", this)
fun Int.pretty(): String = toLong().pretty()

fun toGoal(steps: Long, goal: Int): String =
    if (steps < goal) "${(goal - steps).pretty()} more to reach ${goal.pretty()}" else "Goal reached"
