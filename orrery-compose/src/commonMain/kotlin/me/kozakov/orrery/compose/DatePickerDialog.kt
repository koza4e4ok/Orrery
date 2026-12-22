package me.kozakov.orrery.compose

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/**
 * Material-3-shaped date picker dialog over Orrery's calendar. Selection
 * lives in [state]; read state.selectedDate in your confirm button. The
 * headline toggles between calendar picking and locale-formatted text
 * input. Strings localize via [strings].
 */
@Composable
public fun OrreryDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    state: OrreryDatePickerState = rememberOrreryDatePickerState(),
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    colors: CalendarDayColors = CalendarDefaults.dayColors(),
    shapes: CalendarDayShapes = CalendarDefaults.dayShapes(),
    today: LocalDate = currentDate(),
    strings: DatePickerStrings = DatePickerDefaults.strings(),
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        // Platform default width leaves the Surface's width ambiguous, which thrashes
        // measurement indefinitely once an OutlinedTextField is in the composition.
        // Filling the window up to 360 dp keeps the width definite and inside narrow windows.
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = modifier.widthIn(max = PickerDialogMaxWidth).fillMaxWidth(),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    strings.title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DirectionalHeadline(
                        targetState = state.selectedDate,
                        compare = ::compareNullableDates,
                        label = "datePickerHeadline",
                        modifier = Modifier.weight(1f),
                    ) { date ->
                        FittingHeadline(
                            text =
                                date?.let { PlatformDateFormat.formatDate(it, DateFormattingStyle.Medium) }
                                    ?: strings.headlinePlaceholder,
                            style = MaterialTheme.typography.headlineLarge,
                            compactStyle = MaterialTheme.typography.headlineSmall,
                        )
                    }
                    DisplayModeToggle(state, strings)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                // On short windows (landscape phones, split screen) the body scrolls so the
                // button row below always stays inside the dialog.
                Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    DatePickerContent(state, colors, shapes, today, strings)
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

private const val HEADLINE_ANIMATION_MILLIS = 150

/** Width of the single-month picker dialogs; narrower windows get the window's width. */
internal val PickerDialogMaxWidth = 360.dp

/**
 * Picker headline that slides and fades vertically when [targetState]
 * changes: values later in time (positive [compare]) enter from below and
 * push the old text up; earlier values enter from above.
 */
@Composable
internal fun <T> DirectionalHeadline(
    targetState: T,
    compare: (T, T) -> Int,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            val sign = if (compare(targetState, initialState) >= 0) 1 else -1
            val slide = tween<IntOffset>(HEADLINE_ANIMATION_MILLIS)
            val fade = tween<Float>(HEADLINE_ANIMATION_MILLIS)
            (slideInVertically(slide) { (it / 2) * sign } + fadeIn(fade))
                .togetherWith(slideOutVertically(slide) { -(it / 2) * sign } + fadeOut(fade))
        },
        contentAlignment = Alignment.CenterStart,
        label = label,
    ) { value -> content(value) }
}

/** Orders dates with null (no selection) before any date. */
internal fun compareNullableDates(
    a: LocalDate?,
    b: LocalDate?,
): Int =
    when {
        a == null && b == null -> 0
        a == null -> -1
        b == null -> 1
        else -> a.compareTo(b)
    }

/** Calendar/text-input body of [OrreryDatePickerDialog], shared with [OrreryDateTimePickerDialog]. */
@Composable
internal fun DatePickerContent(
    state: OrreryDatePickerState,
    colors: CalendarDayColors,
    shapes: CalendarDayShapes,
    today: LocalDate,
    strings: DatePickerStrings,
) {
    AnimatedContent(
        targetState = state.displayMode,
        transitionSpec = { fadeIn().togetherWith(fadeOut()) },
        label = "datePickerMode",
    ) { mode ->
        when (mode) {
            DatePickerDisplayMode.Picker -> {
                PickerPane(state, colors, shapes, today, strings)
            }

            DatePickerDisplayMode.Input -> {
                DateInputField(
                    value = state.selectedDate,
                    onValueChange = { state.selectedDate = it },
                    label = strings.inputLabel,
                    bounds = state.bounds,
                    isDisabled = state.selection::isDisabled,
                    strings = strings,
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    requestInitialFocus = true,
                )
            }
        }
    }
}

/** Headline icon switching [state] between calendar and text input. */
@Composable
internal fun DisplayModeToggle(
    state: OrreryDatePickerState,
    strings: DatePickerStrings,
) {
    val scope = rememberCoroutineScope()
    IconButton(onClick = {
        val next =
            if (state.displayMode == DatePickerDisplayMode.Picker) {
                DatePickerDisplayMode.Input
            } else {
                DatePickerDisplayMode.Picker
            }
        if (next == DatePickerDisplayMode.Picker) {
            state.selectedDate?.let { date ->
                scope.launch { state.calendar.scrollToMonth(YearMonth(date.year, date.month)) }
            }
        }
        state.displayMode = next
    }) {
        if (state.displayMode == DatePickerDisplayMode.Picker) {
            KeyboardGlyph(contentDescription = strings.switchToInputDescription)
        } else {
            CalendarGlyph(contentDescription = strings.switchToPickerDescription)
        }
    }
}

/** Keys that still work in an [inert] pane: they leave it or close the dialog. */
private val InertPaneKeys = setOf(Key.Tab, Key.Escape, Key.Back)

/** Hides a pane that is fading out from touch, keys and screen readers. */
private fun Modifier.inert(): Modifier =
    clearAndSetSemantics {}
        // The focused day keeps focus until the pane is gone, so Enter would still pick it.
        .onPreviewKeyEvent { it.key !in InertPaneKeys }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }

@Composable
private fun PickerPane(
    state: OrreryDatePickerState,
    colors: CalendarDayColors,
    shapes: CalendarDayShapes,
    today: LocalDate,
    strings: DatePickerStrings,
) {
    val scope = rememberCoroutineScope()
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    Column {
        CalendarNavHeader(
            state = state.calendar,
            onTitleClick = { showMonthPicker = !showMonthPicker },
            expanded = showMonthPicker,
            previousMonthContentDescription = strings.previousMonthDescription,
            nextMonthContentDescription = strings.nextMonthDescription,
        )
        // The two differ in height, so the dialog glides between them instead of jumping.
        AnimatedContent(
            targetState = showMonthPicker,
            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
            label = "datePickerPane",
        ) { monthPicker ->
            Box(if (monthPicker == showMonthPicker) Modifier else Modifier.inert()) {
                if (monthPicker) {
                    MonthYearPicker(
                        current = state.displayedMonth,
                        range = YearMonth(state.yearRange.first, 1)..YearMonth(state.yearRange.last, 12),
                        onSelect = { month ->
                            showMonthPicker = false
                            scope.launch { state.calendar.scrollToMonth(month) }
                        },
                        modifier = Modifier.height(320.dp),
                    )
                } else {
                    val initialFocus = rememberInitialDayFocus(state.selectedDate ?: today)
                    HorizontalCalendar(state = state.calendar) { day ->
                        DefaultDay(
                            day = day,
                            modifier = initialFocus(day),
                            selectionState = state.selection,
                            today = today,
                            colors = colors,
                            shapes = shapes,
                        )
                    }
                }
            }
        }
    }
}
