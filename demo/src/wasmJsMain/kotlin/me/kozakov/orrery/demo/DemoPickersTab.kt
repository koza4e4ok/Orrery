package me.kozakov.orrery.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import me.kozakov.orrery.compose.DatePickerDefaults
import me.kozakov.orrery.compose.OrreryDatePickerDialog
import me.kozakov.orrery.compose.OrreryDateRangePickerDialog
import me.kozakov.orrery.compose.OrreryDateTimePickerDialog
import me.kozakov.orrery.compose.OrreryMonthPickerDialog
import me.kozakov.orrery.compose.rememberOrreryDatePickerState
import me.kozakov.orrery.compose.rememberOrreryDateRangePickerState
import me.kozakov.orrery.compose.rememberOrreryDateTimePickerState
import me.kozakov.orrery.compose.rememberOrreryMonthPickerState

private enum class DemoPicker { Date, Range, DateTime, Month }

/** The Material 3 picker dialogs: single date, date range, date and time, and month only. */
@Composable
internal fun PickersTab(ui: DemoUiState) {
    var open by remember { mutableStateOf<DemoPicker?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PickerCard("Single date", ui.pickedDate ?: "No date picked", "Pick date") { open = DemoPicker.Date }
        PickerCard("Date range", ui.pickedRange ?: "No range picked", "Pick range") { open = DemoPicker.Range }
        PickerCard("Date and time", ui.pickedDateTime ?: "No date and time picked", "Pick date and time") {
            open = DemoPicker.DateTime
        }
        PickerCard("Card expiry (month only)", ui.pickedMonth ?: "No month picked", "Pick month") {
            open = DemoPicker.Month
        }
    }
    val close = { open = null }
    when (open) {
        DemoPicker.Date -> DatePicker(ui, close)
        DemoPicker.Range -> RangePicker(ui, close)
        DemoPicker.DateTime -> DateTimePicker(ui, close)
        DemoPicker.Month -> MonthPicker(ui, close)
        null -> Unit
    }
}

@Composable
private fun PickerCard(
    title: String,
    result: String,
    action: String,
    onClick: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                result,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onClick) { Text(action) }
        }
    }
}

@Composable
private fun DatePicker(
    ui: DemoUiState,
    close: () -> Unit,
) {
    val state = rememberOrreryDatePickerState()
    OrreryDatePickerDialog(
        onDismissRequest = close,
        confirmButton = {
            TextButton(
                onClick = {
                    ui.pickedDate = state.selectedDate?.toString()
                    close()
                },
                enabled = state.selectedDate != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        state = state,
    )
}

@Composable
private fun RangePicker(
    ui: DemoUiState,
    close: () -> Unit,
) {
    val state = rememberOrreryDateRangePickerState()
    OrreryDateRangePickerDialog(
        onDismissRequest = close,
        confirmButton = {
            val start = state.selectedStartDate
            val end = state.selectedEndDate
            TextButton(
                onClick = {
                    if (start != null && end != null) ui.pickedRange = "$start – $end"
                    close()
                },
                enabled = start != null && end != null,
            ) { Text("Save") }
        },
        state = state,
        today = ui.today,
        presets = DatePickerDefaults.rangePresets(today = ui.today),
    )
}

@Composable
private fun DateTimePicker(
    ui: DemoUiState,
    close: () -> Unit,
) {
    val state = rememberOrreryDateTimePickerState()
    OrreryDateTimePickerDialog(
        onDismissRequest = close,
        confirmButton = {
            TextButton(onClick = {
                ui.pickedDateTime = state.selectedDateTime?.toString()
                close()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        state = state,
    )
}

@Composable
private fun MonthPicker(
    ui: DemoUiState,
    close: () -> Unit,
) {
    val thisMonth = YearMonth(ui.today.year, ui.today.month)
    val state = rememberOrreryMonthPickerState(range = thisMonth..thisMonth.plus(20, DateTimeUnit.YEAR))
    OrreryMonthPickerDialog(
        onDismissRequest = close,
        confirmButton = {
            TextButton(
                onClick = {
                    ui.pickedMonth = state.selectedMonth?.toString()
                    close()
                },
                enabled = state.selectedMonth != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        state = state,
    )
}
