@file:OptIn(InternalOrreryApi::class) // The picker dialog is shared with orrery-views.

package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DateRangeInputValidation

/** How a date range field arranges its start and end. */
@ExperimentalOrreryApi
public enum class DateRangeFieldLayout {
    /** Side by side when both dates fit at the current font scale (360 dp wide at 100%), else stacked. */
    Adaptive,

    /** Always side by side. */
    SideBySide,

    /** Always the end below the start. */
    Stacked,
}

private val MinSideBySideWidth = 360.dp
private val SideBySideSpacing = 12.dp
private val StackedSpacing = 8.dp

@OptIn(ExperimentalOrreryApi::class)
internal fun DateRangeFieldLayout.isSideBySide(
    availableWidth: Dp,
    fontScale: Float,
): Boolean =
    when (this) {
        DateRangeFieldLayout.Adaptive -> availableWidth >= MinSideBySideWidth * maxOf(1f, fontScale)
        DateRangeFieldLayout.SideBySide -> true
        DateRangeFieldLayout.Stacked -> false
    }

/**
 * Strings for [OrreryOutlinedDateRangeField] and [OrreryDateRangeField].
 * [DateFieldDefaults.rangeStrings] resolves them from the current locale's resources; callers
 * can override any of them.
 *
 * @property startLabel Label of the start field ("Start date").
 * @property endLabel Label of the end field ("End date").
 * @property openPickerDescription Content description of the calendar button ("Open date range picker").
 * @property formatHint Supporting text of an end without an error; a template whose `%1$s`
 *   receives the pattern ("Format: %1$s").
 * @property incompleteError Error for an unfinished date; a template whose `%s` receives the
 *   pattern ("Date must match %s").
 * @property invalidDateError Error for digits that name no real date ("Enter a valid date").
 * @property outOfRangeError Error for a date outside the field's minimum and maximum.
 * @property disabledDateError Error for a disabled start or end date.
 * @property missingStartError Error for an empty start next to an entered end ("Enter a start date").
 * @property missingEndError Error for an empty end next to an entered start ("Enter an end date").
 * @property endBeforeStartError Error for an end before the start.
 * @property rangeTooShortError Error for a range with too few days; a template whose `%1$d`
 *   receives the minimum ("Select at least %1$d days").
 * @property rangeTooLongError Error for a range with too many days; a template whose `%1$d`
 *   receives the maximum ("Select at most %1$d days").
 * @property containsDisabledError Error for a disabled date between the start and the end.
 * @property pickerConfirm Confirm button of the built-in picker dialog ("OK").
 */
@ExperimentalOrreryApi
@Immutable
public class DateRangeFieldStrings(
    public val startLabel: String,
    public val endLabel: String,
    public val openPickerDescription: String,
    public val formatHint: String,
    public val incompleteError: String,
    public val invalidDateError: String,
    public val outOfRangeError: String,
    public val disabledDateError: String,
    public val missingStartError: String,
    public val missingEndError: String,
    public val endBeforeStartError: String,
    public val rangeTooShortError: String,
    public val rangeTooLongError: String,
    public val containsDisabledError: String,
    public val pickerConfirm: String,
)

/**
 * Two linked Material 3 outlined text fields for the start and end of a date range, in the
 * locale's numeric format. Each end takes digits and pasted dates like [OrreryOutlinedDateField];
 * together they are checked against [OrreryDateRangeFieldState]'s range rules. The ends sit side
 * by side when there is room and are stacked otherwise, see [layout].
 *
 * An unfinished date becomes an error when focus moves to the other end or leaves the field, a
 * missing one when focus leaves the field. A range that breaks a rule is an error as soon as both
 * dates are complete.
 *
 * The calendar button on the end field opens [OrreryDateRangePickerDialog] and writes both dates
 * back, and focus returns to where it was; pass [onPickerClick] to show your own picker instead,
 * or [showPickerButton] false to hide the button.
 *
 * @param onRangeChange Called with the new [OrreryDateRangeFieldState.value] whenever typing or
 *   the picker changes it.
 * @param externalError Error from outside the field, e.g. form validation; the field's own error wins.
 * @param onPickerClick Replaces the built-in picker; moving focus to your own picker counts as
 *   leaving the field, so an unfinished or missing date becomes an error.
 * @param keyboardOptions Options of both ends, except that the start's IME action is always Next.
 * @param keyboardActions Actions of the end field; the start's Next moves to the end field.
 * @param pickerPresets Preset ranges offered by the built-in picker, see [DatePickerDefaults.rangePresets].
 */
