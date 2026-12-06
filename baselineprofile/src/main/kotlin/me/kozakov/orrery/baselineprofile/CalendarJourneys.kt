package me.kozakov.orrery.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

internal const val TARGET_PACKAGE = "me.kozakov.orrery.sample"

private const val UI_TIMEOUT_MS = 5_000L
private const val FLINGS_PER_DIRECTION = 3
private const val ZOOMS_PER_RUN = 3

// Longer than the open (300 ms) and close (250 ms) zooms of YearMonthTransitionDefaults, so
// every frame of a transition is inside the measured block.
private const val ZOOM_SETTLE_MS = 600L

// The tap lands in the middle of the overview's first mini-month row (February).
private const val FIRST_ROW_FRACTION = 10

/** Selects a bottom navigation tab of the sample by its label. */
internal fun MacrobenchmarkScope.openTab(label: String) {
    val tab = device.wait(Until.findObject(By.text(label)), UI_TIMEOUT_MS)
    checkNotNull(tab) { "Tab '$label' not found" }.click()
    device.waitForIdle()
}

/** Pages the Almanac tab's HorizontalCalendar forward and back. */
internal fun MacrobenchmarkScope.scrollHorizontalCalendar() {
    val calendar = findCalendar("almanac_calendar")
    fling(calendar, Direction.RIGHT)
    fling(calendar, Direction.LEFT)
}

/** Scrolls the Trips tab's VerticalCalendar down and back up. */
internal fun MacrobenchmarkScope.scrollVerticalCalendar() {
    val calendar = findCalendar("trips_calendar")
    fling(calendar, Direction.DOWN)
    fling(calendar, Direction.UP)
}

/**
 * On the Zoom tab: taps a mini-month of the year overview, waits for the zoom into the
 * month, then taps the month's "Year" button and waits for the zoom back (year → tap
 * month → back), a few times.
 */
internal fun MacrobenchmarkScope.zoomIntoMonthAndBack() {
    repeat(ZOOMS_PER_RUN) {
        val host = device.wait(Until.findObject(By.res("zoom_host")), UI_TIMEOUT_MS)
        val bounds = checkNotNull(host) { "Year/month zoom host not found" }.visibleBounds
        // A mini-month cell merges its content into one node, so tap by position.
        device.click(bounds.centerX(), bounds.top + bounds.height() / FIRST_ROW_FRACTION)
        checkNotNull(device.wait(Until.findObject(By.res("zoom_back")), UI_TIMEOUT_MS)) {
            "The month layer did not open"
        }
        SystemClock.sleep(ZOOM_SETTLE_MS)
        // Found again after the zoom settled: its bounds were still scaled while it opened.
        checkNotNull(device.findObject(By.res("zoom_back"))) { "Year button not found" }.click()
        check(device.wait(Until.gone(By.res("zoom_back")), UI_TIMEOUT_MS) == true) { "The month layer did not close" }
        SystemClock.sleep(ZOOM_SETTLE_MS)
    }
}

private fun MacrobenchmarkScope.findCalendar(tag: String): UiObject2 {
    val calendar = device.wait(Until.findObject(By.res(tag)), UI_TIMEOUT_MS)
    return checkNotNull(calendar) { "Calendar '$tag' not found" }.apply {
        // Keep gestures clear of the system navigation edges.
        setGestureMargin(device.displayWidth / 5)
    }
}

private fun MacrobenchmarkScope.fling(
    calendar: UiObject2,
    direction: Direction,
) {
    repeat(FLINGS_PER_DIRECTION) {
        calendar.fling(direction)
        device.waitForIdle()
    }
}
