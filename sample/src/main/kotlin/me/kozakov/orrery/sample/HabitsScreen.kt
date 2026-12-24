package me.kozakov.orrery.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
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
import me.kozakov.orrery.compose.currentDate
import me.kozakov.orrery.compose.rememberAnimatedDayValues
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.compose.rememberHeatmapCalendarState
import me.kozakov.orrery.compose.rememberWeekCalendarState
import me.kozakov.orrery.core.heatmapSummary

internal val WORK_WEEK =
    setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
internal val ALL_DAYS = DayOfWeek.entries.toSet()

/**
 * Habit tracker: a week strip and month with animated progress rings, a two-week strip, a Mon–Fri work-week
 * filter, streaks and an overall heatmap.
 */
@Composable
internal fun HabitsScreen() {
    val today = remember { currentDate() }
    val month = remember(today) { YearMonth(today.year, today.month) }
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedHabit = SampleData.habits[selectedIndex]
    val progress =
        remember(selectedHabit, month, today) {
            SampleData.habitProgress(selectedHabit, month, today)
        }
    // Each calendar shows data for the month it is paged to, not only the current one.
    val ringState = rememberCalendarState()
    val heatState = rememberCalendarState()
    // Last week and this week on one page.
    val twoWeekState =
        rememberWeekCalendarState(
            firstVisibleDate = today.minus(7, DateTimeUnit.DAY),
            visibleWeeksCount = 2,
        )
    var workWeekOnly by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(workWeekOnly) {
        val days = if (workWeekOnly) WORK_WEEK else ALL_DAYS
        ringState.visibleDaysOfWeek = days
        twoWeekState.visibleDaysOfWeek = days
    }
    val recentProgress =
        remember(selectedHabit, month, today) {
            SampleData.habitProgress(selectedHabit, month.plus(-1, DateTimeUnit.MONTH), today) +
                SampleData.habitProgress(selectedHabit, month, today)
        }
    val recentDecorators =
        listOf(DayDecorators.progressRing(color = selectedHabit.color) { date -> recentProgress[date] })
    val ringMonth = ringState.firstVisibleMonth
    val heatMonth = heatState.firstVisibleMonth
    val ringProgress =
        remember(selectedHabit, ringMonth, today) {
            SampleData.habitProgress(selectedHabit, ringMonth, today)
        }
    val animatedProgress = rememberAnimatedDayValues(ringProgress)
    val ringDecorators =
        listOf(DayDecorators.progressRing(color = selectedHabit.color, progress = animatedProgress))
    val overall =
        remember(heatMonth, today) {
            val maps = SampleData.habits.map { SampleData.habitProgress(it, heatMonth, today) }
            buildMap<LocalDate, Float> {
                maps.flatMap { it.keys }.distinct().forEach { date ->
                    put(date, maps.mapNotNull { it[date] }.average().toFloat())
                }
            }
        }
    val heatDecorators = listOf(DayDecorators.heatmap { date -> overall[date] })
    val heatFill = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val scope = rememberCoroutineScope()
    val streakCount = SampleData.streak(progress, today)
    val completionPct = SampleData.monthCompletion(progress)

    Column(Modifier.fillMaxSize()) {
        SampleHeroHeader(
            date = today,
            today = today,
            subtitle = "${selectedHabit.name} · $streakCount-day streak · $completionPct%",
            accentColor = selectedHabit.color,
            onTodayClick = {
                scope.launch {
                    ringState.animateScrollToToday()
                    heatState.animateScrollToToday()
                }
            },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SampleData.habits.forEachIndexed { index, habit ->
                    FilterChip(
                        selected = index == selectedIndex,
                        onClick = { selectedIndex = index },
                        label = { Text(habit.name) },
                    )
                }
                FilterChip(
                    selected = workWeekOnly,
                    onClick = { workWeekOnly = !workWeekOnly },
                    label = { Text("Mon–Fri") },
                )
            }
            WeekStripCard(today = today, color = selectedHabit.color, progress = recentProgress)
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    // The step helpers page by visibleWeeksCount, so each tap moves two weeks.
                    Row(
                        Modifier.padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Last two weeks",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        IconButton(onClick = { scope.launch { twoWeekState.animateScrollToPreviousWeek() } }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous two weeks")
                        }
                        IconButton(onClick = { scope.launch { twoWeekState.animateScrollToNextWeek() } }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next two weeks")
                        }
                    }
                    WeekCalendar(
                        state = twoWeekState,
                        dayContent = { day ->
                            DefaultDay(day = day, today = today, decorators = recentDecorators)
                        },
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Text(
                            "$streakCount-day streak",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = selectedHabit.color,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            "$completionPct% this month",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CalendarNavHeader(state = ringState)
                    HorizontalCalendar(
                        state = ringState,
                        dayContent = { day ->
                            DefaultDay(day = day, today = today, decorators = ringDecorators)
                        },
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text(
                        "All habits",
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    CalendarNavHeader(state = heatState)
                    HorizontalCalendar(
                        state = heatState,
                        dayContent = { day ->
                            val heat = overall[day.date]
                            val colors =
                                if (heat != null) {
                                    val onHeat =
                                        if (lerp(surface, heatFill, heat.coerceIn(0f, 1f)).luminance() < 0.5f) {
                                            Color.White
                                        } else {
                                            Color.Black
                                        }
                                    CalendarDefaults.dayColors(contentColor = onHeat, todayContentColor = onHeat)
                                } else {
                                    CalendarDefaults.dayColors()
                                }
                            DefaultDay(day = day, today = today, colors = colors, decorators = heatDecorators)
                        },
                    )
                }
            }
            val yearHeat =
                remember(today) {
                    buildMap<LocalDate, Float> {
                        repeat(13) { back ->
                            val m = month.plus(-back, DateTimeUnit.MONTH)
                            val maps = SampleData.habits.map { SampleData.habitProgress(it, m, today) }
                            maps.flatMap { it.keys }.distinct().forEach { date ->
                                put(date, maps.mapNotNull { it[date] }.average().toFloat())
                            }
                        }
                    }
                }
            var pickedDay by rememberSaveable { mutableStateOf<String?>(null) }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Year in review",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    val heatState = rememberHeatmapCalendarState()
                    // The summary gets its own line: next to the legend it does not fit a phone width.
                    val summary =
                        remember(yearHeat, heatState.startDate, heatState.endDate) {
                            heatmapSummary(heatState.startDate..heatState.endDate) { (yearHeat[it] ?: 0f) > 0f }
                        }
                    HeatmapDefaults.Summary(summary)
                    HeatmapCalendar(
                        // Days with no habit done stay empty, like GitHub's graph, so gaps read as gaps.
                        intensity = { date -> yearHeat[date]?.takeIf { it > 0f } },
                        state = heatState,
                        onDayClick = { pickedDay = it.toString() },
                        summary = null,
                    )
                    pickedDay?.let {
                        Text(
                            "Selected: $it",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This month",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    // A second heatmap on the screen: its own color ramp, with a legend.
                    HeatmapMonth(
                        yearMonth = month,
                        intensity = { date -> yearHeat[date] },
                        onDayClick = { pickedDay = it.toString() },
                        colorScale = HeatmapDefaults.colorScale(to = MaterialTheme.colorScheme.tertiary),
                        showDayNumbers = true,
                        showLegend = true,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