@ExperimentalOrreryApi
@Composable
public fun OrreryOutlinedDateRangeField(
    state: OrreryDateRangeFieldState,
    modifier: Modifier = Modifier,
    onRangeChange: ((ClosedRange<LocalDate>?) -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    layout: DateRangeFieldLayout = DateRangeFieldLayout.Adaptive,
    startLabel: (@Composable () -> Unit)? = DefaultFieldSlot,
    endLabel: (@Composable () -> Unit)? = DefaultFieldSlot,
    externalError: String? = null,
    showPickerButton: Boolean = true,
    onPickerClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = DateFieldDefaults.keyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    shape: Shape = OutlinedTextFieldDefaults.shape,
    strings: DateRangeFieldStrings = DateFieldDefaults.rangeStrings(),
    pickerStrings: DatePickerStrings = DatePickerDefaults.strings(),
    pickerPresets: List<DateRangePreset> = emptyList(),
    pickerDayColors: CalendarDayColors = CalendarDefaults.dayColors(),
    pickerDayShapes: CalendarDayShapes = CalendarDefaults.dayShapes(),
    today: LocalDate = currentDate(),
) {
    DateRangeFieldImpl(
        outlined = true,
        state,
        modifier,
        onRangeChange,
        enabled,
        readOnly,
        layout,
        startLabel,
        endLabel,
        externalError,
        showPickerButton,
        onPickerClick,
        keyboardOptions,
        keyboardActions,
        colors,
        shape,
        strings,
        pickerStrings,
        pickerPresets,
        pickerDayColors,
        pickerDayShapes,
        today,
    )
}

/** The filled ([TextField][androidx.compose.material3.TextField]) variant of [OrreryOutlinedDateRangeField]. */
@ExperimentalOrreryApi
@Composable
public fun OrreryDateRangeField(
    state: OrreryDateRangeFieldState,
    modifier: Modifier = Modifier,
    onRangeChange: ((ClosedRange<LocalDate>?) -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    layout: DateRangeFieldLayout = DateRangeFieldLayout.Adaptive,
    startLabel: (@Composable () -> Unit)? = DefaultFieldSlot,
    endLabel: (@Composable () -> Unit)? = DefaultFieldSlot,
    externalError: String? = null,
    showPickerButton: Boolean = true,
    onPickerClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = DateFieldDefaults.keyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = TextFieldDefaults.colors(),
    shape: Shape = TextFieldDefaults.shape,
    strings: DateRangeFieldStrings = DateFieldDefaults.rangeStrings(),
    pickerStrings: DatePickerStrings = DatePickerDefaults.strings(),
    pickerPresets: List<DateRangePreset> = emptyList(),
    pickerDayColors: CalendarDayColors = CalendarDefaults.dayColors(),
    pickerDayShapes: CalendarDayShapes = CalendarDefaults.dayShapes(),
    today: LocalDate = currentDate(),
) {
    DateRangeFieldImpl(
        outlined = false,
        state,
        modifier,
        onRangeChange,
        enabled,
        readOnly,
        layout,
        startLabel,
        endLabel,
        externalError,
        showPickerButton,
        onPickerClick,
        keyboardOptions,
        keyboardActions,
        colors,
        shape,
        strings,
        pickerStrings,
        pickerPresets,
        pickerDayColors,
        pickerDayShapes,
        today,
    )
}

/** The part of the field that gets focus back when the picker closes. */
private enum class RangePart { Start, End, PickerButton }

@OptIn(ExperimentalOrreryApi::class)
@Suppress("LongParameterList")
@Composable
private fun DateRangeFieldImpl(
    outlined: Boolean,
    state: OrreryDateRangeFieldState,
    modifier: Modifier,
    onRangeChange: ((ClosedRange<LocalDate>?) -> Unit)?,
    enabled: Boolean,
    readOnly: Boolean,
    layout: DateRangeFieldLayout,
    startLabel: (@Composable () -> Unit)?,
    endLabel: (@Composable () -> Unit)?,
    externalError: String?,
    showPickerButton: Boolean,
    onPickerClick: (() -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    colors: TextFieldColors,
    shape: Shape,
    strings: DateRangeFieldStrings,
    pickerStrings: DatePickerStrings,
    pickerPresets: List<DateRangePreset>,
    pickerDayColors: CalendarDayColors,
    pickerDayShapes: CalendarDayShapes,
    today: LocalDate,
) {
    val requesters = remember { RangePart.entries.associateWith { FocusRequester() } }
    val endRequester = requesters.getValue(RangePart.End)
    var focusedText by remember { mutableStateOf<RangePart?>(null) }
    var fieldFocused by remember { mutableStateOf(false) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var pickerWasOpen by remember { mutableStateOf(false) }
    // The ordinal of a [RangePart]: not every platform can save an enum.
    var returnFocusTo by rememberSaveable { mutableIntStateOf(RangePart.PickerButton.ordinal) }
    var lastFocusedText by remember { mutableStateOf<RangePart?>(null) }

    fun Modifier.rangePart(part: RangePart): Modifier =
        focusRequester(requesters.getValue(part)).onFocusChanged {
            if (it.isFocused) {
                focusedText = part
                // Only the other end taking over counts as leaving an end: the picker and its button
                // do not, nor does focus on its way back from the picker.
                if (!pickerOpen && !pickerWasOpen) {
                    if (lastFocusedText == RangePart.Start && part == RangePart.End) state.startState.validate()
                    if (lastFocusedText == RangePart.End && part == RangePart.Start) state.endState.validate()
                    lastFocusedText = part
                }
            } else if (focusedText == part) {
                focusedText = null
            }
        }

    val displayPattern =
        remember(state.pattern) { state.pattern.displayPlaceholder(PlatformDateFormat::uppercase) }
    val rangeError = rangeErrorMessage(state.validation, strings) ?: externalError.takeUnless { state.isError }
    var fieldWasFocused by remember { mutableStateOf(false) }
    LaunchedEffect(fieldFocused) {
        // Moving between the ends drops focus for a moment, so only a settled loss counts. An
        // open picker takes focus too, but the user has not left the field.
        if (fieldWasFocused && !fieldFocused && !pickerOpen) state.validate()
        fieldWasFocused = fieldFocused
    }
    BoxWithConstraints(modifier.onFocusChanged { fieldFocused = it.hasFocus }) {
        val sideBySide = layout.isSideBySide(maxWidth, LocalDensity.current.fontScale)
        // One Layout for both arrangements, so a resize keeps the fields, their focus and cursor.
        Layout(
            content = {
                RangeEndField(
                    outlined = outlined,
                    state = state.startState,
                    onInput = { text -> state.reporting(onRangeChange) { state.inputStart(text) } },
                    onSubmit = { state.startState.validate() },
                    modifier = Modifier.rangePart(RangePart.Start),
                    enabled = enabled,
                    readOnly = readOnly,
                    focused = focusedText == RangePart.Start,
                    label = resolveSlot(startLabel) { EndLabel(strings.startLabel) },
                    displayPattern = displayPattern,
                    ownError =
                        if (state.isStartMissing) {
                            strings.missingStartError
                        } else {
                            state.startState.errorMessage(strings, displayPattern)
                        },
                    rangeError = rangeError,
                    showRangeError = false,
                    showHint = rangeError == null || !sideBySide,
                    trailingIcon = null,
                    keyboardOptions = keyboardOptions.copy(imeAction = ImeAction.Next),
                    keyboardActions =
                        remember(endRequester) { KeyboardActions(onNext = { endRequester.requestFocus() }) },
                    colors = colors,
                    shape = shape,
                    strings = strings,
                )
                RangeEndField(
                    outlined = outlined,
                    state = state.endState,
                    onInput = { text -> state.reporting(onRangeChange) { state.inputEnd(text) } },
                    onSubmit = { state.validate() },
                    modifier = Modifier.rangePart(RangePart.End),
                    enabled = enabled,
                    readOnly = readOnly,
                    focused = focusedText == RangePart.End,
                    label = resolveSlot(endLabel) { EndLabel(strings.endLabel) },
                    displayPattern = displayPattern,
                    ownError =
                        if (state.isEndMissing) {
                            strings.missingEndError
                        } else {
                            state.endState.errorMessage(strings, displayPattern)
                        },
                    rangeError = rangeError,
                    showRangeError = !sideBySide,
                    showHint = rangeError == null,
                    trailingIcon =
                        if (showPickerButton) {
                            {
                                PickerButton(
                                    strings.openPickerDescription,
                                    enabled && !readOnly,
                                    Modifier.focusRequester(requesters.getValue(RangePart.PickerButton)),
                                ) {
                                    if (onPickerClick != null) {
                                        onPickerClick()
                                    } else {
                                        returnFocusTo = (focusedText ?: RangePart.PickerButton).ordinal
                                        pickerOpen = true
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    colors = colors,
                    shape = shape,
                    strings = strings,
                )
                if (sideBySide && rangeError != null) {
                    Text(
                        rangeError,
                        // Lines up with the supporting text it replaces.
                        Modifier
                            .padding(start = 16.dp, top = 4.dp, end = 16.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        color =
                            if (enabled) colors.errorSupportingTextColor else colors.disabledSupportingTextColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            measurePolicy = remember(sideBySide) { rangeFieldMeasurePolicy(sideBySide) },
        )
    }
    if (pickerOpen) {
        DateRangeFieldPickerDialog(
            state = state,
            onClose = { pickerOpen = false },
            onRangeChange = onRangeChange,
            strings = strings,
            pickerStrings = pickerStrings,
            pickerPresets = pickerPresets,
            pickerDayColors = pickerDayColors,
            pickerDayShapes = pickerDayShapes,
            today = today,
        )
    }
    LaunchedEffect(pickerOpen) {
        if (pickerWasOpen && !pickerOpen) {
            // Restored values are untrusted, so an unknown ordinal goes to the button.
            val target = RangePart.entries.getOrElse(returnFocusTo) { RangePart.PickerButton }
            // The requester has no node when the button was hidden while the picker was open.
            runCatching { requesters.getValue(target).requestFocus() }
        }
        pickerWasOpen = pickerOpen
    }
}

/** Places the start and end fields, and below them the shared error when there is one. */
private fun rangeFieldMeasurePolicy(sideBySide: Boolean) =
    MeasurePolicy { measurables, constraints ->
        val spacing = (if (sideBySide) SideBySideSpacing else StackedSpacing).roundToPx()
        val fieldConstraints =
            when {
                !constraints.hasBoundedWidth -> Constraints()
                sideBySide -> Constraints.fixedWidth(((constraints.maxWidth - spacing) / 2).coerceAtLeast(0))
                else -> Constraints.fixedWidth(constraints.maxWidth)
            }
        val start = measurables[0].measure(fieldConstraints)
        val end = measurables[1].measure(fieldConstraints)
        val fieldsWidth = if (sideBySide) start.width + spacing + end.width else maxOf(start.width, end.width)
        val fieldsHeight = if (sideBySide) maxOf(start.height, end.height) else start.height + spacing + end.height
        val error = measurables.getOrNull(2)?.measure(Constraints(maxWidth = fieldsWidth))
        layout(fieldsWidth, fieldsHeight + (error?.height ?: 0)) {
            start.placeRelative(0, 0)
            if (sideBySide) {
                end.placeRelative(start.width + spacing, 0)
            } else {
                end.placeRelative(0, start.height + spacing)
            }
            error?.placeRelative(0, fieldsHeight)
        }
    }

/** A default label; one line, because a long one would wrap inside words in a narrow empty field. */
@Composable
private fun EndLabel(text: String) = Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)

/**
 * One end of the range. [ownError] is this end's problem and [rangeError] one of the whole
 * range: both ends report it to screen readers, but it is printed once ([showRangeError]).
 */
@OptIn(ExperimentalOrreryApi::class)
@Suppress("LongParameterList")
@Composable
private fun RangeEndField(
    outlined: Boolean,
    state: OrreryDateFieldState,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    readOnly: Boolean,
    focused: Boolean,
    label: (@Composable () -> Unit)?,
    displayPattern: String,
    ownError: String?,
    rangeError: String?,
    showRangeError: Boolean,
    showHint: Boolean,
    trailingIcon: (@Composable () -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    colors: TextFieldColors,
    shape: Shape,
    strings: DateRangeFieldStrings,
) {
    val date = state.value
    val announced =
        remember(date, Locale.current) { date?.let { PlatformDateFormat.formatDate(it, DateFormattingStyle.Full) } }
    MaskedTextField(
        outlined = outlined,
        rawDigits = state.rawDigits,
        onInput = { text ->
            onInput(text)
            state.rawDigits
        },
        validate = onSubmit,
        visualTransformation = remember(state.pattern) { DateMaskVisualTransformation(state.pattern) },
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        label = label,
        placeholder = { Text(displayPattern) },
        supportingText =
            if (showHint) {
                {
                    // A range error colors both ends, but the hint itself is not the error.
                    val color =
                        when {
                            rangeError == null -> Color.Unspecified
                            !enabled -> colors.disabledSupportingTextColor
                            focused -> colors.focusedSupportingTextColor
                            else -> colors.unfocusedSupportingTextColor
                        }
                    Text(strings.formatHint.formatTemplate(displayPattern), color = color)
                }
            } else {
                null
            },
        errorMessage = ownError ?: rangeError,
        showErrorMessage = ownError != null || showRangeError,
        stateDescription = announced,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = colors,
        shape = shape,
        submitOnly = true,
    )
}

/**
 * The date range field's built-in picker: confirming writes both dates to [state] and reports a
 * changed range to [onRangeChange]; confirming or dismissing calls [onClose]. Shared with
 * orrery-views, which owns the open flag itself.
 */
@OptIn(ExperimentalOrreryApi::class)
@Suppress("LongParameterList")
@InternalOrreryApi
@Composable
public fun DateRangeFieldPickerDialog(
    state: OrreryDateRangeFieldState,
    onClose: () -> Unit,
    onRangeChange: ((ClosedRange<LocalDate>?) -> Unit)?,
    strings: DateRangeFieldStrings,
    pickerStrings: DatePickerStrings,
    pickerPresets: List<DateRangePreset>,
    pickerDayColors: CalendarDayColors,
    pickerDayShapes: CalendarDayShapes,
    today: LocalDate,
) {
    val start = state.startDate
    val end = state.endDate
    val startYears = pickerYearRange(state.startState)
    val endYears = pickerYearRange(state.endState)
    val pickerState =
        rememberOrreryDateRangePickerState(
            initialStartDate = start,
            initialEndDate = end?.takeIf { start != null && it >= start },
            initialDisplayedMonth = (start ?: end ?: today).let { YearMonth(it.year, it.month) },
            yearRange = minOf(startYears.first, endYears.first)..maxOf(startYears.last, endYears.last),
            // Both ends have the same bounds and disabled dates.
            disabledDates =
                remember(state.minDate, state.maxDate, state.disabledDates) { pickerDisabled(state.startState) },
            disallowDisabledInRange = state.disallowDisabledInRange,
            minRangeDays = state.minRangeDays,
            maxRangeDays = state.maxRangeDays,
        )
    val pickedStart = pickerState.selectedStartDate
    val pickedEnd = pickerState.selectedEndDate
    OrreryDateRangePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(
                onClick = {
                    onClose()
                    state.reporting(onRangeChange) { state.setRange(pickedStart, pickedEnd) }
                },
                enabled = pickedStart != null && pickedEnd != null,
            ) { Text(strings.pickerConfirm) }
        },
        state = pickerState,
        colors = pickerDayColors,
        shapes = pickerDayShapes,
        today = today,
        strings = pickerStrings,
        presets = pickerPresets,
    )
}

/** Runs [change] and reports the new value to [onRangeChange] when it differs. */
@OptIn(ExperimentalOrreryApi::class)
private inline fun OrreryDateRangeFieldState.reporting(
    noinline onRangeChange: ((ClosedRange<LocalDate>?) -> Unit)?,
    change: () -> Unit,
) {
    val before = value
    change()
    if (value != before) onRangeChange?.invoke(value)
}

@OptIn(ExperimentalOrreryApi::class)
private fun OrreryDateFieldState.errorMessage(
    strings: DateRangeFieldStrings,
    displayPattern: String,
): String? =
    if (!isError) {
        null
    } else {
        when (validation) {
            is DateInputValidation.Incomplete -> strings.incompleteError.formatTemplate(displayPattern)
            is DateInputValidation.OutOfRange -> strings.outOfRangeError
            is DateInputValidation.Disabled -> strings.disabledDateError
            else -> strings.invalidDateError
        }
    }

/** The message for a rule the whole range breaks, or null when each end is judged by itself. */
@OptIn(ExperimentalOrreryApi::class)
private fun rangeErrorMessage(
    validation: DateRangeInputValidation,
    strings: DateRangeFieldStrings,
): String? =
    when (validation) {
        is DateRangeInputValidation.EndBeforeStart -> strings.endBeforeStartError
        is DateRangeInputValidation.RangeTooShort ->
            strings.rangeTooShortError.formatTemplate(validation.minRangeDays)
        is DateRangeInputValidation.RangeTooLong ->
            strings.rangeTooLongError.formatTemplate(validation.maxRangeDays)
        is DateRangeInputValidation.ContainsDisabled -> strings.containsDisabledError
        else -> null
    }
