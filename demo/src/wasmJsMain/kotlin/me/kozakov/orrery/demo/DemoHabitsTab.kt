package me.kozakov.orrery.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.CalendarNavHeader
import me.kozakov.orrery.compose.DayDecorators
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HeatmapCalendar
import me.kozakov.orrery.compose.HeatmapDefaults
import me.kozakov.orrery.compose.HeatmapMonth
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.WeekCalendar
import me.kozakov.orrery.compose.WeekStripDay
import me.kozakov.orrery.compose.rememberAnimatedDayValues
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.compose.rememberHeatmapCalendarState
import me.kozakov.orrery.compose.rememberWeekCalendarState
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.heatmapSummary

internal enum class DemoHabit(
    val label: String,
    val color: Color,
) {
    Water("Water", Color(0xFF4FC3F7)),
    Run("Run", Color(0xFFFF8A65)),
    Read("Read", Color(0xFFBA68C8)),
}

/**
 * Habit tracker: a week strip and a month with animated progress rings for the chosen habit, then every habit together
 * as a year-long contribution graph and a single-month heatmap with a legend.
 */
@Composable
internal fun HabitsTab(ui: DemoUiState) {
    val today = ui.today
    val habit = ui.habit
    val ringState = rememberCalendarState(firstVisibleMonth = YearMonth(today.year, today.month))
    val ringMonth = ringState.firstVisibleMonth
    val progress = remember(habit, ringMonth, today) { habitProgress(habit, ringMonth, today) }
    val animated = rememberAnimatedDayValues(progress)
    val ringDecorators = listOf(DayDecorators.progressRing(color = habit.color, progress = animated))
    val currentProgress = remember(habit, today) { habitProgress(habit, YearMonth(today.year, today.month), today) }
    val previousMonth = YearMonth(today.year, today.month).plus(-1, DateTimeUnit.MONTH)
    val stripProgress =
        rememberAnimatedDayValues(
            remember(habit, today) { habitProgress(habit, previousMonth, today) + currentProgress },
        )
    val stripSelection = rememberCalendarSelectionState(initialSelection = Selection(single = today))
    val yearHeat = remember(today) { overallHeat(today) }
    var pickedDay by remember { mutableStateOf<LocalDate?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChipRow(DemoHabit.entries, habit, { it.label }) { ui.habit = it }
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            WeekCalendar(
                state = rememberWeekCalendarState(firstVisibleDate = today),
                modifier = Modifier.padding(vertical = 8.dp),
                weekHeader = null,
                dayContent = { day ->
                    WeekStripDay(
                        day = day,
                        selectionState = stripSelection,
                        today = today,
                        colors = CalendarDefaults.weekStripDayColors(progressColor = habit.color),
                        progress = stripProgress,
                    )
                },
            )
        }
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(
                    "${streak(currentProgress, today)}-day streak · ${completion(currentProgress)}% this month",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = habit.color,
                )
                CalendarNavHeader(state = ringState)
                HorizontalCalendar(state = ringState) { day ->
                    DefaultDay(day = day, today = today, decorators = ringDecorators)
                }
            }
        }
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Year in review", style = MaterialTheme.typography.titleMedium)
                val heatState = rememberHeatmapCalendarState(endDate = today)
                val summary =
                    remember(yearHeat, heatState.startDate, heatState.endDate) {
                        heatmapSummary(heatState.startDate..heatState.endDate) { (yearHeat[it] ?: 0f) > 0f }
                    }
                HeatmapDefaults.Summary(summary)
                HeatmapCalendar(
                    // Days with no habit done stay empty, like GitHub's graph, so gaps read as gaps.
                    intensity = { date -> yearHeat[date]?.takeIf { it > 0f } },
                    state = heatState,
                    onDayClick = { pickedDay = it },
                    summary = null,
                )
                Text(
                    pickedDay?.let { "$it: ${((yearHeat[it] ?: 0f) * 100).toInt()}% of habits done" }
                        ?: "Tap a day for its score",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This month", style = MaterialTheme.typography.titleMedium)
                HeatmapMonth(
                    yearMonth = YearMonth(today.year, today.month),
                    intensity = { date -> yearHeat[date] },
                    onDayClick = { pickedDay = it },
                    colorScale = HeatmapDefaults.colorScale(to = MaterialTheme.colorScheme.tertiary),
                    showDayNumbers = true,
                    showLegend = true,
                )
            }
        }
    }
}

/**
 * Progress for past days and today; the most recent days are complete so streaks show.
 * Older days have gaps: each habit skips about one day in five, and every habit pauses
 * for a week away each quarter and on an occasional Sunday.
 */
private fun habitProgress(
    habit: DemoHabit,
    month: YearMonth,
    today: LocalDate,
): Map<LocalDate, Float> {
    val seed = habit.ordinal * 31 + 17
    val last = minOf(today, month.firstDay.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY))
    if (last < month.firstDay) return emptyMap()
    val streakLength = seed % 4 + 2
    return (month.firstDay.toEpochDays()..last.toEpochDays())
        .map { LocalDate.fromEpochDays(it) }
        .associateWith { date ->
            when {
                date.daysUntil(today) < streakLength -> 1f
                isRestDay(date) || (date.toEpochDays() * 7 + seed) % 5 == 0L -> 0f
                else -> ((date.day * seed) % 100) / 100f
            }
        }
}

private fun isRestDay(date: LocalDate): Boolean {
    val week = date.toEpochDays() / 7
    return week % 13 == 5L || (date.dayOfWeek == DayOfWeek.SUNDAY && week % 5 == 2L)
}

/** The average of every habit's progress, for the last 13 months. */
private fun overallHeat(today: LocalDate): Map<LocalDate, Float> =
    buildMap {
        val month = YearMonth(today.year, today.month)
        repeat(13) { back ->
            val m = month.plus(-back, DateTimeUnit.MONTH)
            val maps = DemoHabit.entries.map { habitProgress(it, m, today) }
            maps.flatMap { it.keys }.distinct().forEach { date ->
                put(date, maps.mapNotNull { it[date] }.average().toFloat())
            }
        }
    }

private fun streak(
    progress: Map<LocalDate, Float>,
    today: LocalDate,
): Int {
    var count = 0
    var cursor = today
    while ((progress[cursor] ?: 0f) >= 0.99f) {
        count++
        cursor = cursor.minus(1, DateTimeUnit.DAY)
    }
    return count
}

private fun completion(progress: Map<LocalDate, Float>): Int =
    if (progress.isEmpty()) 0 else (progress.values.average() * 100).toInt()
