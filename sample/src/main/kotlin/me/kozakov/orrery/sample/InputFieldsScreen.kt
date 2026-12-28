@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.compose.OrreryDateField
import me.kozakov.orrery.compose.OrreryDatePickerDialog
import me.kozakov.orrery.compose.OrreryMonthField
import me.kozakov.orrery.compose.OrreryOutlinedDateField
import me.kozakov.orrery.compose.OrreryOutlinedDateRangeField
import me.kozakov.orrery.compose.OrreryOutlinedMonthField
import me.kozakov.orrery.compose.currentDate
import me.kozakov.orrery.compose.rememberOrreryDateFieldState
import me.kozakov.orrery.compose.rememberOrreryDatePickerState
import me.kozakov.orrery.compose.rememberOrreryDateRangeFieldState
import me.kozakov.orrery.compose.rememberOrreryMonthFieldState
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DateRangeInputValidation
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.MonthInputPattern

/**
 * The experimental masked date and month input fields (#198): bounds and disabled dates, a
 * form-level error passed in as `externalError`, the built-in, a custom and no picker button,
 * and state hoisted out of the fields. [InputViewsDemoActivity] shows the date and month fields
 * in XML. The date range field (#214) is Compose only.
 */
@Composable
internal fun InputFieldsScreen() {
    val today = remember { currentDate() }
    Column(Modifier.fillMaxSize()) {
        SampleHeroHeader(
            date = today,
            today = today,
            subtitle = "Masked Input Fields · Date, Range & Month",
            onTodayClick = {},
        )
        HorizontalDivider()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BirthDateCard(today)
            AppointmentCard(today)
            StayCard(today)
            TripCard(today)
            HoistedStateCard(today)
            MonthFieldsCard(today)
        }
    }
}

/** Outlined field in the locale's pattern, no later than today. */
@Composable
private fun BirthDateCard(today: LocalDate) {
    // The state is the single source of truth: read value and validation from it.
    val birthDate = rememberOrreryDateFieldState(maxDate = today)
    InputCard("Date of birth", "Locale pattern, not after today") {
        OrreryOutlinedDateField(
            state = birthDate,
            modifier = Modifier.fillMaxWidth().testTag("input-birth-date"),
            label = { Text("Date of birth") },
        )
        Status(describe(birthDate.validation))
    }
}

/** Filled field: the next 90 days, weekends disabled, the built-in picker greys them out. */
@Composable
private fun AppointmentCard(today: LocalDate) {
    val weekdaysOnly = remember { DisabledDates { daysOfWeek(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) } }
    val appointment =
        rememberOrreryDateFieldState(
            minDate = today,
            maxDate = today.plus(90, DateTimeUnit.DAY),
            disabledDates = weekdaysOnly,
        )
    var lastChange by rememberSaveable { mutableStateOf<String?>(null) }
    InputCard("Appointment", "Next 90 days, weekdays only") {
        OrreryDateField(
            state = appointment,
            modifier = Modifier.fillMaxWidth(),
            onDateChange = { date -> lastChange = date?.toString() ?: "cleared" },
            label = { Text("Appointment") },
        )
        Status(lastChange?.let { "onDateChange: $it" } ?: describe(appointment.validation))
    }
}

/**
 * Two fields composed into a range with a form-level check passed as `externalError`. The
 * check-out field opens the app's own picker dialog through `onPickerClick`.
 */
@Composable
private fun StayCard(today: LocalDate) {
    val checkIn = rememberOrreryDateFieldState(minDate = today)
    val checkOut = rememberOrreryDateFieldState(minDate = today)
    var ownPicker by rememberSaveable { mutableStateOf(false) }
    val inValue = checkIn.value
    val outValue = checkOut.value
    val rangeError =
        if (inValue != null && outValue != null && outValue <= inValue) "Check-out must be after check-in" else null
    InputCard("Stay", "Two fields and an externalError; check-out opens a custom picker") {
        OrreryOutlinedDateField(
            state = checkIn,
            modifier = Modifier.fillMaxWidth().testTag("input-check-in"),
            label = { Text("Check-in") },
        )
        OrreryOutlinedDateField(
            state = checkOut,
            modifier = Modifier.fillMaxWidth().testTag("input-check-out"),
            label = { Text("Check-out") },
            externalError = rangeError,
            onPickerClick = { ownPicker = true },
        )
        Status(
            if (inValue != null && outValue != null && rangeError == null) {
                "Stay: $inValue to $outValue"
            } else {
                "Enter both dates"
            },
        )
    }
    if (ownPicker) {
        // Any picker works: here a plain OrreryDatePickerDialog that starts at the check-in date.
        // The field still validates a picked date against its own bounds.
        val picker =
            rememberOrreryDatePickerState(
                initialDate = outValue ?: inValue,
                disabledDates = remember(today) { DisabledDates { before(today) } },
            )
        OrreryDatePickerDialog(
            onDismissRequest = { ownPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        checkOut.setDate(picker.selectedDate)
                        ownPicker = false
                    },
                    enabled = picker.selectedDate != null,
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { ownPicker = false }) { Text("Cancel") } },
            state = picker,
        )
    }
}

