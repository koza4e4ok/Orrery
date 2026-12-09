@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.compose.CalendarNavHeader
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.YearMonthLevel
import me.kozakov.orrery.compose.YearMonthTransitionHost
import me.kozakov.orrery.compose.rememberCalendarState

/**
 * Year ↔ month zoom (#142): a mini-month of the year overview zooms into its month; the
 * month's "Year" button or Escape zoom back into the cell. The browser back button is not
 * wired (ADR 0011).
 */
@Composable
internal fun ZoomTab(ui: DemoUiState) {
    val scope = rememberCoroutineScope()
    val yearState = ui.zoomYearState
    val zoom = ui.zoomState
    val yearShown = zoom.level == YearMonthLevel.Year
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val year = yearState.firstVisibleYear
            TextButton(
                onClick = { scope.launch { yearState.animateScrollToYear(year - 1) } },
                enabled = yearShown,
            ) { Text("← ${year - 1}") }
            Text(year.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(
                onClick = { scope.launch { yearState.animateScrollToYear(year + 1) } },
                enabled = yearShown,
            ) { Text("${year + 1} →") }
        }
        YearMonthTransitionHost(
            state = zoom,
            yearState = yearState,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        ) { month, _ -> ZoomMonth(ui, month) }
    }
}

/** The month layer, with a visible "Year" button that closes into the month paged to. */
@Composable
private fun ZoomMonth(
    ui: DemoUiState,
    month: YearMonth,
) {
    val scope = rememberCoroutineScope()
    // Composed once per open, already at the tapped month.
    val calendarState = rememberCalendarState(firstVisibleMonth = month)
    // A month opened while this layer is still composed (a close retargeted before it ended)
    // keeps the remembered state: follow it, as YearMonthTransitionHost documents.
    LaunchedEffect(month) {
        if (calendarState.firstVisibleMonth != month) calendarState.scrollToMonth(month)
    }
    // Opaque, so the fading year overview does not show through the month.
    Surface(Modifier.fillMaxSize()) {
        Column {
            TextButton(onClick = { scope.launch { ui.zoomState.closeMonth(calendarState.firstVisibleMonth) } }) {
                Text("← Year")
            }
            CalendarNavHeader(state = calendarState)
            HorizontalCalendar(state = calendarState, modifier = Modifier.fillMaxWidth()) { day ->
                DefaultDay(day = day, today = ui.today)
            }
        }
    }
}
