@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.sample

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.compose.CalendarNavHeader
import me.kozakov.orrery.compose.DefaultDay
import me.kozakov.orrery.compose.HorizontalCalendar
import me.kozakov.orrery.compose.YearMonthLevel
import me.kozakov.orrery.compose.YearMonthTransitionHost
import me.kozakov.orrery.compose.YearMonthTransitionState
import me.kozakov.orrery.compose.currentDate
import me.kozakov.orrery.compose.rememberCalendarState
import me.kozakov.orrery.compose.rememberYearCalendarState
import me.kozakov.orrery.compose.rememberYearMonthTransitionState
import me.kozakov.orrery.core.DayInfoProvider
import me.kozakov.orrery.lunar.LunarDayInfoProvider

/** Test tags the :baselineprofile journeys find through testTagsAsResourceId. */
internal const val ZOOM_HOST_TAG = "zoom_host"
internal const val ZOOM_BACK_TAG = "zoom_back"

/** The tag of a mini-month of the zoom overview, by month number (1-12). */
internal fun zoomMonthTag(month: YearMonth): String = "zoom_month_${month.month.number}"

// The Almanac tab's default, so both year overviews look the same.
private val ZoomFirstDayOfWeek = DayOfWeek.MONDAY

/**
 * Year ↔ month zoom (#142): tapping a mini-month of the year overview zooms into that month
 * with [YearMonthTransitionHost]; the month's "Year" button, the system back or Escape zoom
 * back out into its cell. The Android sample's Zoom tab and the iOS sample app (iosApp/, #185)
 * both show it. The :baselineprofile YearMonthZoomBenchmark measures this screen.
 */
@Composable
fun YearZoomScreen() {
    val today = remember { currentDate() }
    val provider = remember { LunarDayInfoProvider() }
    val yearState = rememberYearCalendarState(firstVisibleYear = today.year)
    val transition = rememberYearMonthTransitionState(initialMonth = YearMonth(today.year, today.month))
    Column(Modifier.fillMaxSize()) {
        // The arrows would scroll the overview under an open month; the month pages with its own header.
        YearNavRow(yearState, enabled = transition.level == YearMonthLevel.Year)
        YearMonthTransitionHost(
            state = transition,
            yearState = yearState,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag(ZOOM_HOST_TAG),
            yearMonthContent = { month ->
                // The cell's clickable merges this content, but its tag stays on the unmerged
                // node, which UiAutomator still finds as a resource id.
                RichMiniMonth(month, today, ZoomFirstDayOfWeek, provider, Modifier.testTag(zoomMonthTag(month)))
            },
            monthContent = { month, _ -> ZoomMonthLayer(month, today, provider, transition) },
        )
    }
}

/**
 * The month layer: a visible "Year" button (iOS has no system back) over a paged month grid.
 * The button closes into the month paged to; the system back and Escape close into the
 * month opened, as YearMonthTransitionHost documents.
 */
@Composable
private fun ZoomMonthLayer(
    month: YearMonth,
    today: LocalDate,
    provider: DayInfoProvider,
    transition: YearMonthTransitionState,
) {
    val scope = rememberCoroutineScope()
    // Composed once per open, already at the tapped month, so the zoom never shows another one.
    val calendarState = rememberCalendarState(firstVisibleMonth = month, firstDayOfWeek = ZoomFirstDayOfWeek)
    // A month opened while this layer is still composed (a close retargeted before it ended)
    // keeps the remembered state: follow it, as YearMonthTransitionHost documents.
    LaunchedEffect(month) {
        if (calendarState.firstVisibleMonth != month) calendarState.scrollToMonth(month)
    }
    // Opaque, so the fading year overview does not show through the month.
    Surface(Modifier.fillMaxSize()) {
        Column {
            TextButton(
                onClick = { scope.launch { transition.closeMonth(calendarState.firstVisibleMonth) } },
                modifier = Modifier.testTag(ZOOM_BACK_TAG),
            ) {
                // The label names the target; an icon description would be read twice.
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Year")
            }
            CalendarNavHeader(state = calendarState)
            HorizontalCalendar(state = calendarState, modifier = Modifier.fillMaxWidth()) { day ->
                DefaultDay(day = day, today = today, info = provider.info(day.date))
            }
        }
    }
}
