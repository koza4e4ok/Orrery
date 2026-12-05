package me.kozakov.orrery.compose

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi

/** A linear 1 s zoom, so a clock offset in ms reads directly as progress. */
internal val LinearTestSpec = tween<Float>(durationMillis = 1000, easing = LinearEasing)

/** A host on 2026 with a fixed today; cells are tagged "m-<month>", the month layer "month-<month>". */
@OptIn(ExperimentalOrreryApi::class)
@Composable
internal fun TestTransitionHost(
    state: YearMonthTransitionState,
    reducedMotionPolicy: ReducedMotionPolicy = ReducedMotionPolicy.Never,
    onYearCell: () -> Unit = {},
    onMonthLayer: () -> Unit = {},
) {
    YearMonthTransitionHost(
        state = state,
        yearState = rememberYearCalendarState(startYear = 2026, endYear = 2026, firstVisibleYear = 2026),
        reducedMotionPolicy = reducedMotionPolicy,
        animationSpec = LinearTestSpec,
        closeAnimationSpec = LinearTestSpec,
        yearMonthContent = { ym ->
            onYearCell()
            CalendarDefaults.MiniMonth(ym, Modifier.testTag("m-$ym"), today = LocalDate(2026, 7, 20))
        },
    ) { month, _ ->
        onMonthLayer()
        HorizontalCalendar(
            state =
                rememberCalendarState(
                    startMonth = month,
                    endMonth = month,
                    firstVisibleMonth = month,
                    firstDayOfWeek = DayOfWeek.MONDAY,
                ),
            modifier = Modifier.testTag("month-$month"),
            dayContent = { day -> Text(day.date.day.toString()) },
        )
    }
}

internal val July2026 = YearMonth(2026, 7)
