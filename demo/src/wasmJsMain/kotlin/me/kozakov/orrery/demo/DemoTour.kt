@file:OptIn(ExperimentalOrreryApi::class, InternalOrreryApi::class)

package me.kozakov.orrery.demo

import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.compose.CalendarDensity
import me.kozakov.orrery.compose.CalendarSelectionState
import me.kozakov.orrery.compose.CollapsibleCalendarAnchor
import me.kozakov.orrery.compose.OrreryDateFieldState
import me.kozakov.orrery.core.Selection

/** TEMPORARY: tab-local state the tour drives; the tabs register it while they are shown. */
internal object TourHooks {
    var birthDate: OrreryDateFieldState? = null
    var checkIn: OrreryDateFieldState? = null
    var checkOut: OrreryDateFieldState? = null
    var trips: CalendarSelectionState? = null
    var almanac: CalendarSelectionState? = null
}

/** Shows [date] digit by digit, as if it were typed. */
private suspend fun OrreryDateFieldState.type(date: LocalDate) {
    setDate(date)
    val digits = rawDigits
    for (n in 0..digits.length) {
        restore(digits.take(n), incompleteIsError = false, savedPattern = pattern)
        delay(110)
    }
}

/** TEMPORARY: auto-playing tour used to record the README GIFs. */
@Suppress("LongMethod")
internal suspend fun DemoUiState.playTour(onLoop: () -> Unit = { println("ORRERY_DEMO_LOOP") }) {
    val month = YearMonth(today.year, today.month)
    val initialEvents = events
    // The second Tuesday of this month: an occurrence of the RRULE board meeting.
    val boardDay = (8..14).map { LocalDate(today.year, today.month, it) }.first { it.dayOfWeek == DayOfWeek.TUESDAY }
    while (true) {
        // Marker the recording script waits for, so each GIF is exactly one loop.
        onLoop()
        tab = DemoTab.Month
        events = initialEvents
        selectedDay = today
        weekMode = false
        stackedOverlap = false
        editing = false
        endpoint = EndpointOption.Diagonal
        preset = StylePreset.Rounded
        density = CalendarDensity.Comfortable
        workWeekOnly = false
        showPicker = false
        habit = DemoHabit.Water
        almanacSystem = AlmanacSystem.Lunar
        almanacStyle = AlmanacStyle.Default
        staysSelection.clear()
        monthState.scrollToMonth(month)
        delay(1500)
        selectedDay = boardDay
        delay(1600)
        monthState.animateScrollToMonth(month.plus(1, DateTimeUnit.MONTH))
        delay(1500)
        monthState.animateScrollToMonth(month)
        delay(600)

        tab = DemoTab.Agenda
        delay(1200)
        collapsible.animateTo(CollapsibleCalendarAnchor.TwoWeeks)
        delay(900)
        collapsible.animateTo(CollapsibleCalendarAnchor.Week)
        delay(900)
        // The Mon-Fri filter follows through the strip, the morph and the month grid.
        workWeekOnly = true
        delay(1000)
        collapsible.animateTo(CollapsibleCalendarAnchor.Month)
        delay(1100)
        workWeekOnly = false
        delay(500)
        agendaSelection.set(Selection(single = today.plus(2, DateTimeUnit.DAY)))
        delay(900)
        agendaSelection.set(Selection(single = today))

        tab = DemoTab.Schedule
        delay(1300)
        stackedOverlap = true
        delay(1300)
        stackedOverlap = false
        editing = true
        delay(900)
        // The results the drag gestures report: create, move, then resize.
        events = events.withNewEvent(today, LocalTime(13, 0), LocalTime(14, 0))
        delay(1200)
        events = events.withRescheduled(events.last(), today, LocalTime(14, 30), LocalTime(15, 30))
        delay(1100)
        events = events.withRescheduled(events.last(), today, LocalTime(14, 30), LocalTime(16, 0))
        delay(1200)
        editing = false
        weekMode = true
        delay(1600)

        tab = DemoTab.Stays
        delay(900)
        staysSelection.set(
            Selection(rangeStart = today.plus(10, DateTimeUnit.DAY), rangeEnd = today.plus(14, DateTimeUnit.DAY)),
        )
        delay(1500)
        endpoint = EndpointOption.Split
        delay(1100)
        endpoint = EndpointOption.Diagonal
        showPicker = true
        delay(1700)
        showPicker = false
        delay(400)

        tab = DemoTab.Trips
        delay(800)
        TourHooks.trips?.set(
            Selection(rangeStart = today.plus(2, DateTimeUnit.DAY), rangeEnd = today.plus(7, DateTimeUnit.DAY)),
        )
        delay(1300)

        tab = DemoTab.Inputs
        delay(600)
        TourHooks.birthDate?.type(LocalDate(2000, 12, 16))
        delay(500)
        // Check-out before check-in shows the form error, then a valid date clears it.
        TourHooks.checkIn?.setDate(today.plus(5, DateTimeUnit.DAY))
        delay(400)
        TourHooks.checkOut?.type(today.plus(3, DateTimeUnit.DAY))
        delay(1100)
        TourHooks.checkOut?.setDate(today.plus(9, DateTimeUnit.DAY))
        delay(1100)

        tab = DemoTab.Habits
        delay(1100)
        habit = DemoHabit.Run
        delay(1300)

        tab = DemoTab.Almanac
        delay(1000)
        TourHooks.almanac?.set(Selection(single = today))
        almanacStyle = AlmanacStyle.Galaxy
        delay(1500)
        almanacStyle = AlmanacStyle.FullScreen
        delay(1500)

        tab = DemoTab.Styles
        delay(1100)
        workWeekOnly = true
        delay(1100)
        preset = StylePreset.Bordered
        density = CalendarDensity.Expanded
        delay(1300)
        preset = StylePreset.Default
        density = CalendarDensity.Compact
        delay(1100)
    }
}
