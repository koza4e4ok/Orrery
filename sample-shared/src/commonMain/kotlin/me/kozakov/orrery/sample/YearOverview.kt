package me.kozakov.orrery.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.compose.YearCalendarState
import me.kozakov.orrery.core.DayInfoProvider
import me.kozakov.orrery.core.DayPosition
import me.kozakov.orrery.core.OutDateStyle
import me.kozakov.orrery.core.monthGrid

// Year overview pieces shared by the Android sample's Almanac and Zoom tabs and the iOS
// sample app (#185). They live in this multiplatform module so both hosts compile the same code.

/** Previous year, the shown year and next year, over a year overview; shared with [YearZoomScreen]. */
@Composable
fun YearNavRow(
    yearState: YearCalendarState,
    enabled: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(
            onClick = { scope.launch { yearState.animateScrollToYear(yearState.firstVisibleYear - 1) } },
            enabled = enabled,
        ) {
            Text("← ${yearState.firstVisibleYear - 1}")
        }
        Text(
            text = yearState.firstVisibleYear.toString(),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        TextButton(
            onClick = { scope.launch { yearState.animateScrollToYear(yearState.firstVisibleYear + 1) } },
            enabled = enabled,
        ) {
            Text("${yearState.firstVisibleYear + 1} →")
        }
    }
}

/** A mini-month of the year overview with today and holidays marked; shared with [YearZoomScreen]. */
@Composable
fun RichMiniMonth(
    yearMonth: YearMonth,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    provider: DayInfoProvider,
    modifier: Modifier = Modifier,
) {
    val isCurrentMonth = yearMonth.year == today.year && yearMonth.month == today.month
    Column(modifier.padding(6.dp)) {
        Text(
            // The enum names are ASCII, so this needs no locale (java.util.Locale is JVM-only).
            text =
                yearMonth.month.name
                    .take(3)
                    .lowercase()
                    .replaceFirstChar { it.uppercaseChar() },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isCurrentMonth) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        monthGrid(yearMonth, firstDayOfWeek, OutDateStyle.None).weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.days.forEach { day ->
                    val isMonthDate = day.position == DayPosition.MonthDate
                    val isToday = isMonthDate && day.date == today
                    val isHoliday = isMonthDate && provider.info(day.date)?.isHoliday == true
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .then(
                                    if (isToday) {
                                        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                    } else {
                                        Modifier
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isMonthDate) day.date.day.toString() else "",
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = if (isToday || isHoliday) FontWeight.Bold else FontWeight.Normal,
                            color =
                                when {
                                    isToday -> MaterialTheme.colorScheme.onPrimary
                                    isHoliday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                }
            }
        }
    }
}