/** One range field instead of two date fields: it checks the order and the length by itself. */
@Composable
private fun TripCard(today: LocalDate) {
    val trip = rememberOrreryDateRangeFieldState(minDate = today, minRangeDays = 2, maxRangeDays = 14)
    InputCard("Trip", "One date range field, 2 to 14 days") {
        OrreryOutlinedDateRangeField(
            state = trip,
            modifier = Modifier.fillMaxWidth().testTag("input-trip"),
        )
        Status(describe(trip.validation))
    }
}

/** A fixed ISO pattern without a picker button, driven from outside through its hoisted state. */
@Composable
private fun HoistedStateCard(today: LocalDate) {
    val due = rememberOrreryDateFieldState(pattern = DateInputPattern.Iso)
    var checked by rememberSaveable { mutableStateOf<Boolean?>(null) }
    InputCard("Hoisted state", "ISO yyyy-MM-dd, no picker button; buttons write the state") {
        OrreryOutlinedDateField(
            state = due,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Due date") },
            showPickerButton = false,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { due.setDate(today) }) { Text("Today") }
            OutlinedButton(onClick = { due.clear() }) { Text("Clear") }
            // validate() turns an unfinished date into an error, as Enter and focus loss do.
            OutlinedButton(onClick = { checked = due.validate() }) { Text("Validate") }
        }
        Status(
            "digits \"${due.rawDigits}\" · " +
                when (checked) {
                    null -> describe(due.validation)
                    true -> "validate(): valid"
                    false -> "validate(): ${describe(due.validation)}"
                },
        )
    }
}

/** Month fields: a card expiry in MM/YY and a billing month in the locale pattern. */
@Composable
private fun MonthFieldsCard(today: LocalDate) {
    val thisMonth = YearMonth(today.year, today.month)
    val expiry =
        rememberOrreryMonthFieldState(
            minMonth = thisMonth,
            maxMonth = YearMonth(today.year + 10, today.month),
            pattern = MonthInputPattern.MmYy,
        )
    val billing = rememberOrreryMonthFieldState(maxMonth = thisMonth)
    InputCard("Month fields", "Card expiry (MM/YY, next 10 years) and a past billing month") {
        OrreryOutlinedMonthField(
            state = expiry,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Card expiry") },
            showPickerButton = false,
        )
        OrreryMonthField(
            state = billing,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Billing month") },
        )
        Status("Expiry: ${expiry.value ?: "-"} · Billing: ${billing.value ?: "-"}")
    }
}

@Composable
private fun InputCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}

@Composable
private fun Status(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun describe(validation: DateRangeInputValidation): String =
    when (validation) {
        is DateRangeInputValidation.Valid -> "Trip: ${validation.start} to ${validation.end}"
        is DateRangeInputValidation.Partial -> "Enter both dates"
        is DateRangeInputValidation.EndBeforeStart -> "The end is before the start"
        is DateRangeInputValidation.RangeTooShort -> "${validation.actualDays} of ${validation.minRangeDays} days"
        is DateRangeInputValidation.RangeTooLong -> "${validation.actualDays} days, over ${validation.maxRangeDays}"
        DateRangeInputValidation.Empty -> "Empty"
        else -> "Not accepted"
    }

// DateInputValidation may gain subtypes in a minor release, hence the else branch.
private fun describe(validation: DateInputValidation): String =
    when (validation) {
        is DateInputValidation.Valid -> "Valid: ${validation.date}"
        is DateInputValidation.Incomplete -> "${validation.digitsEntered} of ${validation.expectedDigits} digits"
        is DateInputValidation.OutOfRange -> "Out of range: ${validation.date}"
        is DateInputValidation.Disabled -> "Disabled: ${validation.date}"
        DateInputValidation.InvalidDate -> "Not a real date"
        DateInputValidation.Empty -> "Empty"
        else -> "Not accepted"
    }
