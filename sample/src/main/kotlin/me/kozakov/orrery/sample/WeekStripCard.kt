package me.kozakov.orrery.sample

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.WeekCalendar
import me.kozakov.orrery.compose.WeekStripDay
import me.kozakov.orrery.compose.rememberAnimatedDayValues
import me.kozakov.orrery.compose.rememberCalendarSelectionState
import me.kozakov.orrery.compose.rememberWeekCalendarState
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionMode
import java.time.format.DateTimeFormatter

/** Week strip with a progress ring per day and the selected date as a heading under it. */
@Composable
internal fun WeekStripCard(
    today: LocalDate,
    color: Color,
    progress: Map<LocalDate, Float>,
) {
    val selection =
        rememberCalendarSelectionState(
            mode = SelectionMode.Single(),
            initialSelection = Selection(single = today),
        )
    val animatedProgress = rememberAnimatedDayValues(progress)
    val colors = CalendarDefaults.weekStripDayColors(progressColor = color)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // No week header: every cell names its weekday.
            WeekCalendar(
                state = rememberWeekCalendarState(firstVisibleDate = today),
                weekHeader = null,
                dayContent = { day ->
                    WeekStripDay(
                        day = day,
                        selectionState = selection,
                        today = today,
                        colors = colors,
                        progress = animatedProgress,
                    )
                },
            )
            Text(
                dayHeading(selection.selection.single ?: today),
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

/** Weekday, day and month in the locale's own order: "Monday, November 23", "Понеділок, 23 листопада". */
@Composable
private fun dayHeading(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter =
        remember(locale) {
            DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale)
        }
    return formatter.format(date.toJavaLocalDate()).replaceFirstChar { it.titlecase(locale) }
}
