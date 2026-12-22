package me.kozakov.orrery.demo

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.VerticalCalendar
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.core.CalendarPages
import me.kozakov.orrery.core.DayInfo
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionEvent
import me.kozakov.orrery.core.SelectionMode
import me.kozakov.orrery.core.SelectionPresets

/** Booking guardrails in inclusive days: at least one night, at most 13 nights. */
private const val MIN_STAY_DAYS = 2
private const val MAX_STAY_DAYS = 14

/** How a tap picks the trip: a drag-selected range, a whole week or a whole month. */
internal enum class TripMode(
    val label: String,
    val mode: SelectionMode,
) {
    Range("Range", SelectionMode.Range()),
    Week("Week", SelectionMode.Week()),
    Month("Month", SelectionMode.Month()),
}

/**
 * Six months in a vertically scrolling calendar with sticky month headers: drag a range or
 * tap a week or month, around booked-out dates, with optional 1–13 night stay rules.
 */
@Composable
internal fun TripsTab(ui: DemoUiState) {
    val today = ui.today
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val booked =
        remember(today) {
            DisabledDates {
                before(today)
                range(today.plus(12, DateTimeUnit.DAY)..today.plus(14, DateTimeUnit.DAY))
                range(today.plus(33, DateTimeUnit.DAY)..today.plus(36, DateTimeUnit.DAY))
            }
        }
    val pastOnly = remember(today) { DisabledDates { before(today) } }
    val rules = ui.stayRules && ui.tripMode == TripMode.Range
    val selection =
        rememberCalendarSelectionState(
            mode = ui.tripMode.mode,
            // Whole-month trips ignore the short booked-out spans so next month can be picked.
            disabled = if (ui.tripMode == TripMode.Month) pastOnly else booked,
            onEvent = { event ->
                val message =
                    when (event) {
                        is SelectionEvent.RangeTooShort -> "Minimum stay is one night"
                        is SelectionEvent.RangeTooLong -> "Maximum stay is 13 nights"
                        else -> "Those dates aren't available"
                    }
                scope.launch { snackbar.showSnackbar(message) }
            },
            disallowDisabledInRange = rules,
            minRangeDays = if (rules) MIN_STAY_DAYS else 1,
            maxRangeDays = if (rules) MAX_STAY_DAYS else null,
        )
    SideEffect { TourHooks.trips = selection }
    val startMonth = YearMonth(today.year, today.month)
    val calendarState = rememberCalendarState(startMonth = startMonth, endMonth = CalendarPages.monthAt(startMonth, 5))

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TripMode.entries.forEach { option ->
                    FilterChip(
                        selected = option == ui.tripMode,
                        onClick = { ui.tripMode = option },
                        label = { Text(option.label) },
                    )
                }
                if (ui.tripMode == TripMode.Range) {
                    FilterChip(
                        selected = ui.stayRules,
                        onClick = { ui.stayRules = !ui.stayRules },
                        label = { Text("Stay rules") },
                    )
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = { selection.set(SelectionPresets.nextWeekend(today)) },
                    label = { Text("Weekend") },
                )
                AssistChip(
                    onClick = { selection.set(SelectionPresets.nextDays(today, 7)) },
                    label = { Text("Next 7 days") },
                )
                if (selection.selection != Selection.Empty) {
                    AssistChip(onClick = { selection.clear() }, label = { Text("Clear") })
                }
            }
            HorizontalDivider(Modifier.padding(top = 4.dp))
            VerticalCalendar(
                state = calendarState,
                modifier = Modifier.weight(1f),
                stickyMonthHeaders = true,
                dragSelection = selection,
                dayContent = { day ->
                    DefaultDay(
                        day = day,
                        selectionState = selection,
                        today = today,
                        showOutDates = false,
                        info =
                            if (day.date >= today && !selection.isDisabled(day.date)) {
                                DayInfo(label = "$" + nightlyPrice(day.date))
                            } else {
                                null
                            },
                    )
                },
            )
            // A drag starts as a one-day range, which is not a stay yet.
            TripSummary(selection.selection.range?.takeIf { it.start < it.endInclusive })
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp))
    }
}

@Composable
private fun TripSummary(range: ClosedRange<LocalDate>?) {
    val text =
        if (range == null) {
            "Drag across days, or tap a week or month"
        } else {
            val nights = range.start.daysUntil(range.endInclusive)
            val total = (0 until nights).sumOf { nightlyPrice(range.start.plus(it, DateTimeUnit.DAY)) }
            "${range.start} → ${range.endInclusive} · $nights night${if (nights == 1) "" else "s"} · $$total"
        }
    Surface(tonalElevation = 3.dp) {
        Text(
            text,
            Modifier.fillMaxWidth().padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
