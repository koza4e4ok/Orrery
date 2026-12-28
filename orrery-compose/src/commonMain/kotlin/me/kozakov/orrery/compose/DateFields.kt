@file:Suppress("TooManyFunctions") // Four public field variants share one private implementation.
@file:OptIn(InternalOrreryApi::class) // The picker dialogs are shared with orrery-views.

package me.kozakov.orrery.compose

import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextDirection
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.MonthInputPattern
import me.kozakov.orrery.core.MonthInputValidation

/**
 * Shows a date field's digit buffer with [pattern]'s separators, e.g. `1612` as `16.12` and
 * `16122026` as `16.12.2026`, with a cursor mapping that skips the separators. It adds no
 * ghost placeholder characters (screen readers would read them out); show the pattern in the
 * text field's placeholder instead.
 *
 * Use it with a `BasicTextField` or a custom design-system field whose text is the digit
 * buffer, as [OrreryDateFieldState.rawDigits] is.
 */
@ExperimentalOrreryApi
public class DateMaskVisualTransformation(
    public val pattern: DateInputPattern,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        maskedText(
            text.text,
            pattern.maxDigits,
            pattern::formatDigits,
            pattern::digitToDisplayOffset,
            pattern::displayToDigitOffset,
        )

    override fun equals(other: Any?): Boolean = other is DateMaskVisualTransformation && pattern == other.pattern

    override fun hashCode(): Int = pattern.hashCode()
}

/** [DateMaskVisualTransformation] for a month field. */
@OptIn(ExperimentalOrreryApi::class)
internal class MonthMaskVisualTransformation(
    val pattern: MonthInputPattern,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        maskedText(
            text.text,
            pattern.maxDigits,
            pattern::formatDigits,
            pattern::digitToDisplayOffset,
            pattern::displayToDigitOffset,
        )

    override fun equals(other: Any?): Boolean = other is MonthMaskVisualTransformation && pattern == other.pattern

    override fun hashCode(): Int = pattern.hashCode()
}

private fun maskedText(
    raw: String,
    maxDigits: Int,
    format: (String) -> String,
    toDisplay: (Int, Int) -> Int,
    toDigits: (Int, Int) -> Int,
): TransformedText {
    // The core formatter reduces foreign text to its leading digits; map offsets over that buffer.
    val digits = raw.filter { it in '0'..'9' }.take(maxDigits)
    val shown = format(digits)
    val mapping =
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                toDisplay(digits.length, offset.coerceIn(0, digits.length)).coerceIn(0, shown.length)

            override fun transformedToOriginal(offset: Int): Int =
                toDigits(digits.length, offset.coerceIn(0, shown.length)).coerceIn(0, raw.length)
        }
    return TransformedText(AnnotatedString(shown), mapping)
}

/**
 * Strings for [OrreryOutlinedDateField] and [OrreryDateField]. [DateFieldDefaults.strings]
 * resolves them from the current locale's resources; callers can override any of them.
 *
 * @property label Field label ("Date").
 * @property openPickerDescription Content description of the calendar button ("Open date picker").
 * @property formatHint Supporting text while the field has no error; a template whose `%1$s`
 *   receives the pattern ("Format: %1$s").
 * @property incompleteError Error for an unfinished date after Enter or focus loss; a template
 *   whose `%s` receives the pattern ("Date must match %s").
 * @property invalidDateError Error for digits that name no real date, e.g. 02/31 ("Enter a valid date").
 * @property outOfRangeError Error for a date outside the field's minimum and maximum.
 * @property disabledDateError Error for a disabled date.
 * @property pickerConfirm Confirm button of the built-in picker dialog ("OK").
 * @property pickerDismiss Dismiss button of the built-in picker dialog ("Cancel").
 */
@ExperimentalOrreryApi
@Immutable
public class DateFieldStrings(
    public val label: String,
    public val openPickerDescription: String,
    public val formatHint: String,
    public val incompleteError: String,
    public val invalidDateError: String,
    public val outOfRangeError: String,
    public val disabledDateError: String,
    public val pickerConfirm: String,
    public val pickerDismiss: String,
)

/**
 * Strings for [OrreryOutlinedMonthField] and [OrreryMonthField]; see [DateFieldStrings].
 *
 * @property label Field label ("Month and year").
 * @property openPickerDescription Content description of the calendar button ("Open month picker").
 * @property formatHint Supporting text while the field has no error; a template receiving the pattern.
 * @property invalidMonthError Error for an unfinished month (after Enter or focus loss) or month 00 or 13.
 * @property outOfRangeError Error for a month outside the field's minimum and maximum.
 * @property pickerConfirm Confirm button of the built-in picker dialog ("OK").
 * @property pickerDismiss Dismiss button of the built-in picker dialog ("Cancel").
 */
@ExperimentalOrreryApi
@Immutable
public class MonthFieldStrings(
    public val label: String,
    public val openPickerDescription: String,
    public val formatHint: String,
    public val invalidMonthError: String,
    public val outOfRangeError: String,
    public val pickerConfirm: String,
    public val pickerDismiss: String,
)

/** Defaults for the date and month input fields. */
@ExperimentalOrreryApi
public object DateFieldDefaults {
    /** Years the built-in date picker spans when the field has no minimum or maximum. */
    public val PickerYearRange: IntRange = 1900..2100

    /**
     * Keyboard options for a date or month field: a numeric keyboard, no autocorrect and
     * [imeAction] (Done by default; the field validates on any IME action).
     */
    public fun keyboardOptions(imeAction: ImeAction = ImeAction.Done): KeyboardOptions =
        KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction, autoCorrectEnabled = false)

    /** Builds [DateFieldStrings] from the current locale's resources; override any of them. */
    @Composable
    @ReadOnlyComposable
    public fun strings(
        label: String = orreryString(OrreryString.DatePickerInputLabel),
        openPickerDescription: String = orreryString(OrreryString.DateInputOpenPicker),
        formatHint: String = orreryString(OrreryString.DateInputFormatHint),
        incompleteError: String = orreryString(OrreryString.DatePickerInvalidFormatError),
        invalidDateError: String = orreryString(OrreryString.DateInputInvalidDateError),
        outOfRangeError: String = orreryString(OrreryString.DatePickerOutOfRangeError),
        disabledDateError: String = orreryString(OrreryString.DatePickerDisabledDateError),
        pickerConfirm: String = orreryString(OrreryString.InputPickerConfirm),
        pickerDismiss: String = orreryString(OrreryString.InputPickerCancel),
    ): DateFieldStrings =
        DateFieldStrings(
            label = label,
            openPickerDescription = openPickerDescription,
            formatHint = formatHint,
            incompleteError = incompleteError,
            invalidDateError = invalidDateError,
            outOfRangeError = outOfRangeError,
            disabledDateError = disabledDateError,
            pickerConfirm = pickerConfirm,
            pickerDismiss = pickerDismiss,
        )

    /** Builds [MonthFieldStrings] from the current locale's resources; override any of them. */
    @Composable
    @ReadOnlyComposable
    public fun monthStrings(
        label: String = orreryString(OrreryString.MonthInputLabel),
        openPickerDescription: String = orreryString(OrreryString.MonthInputOpenPicker),
        formatHint: String = orreryString(OrreryString.DateInputFormatHint),
        invalidMonthError: String = orreryString(OrreryString.MonthInputInvalidError),
        outOfRangeError: String = orreryString(OrreryString.MonthInputOutOfRangeError),
        pickerConfirm: String = orreryString(OrreryString.InputPickerConfirm),
        pickerDismiss: String = orreryString(OrreryString.InputPickerCancel),
    ): MonthFieldStrings =
        MonthFieldStrings(
            label = label,
            openPickerDescription = openPickerDescription,
            formatHint = formatHint,
            invalidMonthError = invalidMonthError,
            outOfRangeError = outOfRangeError,
            pickerConfirm = pickerConfirm,
            pickerDismiss = pickerDismiss,
        )

    /** Builds [DateRangeFieldStrings] from the current locale's resources; override any of them. */
    @Composable
    @ReadOnlyComposable
    public fun rangeStrings(
        startLabel: String = orreryString(OrreryString.DatePickerRangeStartInputLabel),
        endLabel: String = orreryString(OrreryString.DatePickerRangeEndInputLabel),
        openPickerDescription: String = orreryString(OrreryString.DateRangeInputOpenPicker),
        formatHint: String = orreryString(OrreryString.DateInputFormatHint),
        incompleteError: String = orreryString(OrreryString.DatePickerInvalidFormatError),
        invalidDateError: String = orreryString(OrreryString.DateInputInvalidDateError),
        outOfRangeError: String = orreryString(OrreryString.DatePickerOutOfRangeError),
        disabledDateError: String = orreryString(OrreryString.DatePickerDisabledDateError),
        missingStartError: String = orreryString(OrreryString.DateRangeInputMissingStartError),
        missingEndError: String = orreryString(OrreryString.DateRangeInputMissingEndError),
        endBeforeStartError: String = orreryString(OrreryString.DateRangeInputEndBeforeStartError),
        rangeTooShortError: String = orreryString(OrreryString.DateRangeInputTooShortError),
        rangeTooLongError: String = orreryString(OrreryString.DateRangeInputTooLongError),
        containsDisabledError: String = orreryString(OrreryString.DateRangeInputContainsDisabledError),
        pickerConfirm: String = orreryString(OrreryString.InputPickerConfirm),
    ): DateRangeFieldStrings =
        DateRangeFieldStrings(
            startLabel = startLabel,
            endLabel = endLabel,
            openPickerDescription = openPickerDescription,
            formatHint = formatHint,
            incompleteError = incompleteError,
            invalidDateError = invalidDateError,
            outOfRangeError = outOfRangeError,
            disabledDateError = disabledDateError,
            missingStartError = missingStartError,
            missingEndError = missingEndError,
            endBeforeStartError = endBeforeStartError,
            rangeTooShortError = rangeTooShortError,
            rangeTooLongError = rangeTooLongError,
            containsDisabledError = containsDisabledError,
            pickerConfirm = pickerConfirm,
        )
}

/** Marks a slot left at its default, which the field fills from its strings and state. */
internal val DefaultFieldSlot: @Composable () -> Unit = {}

/**
 * A Material 3 outlined text field for a date in the locale's numeric format, e.g. `MM/DD/YYYY`
 * or `DD.MM.YYYY`. Only digits are typed; separators appear by themselves, a pasted ISO date
 * (`2026-12-16`) is reordered to the field's format, and the date is checked against
 * [OrreryDateFieldState]'s bounds and disabled dates. An unfinished date becomes an error on
 * Enter (any IME action) or when the field loses focus.
 *
 * The trailing calendar button opens [OrreryDatePickerDialog]; pass [onPickerClick] to show
 * your own picker instead, or [showPickerButton] false to hide it.
 *
 * @param onDateChange Called with the new [OrreryDateFieldState.value] whenever typing or the
 *   picker changes it.
 * @param externalError Error from outside the field, e.g. form validation; the field's own error wins.
 * @param supportingText Shown when there is no error; defaults to the format hint.
 */
@ExperimentalOrreryApi
@Composable
public fun OrreryOutlinedDateField(
    state: OrreryDateFieldState,
    modifier: Modifier = Modifier,
    onDateChange: ((LocalDate?) -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = DefaultFieldSlot,
    placeholder: (@Composable () -> Unit)? = DefaultFieldSlot,
    supportingText: (@Composable () -> Unit)? = DefaultFieldSlot,
    externalError: String? = null,
    showPickerButton: Boolean = true,
    onPickerClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = DateFieldDefaults.keyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    shape: Shape = OutlinedTextFieldDefaults.shape,
    strings: DateFieldStrings = DateFieldDefaults.strings(),
    pickerStrings: DatePickerStrings = DatePickerDefaults.strings(),
    pickerDayColors: CalendarDayColors = CalendarDefaults.dayColors(),
    pickerDayShapes: CalendarDayShapes = CalendarDefaults.dayShapes(),
    today: LocalDate = currentDate(),
) {
    DateFieldImpl(
        outlined = true,
        state,
        modifier,
        onDateChange,
        enabled,
        readOnly,
        label,
        placeholder,
        supportingText,
        externalError,
        showPickerButton,
        onPickerClick,
        keyboardOptions,
        keyboardActions,
        colors,
        shape,
        strings,
        pickerStrings,
        pickerDayColors,
        pickerDayShapes,
        today,
    )
}

/** The filled ([TextField]) variant of [OrreryOutlinedDateField]; the parameters are the same. */
@ExperimentalOrreryApi
@Composable
public fun OrreryDateField(
    state: OrreryDateFieldState,
    modifier: Modifier = Modifier,
    onDateChange: ((LocalDate?) -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = DefaultFieldSlot,
    placeholder: (@Composable () -> Unit)? = DefaultFieldSlot,
    supportingText: (@Composable () -> Unit)? = DefaultFieldSlot,
    externalError: String? = null,
    showPickerButton: Boolean = true,
    onPickerClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = DateFieldDefaults.keyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = TextFieldDefaults.colors(),
    shape: Shape = TextFieldDefaults.shape,
    strings: DateFieldStrings = DateFieldDefaults.strings(),
    pickerStrings: DatePickerStrings = DatePickerDefaults.strings(),
    pickerDayColors: CalendarDayColors = CalendarDefaults.dayColors(),
    pickerDayShapes: CalendarDayShapes = CalendarDefaults.dayShapes(),
    today: LocalDate = currentDate(),
) {
    DateFieldImpl(
        outlined = false,
        state,
        modifier,
        onDateChange,
        enabled,
        readOnly,
        label,
        placeholder,
        supportingText,
        externalError,
        showPickerButton,
        onPickerClick,
        keyboardOptions,
        keyboardActions,
        colors,
        shape,
        strings,
        pickerStrings,
        pickerDayColors,
        pickerDayShapes,
        today,
    )
}

/**
 * A Material 3 outlined text field for a month and year in the locale's numeric order, e.g.
 * `MM/YYYY` or `YYYY/MM` (pass [MonthInputPattern.MmYy] to [rememberOrreryMonthFieldState] for
 * a card expiry date). It behaves like [OrreryOutlinedDateField]; the calendar button opens
 * [OrreryMonthPickerDialog].
 */
@ExperimentalOrreryApi
@Composable
public fun OrreryOutlinedMonthField(
    state: OrreryMonthFieldState,
    modifier: Modifier = Modifier,
    onMonthChange: ((YearMonth?) -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = DefaultFieldSlot,
    placeholder: (@Composable () -> Unit)? = DefaultFieldSlot,
    supportingText: (@Composable () -> Unit)? = DefaultFieldSlot,
    externalError: String? = null,
    showPickerButton: Boolean = true,
    onPickerClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = DateFieldDefaults.keyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    shape: Shape = OutlinedTextFieldDefaults.shape,
    strings: MonthFieldStrings = DateFieldDefaults.monthStrings(),
    pickerStrings: MonthPickerStrings = DatePickerDefaults.monthPickerStrings(),
    today: LocalDate = currentDate(),
) {
    MonthFieldImpl(
        outlined = true,
        state,
        modifier,
        onMonthChange,
        enabled,
        readOnly,
        label,
        placeholder,
        supportingText,
        externalError,
        showPickerButton,
        onPickerClick,
        keyboardOptions,
        keyboardActions,
        colors,
        shape,
        strings,
        pickerStrings,
        today,
    )
}

/** The filled ([TextField]) variant of [OrreryOutlinedMonthField]; the parameters are the same. */
@ExperimentalOrreryApi
@Composable
public fun OrreryMonthField(
    state: OrreryMonthFieldState,
    modifier: Modifier = Modifier,
    onMonthChange: ((YearMonth?) -> Unit)? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = DefaultFieldSlot,
    placeholder: (@Composable () -> Unit)? = DefaultFieldSlot,
    supportingText: (@Composable () -> Unit)? = DefaultFieldSlot,
    externalError: String? = null,
    showPickerButton: Boolean = true,
    onPickerClick: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = DateFieldDefaults.keyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: TextFieldColors = TextFieldDefaults.colors(),
    shape: Shape = TextFieldDefaults.shape,
    strings: MonthFieldStrings = DateFieldDefaults.monthStrings(),
    pickerStrings: MonthPickerStrings = DatePickerDefaults.monthPickerStrings(),
    today: LocalDate = currentDate(),
) {
    MonthFieldImpl(
        outlined = false,
        state,
        modifier,
        onMonthChange,
        enabled,
        readOnly,
        label,
        placeholder,
        supportingText,
        externalError,
        showPickerButton,
        onPickerClick,
        keyboardOptions,
        keyboardActions,
        colors,
        shape,
        strings,
        pickerStrings,
        today,
    )
}

@OptIn(ExperimentalOrreryApi::class)
@Suppress("LongParameterList", "LongMethod")
@Composable
private fun DateFieldImpl(
    outlined: Boolean,
    state: OrreryDateFieldState,
    modifier: Modifier,
    onDateChange: ((LocalDate?) -> Unit)?,
    enabled: Boolean,
    readOnly: Boolean,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    supportingText: (@Composable () -> Unit)?,
    externalError: String?,
    showPickerButton: Boolean,
    onPickerClick: (() -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    colors: TextFieldColors,
    shape: Shape,
    strings: DateFieldStrings,
    pickerStrings: DatePickerStrings,
    pickerDayColors: CalendarDayColors,
    pickerDayShapes: CalendarDayShapes,
    today: LocalDate,
) {
    val pattern = state.pattern
    val displayPattern = remember(pattern) { pattern.displayPlaceholder(PlatformDateFormat::uppercase) }
    val validation = state.validation
    val ownError = if (state.isError) dateErrorMessage(validation, strings, displayPattern) else null
    val shownError = ownError ?: externalError
    val valid = (validation as? DateInputValidation.Valid)?.date
    val announced =
        remember(valid, Locale.current) { valid?.let { PlatformDateFormat.formatDate(it, DateFormattingStyle.Full) } }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    MaskedTextField(
        outlined = outlined,
        rawDigits = state.rawDigits,
        onInput = { text ->
            val before = state.value
            state.input(text)
            if (state.value != before) onDateChange?.invoke(state.value)
            state.rawDigits
        },
        validate = { state.validate() },
        visualTransformation = remember(pattern) { DateMaskVisualTransformation(pattern) },
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        label = resolveSlot(label) { Text(strings.label) },
        placeholder = resolveSlot(placeholder) { Text(displayPattern) },
        supportingText = resolveSlot(supportingText) { Text(strings.formatHint.formatTemplate(displayPattern)) },
        errorMessage = shownError,
        stateDescription = announced,
        trailingIcon =
            if (showPickerButton) {
                {
                    PickerButton(strings.openPickerDescription, enabled && !readOnly) {
                        if (onPickerClick != null) onPickerClick() else pickerOpen = true
                    }
                }
            } else {
                null
            },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = colors,
        shape = shape,
    )
    if (pickerOpen) {
        DateFieldPickerDialog(
            state = state,
            onClose = { pickerOpen = false },
            onDateChange = onDateChange,
            strings = strings,
            pickerStrings = pickerStrings,
            pickerDayColors = pickerDayColors,
            pickerDayShapes = pickerDayShapes,
            today = today,
        )
    }
}

@OptIn(ExperimentalOrreryApi::class)
@Suppress("LongParameterList", "LongMethod")
@Composable
private fun MonthFieldImpl(
    outlined: Boolean,
    state: OrreryMonthFieldState,
    modifier: Modifier,
    onMonthChange: ((YearMonth?) -> Unit)?,
    enabled: Boolean,
    readOnly: Boolean,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    supportingText: (@Composable () -> Unit)?,
    externalError: String?,
    showPickerButton: Boolean,
    onPickerClick: (() -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    colors: TextFieldColors,
    shape: Shape,
    strings: MonthFieldStrings,
    pickerStrings: MonthPickerStrings,
    today: LocalDate,
) {
    val pattern = state.pattern
    val displayPattern = remember(pattern) { pattern.displayPlaceholder(PlatformDateFormat::uppercase) }
    val validation = state.validation
    val ownError =
        when {
            !state.isError -> null
            validation is MonthInputValidation.OutOfRange -> strings.outOfRangeError
            else -> strings.invalidMonthError
        }
    val shownError = ownError ?: externalError
    val valid = (validation as? MonthInputValidation.Valid)?.month
    val announced = remember(valid, Locale.current) { valid?.let { PlatformDateFormat.yearMonthTitle(it) } }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    MaskedTextField(
        outlined = outlined,
        rawDigits = state.rawDigits,
        onInput = { text ->
            val before = state.value
            state.input(text)
            if (state.value != before) onMonthChange?.invoke(state.value)
            state.rawDigits
        },
        validate = { state.validate() },
        visualTransformation = remember(pattern) { MonthMaskVisualTransformation(pattern) },
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        label = resolveSlot(label) { Text(strings.label) },
        placeholder = resolveSlot(placeholder) { Text(displayPattern) },
        supportingText = resolveSlot(supportingText) { Text(strings.formatHint.formatTemplate(displayPattern)) },
        errorMessage = shownError,
        stateDescription = announced,
        trailingIcon =
            if (showPickerButton) {
                {
                    PickerButton(strings.openPickerDescription, enabled && !readOnly) {
                        if (onPickerClick != null) onPickerClick() else pickerOpen = true
                    }
                }
            } else {
                null
            },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = colors,
        shape = shape,
    )
    if (pickerOpen) {
        MonthFieldPickerDialog(
            state = state,
            onClose = { pickerOpen = false },
            onMonthChange = onMonthChange,
            strings = strings,
            pickerStrings = pickerStrings,
            today = today,
        )
    }
}

/**
 * The date field's built-in picker: confirming sets [state] to the picked date and reports a
 * changed value to [onDateChange]; confirming or dismissing calls [onClose]. Shared with
 * orrery-views, which owns the open flag itself.
 */
@OptIn(ExperimentalOrreryApi::class)
@Suppress("LongParameterList")
@InternalOrreryApi
@Composable
public fun DateFieldPickerDialog(
    state: OrreryDateFieldState,
    onClose: () -> Unit,
    onDateChange: ((LocalDate?) -> Unit)?,
    strings: DateFieldStrings,
    pickerStrings: DatePickerStrings,
    pickerDayColors: CalendarDayColors,
    pickerDayShapes: CalendarDayShapes,
    today: LocalDate,
) {
    val pickerState =
        rememberOrreryDatePickerState(
            initialDate = state.value,
            initialDisplayedMonth = (state.value ?: today).let { YearMonth(it.year, it.month) },
            yearRange = pickerYearRange(state),
            disabledDates = remember(state.minDate, state.maxDate, state.disabledDates) { pickerDisabled(state) },
        )
    OrreryDatePickerDialog(
        onDismissRequest = { onClose() },
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = pickerState.selectedDate
                    onClose()
                    if (picked != null) {
                        val before = state.value
                        state.setDate(picked)
                        if (state.value != before) onDateChange?.invoke(state.value)
                    }
                },
                enabled = pickerState.selectedDate != null,
            ) { Text(strings.pickerConfirm) }
        },
        state = pickerState,
        dismissButton = { TextButton(onClick = { onClose() }) { Text(strings.pickerDismiss) } },
        colors = pickerDayColors,
        shapes = pickerDayShapes,
        today = today,
        strings = pickerStrings,
    )
}

/** The month field's built-in picker, like [DateFieldPickerDialog]. */
@OptIn(ExperimentalOrreryApi::class)
@InternalOrreryApi
@Composable
public fun MonthFieldPickerDialog(
    state: OrreryMonthFieldState,
    onClose: () -> Unit,
    onMonthChange: ((YearMonth?) -> Unit)?,
    strings: MonthFieldStrings,
    pickerStrings: MonthPickerStrings,
    today: LocalDate,
) {
    val range = monthPickerRange(state)
    val pickerState =
        rememberOrreryMonthPickerState(
            initialSelectedMonth = state.value?.takeIf { it in range },
            range = range,
        )
    OrreryMonthPickerDialog(
        onDismissRequest = { onClose() },
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = pickerState.selectedMonth
                    onClose()
                    if (picked != null) {
                        val before = state.value
                        state.setMonth(picked)
                        if (state.value != before) onMonthChange?.invoke(state.value)
                    }
                },
                enabled = pickerState.selectedMonth != null,
            ) { Text(strings.pickerConfirm) }
        },
        state = pickerState,
        dismissButton = { TextButton(onClick = { onClose() }) { Text(strings.pickerDismiss) } },
        today = today,
        strings = pickerStrings,
    )
}

@OptIn(ExperimentalOrreryApi::class)
internal fun dateErrorMessage(
    validation: DateInputValidation,
    strings: DateFieldStrings,
    displayPattern: String,
): String? =
    when (validation) {
        is DateInputValidation.Incomplete -> strings.incompleteError.formatTemplate(displayPattern)
        DateInputValidation.InvalidDate -> strings.invalidDateError
        is DateInputValidation.OutOfRange -> strings.outOfRangeError
        is DateInputValidation.Disabled -> strings.disabledDateError
        else -> null
    }

@OptIn(ExperimentalOrreryApi::class)
internal fun pickerYearRange(state: OrreryDateFieldState): IntRange {
    val default = DateFieldDefaults.PickerYearRange
    var first = state.minDate?.year ?: minOf(default.first, state.maxDate?.year ?: default.first)
    var last = state.maxDate?.year ?: maxOf(default.last, state.minDate?.year ?: default.last)
    state.value?.let {
        first = minOf(first, it.year)
        last = maxOf(last, it.year)
    }
    return first..maxOf(first, last)
}

@OptIn(ExperimentalOrreryApi::class)
internal fun pickerDisabled(state: OrreryDateFieldState): DisabledDates {
    val min = state.minDate
    val max = state.maxDate
    val disabled = state.disabledDates
    if (min == null && max == null) return disabled
    return DisabledDates {
        min?.let { before(it) }
        max?.let { after(it) }
        predicate { it in disabled }
    }
}

@OptIn(ExperimentalOrreryApi::class)
private fun monthPickerRange(state: OrreryMonthFieldState): ClosedRange<YearMonth> {
    val default = DateFieldDefaults.PickerYearRange
    val min = state.minMonth ?: YearMonth(minOf(default.first, state.maxMonth?.year ?: default.first), 1)
    val max = state.maxMonth ?: YearMonth(maxOf(default.last, state.minMonth?.year ?: default.last), 12)
    return min..maxOf(min, max)
}

internal fun resolveSlot(
    slot: (@Composable () -> Unit)?,
    default: @Composable () -> Unit,
): (@Composable () -> Unit)? = if (slot === DefaultFieldSlot) default else slot

@Composable
internal fun PickerButton(
    description: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // IconButton gives the 48 dp touch target and Role.Button.
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        CalendarGlyph(contentDescription = description)
    }
}

/**
 * The text field shared by the date and month fields and the picker dialogs' input mode: its
 * text is the digit buffer, shown through [visualTransformation]; [onInput] gets every edit.
 * With [showErrorMessage] false an [errorMessage] is only reported to screen readers, and the
 * caller shows it elsewhere.
 *
 * [validate] runs on focus loss, Enter and any IME action. With [submitOnly] it runs only on a
 * submit (an IME action, or Enter pressed in this field), once each, and the caller handles focus loss.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
internal fun MaskedTextField(
    outlined: Boolean,
    rawDigits: String,
    onInput: (String) -> String,
    validate: () -> Unit,
    visualTransformation: VisualTransformation,
    modifier: Modifier,
    enabled: Boolean,
    readOnly: Boolean,
    label: (@Composable () -> Unit)?,
    placeholder: (@Composable () -> Unit)?,
    supportingText: (@Composable () -> Unit)?,
    errorMessage: String?,
    stateDescription: String?,
    trailingIcon: (@Composable () -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    colors: TextFieldColors?,
    shape: Shape?,
    showErrorMessage: Boolean = true,
    submitOnly: Boolean = false,
) {
    var editing by remember { mutableStateOf(TextFieldValue(rawDigits, TextRange(rawDigits.length))) }
    // A write from outside (setDate, the picker, a locale change) puts the cursor at the end.
    val value =
        if (editing.text == rawDigits) editing else TextFieldValue(rawDigits, TextRange(rawDigits.length))
    var focused by remember { mutableStateOf(false) }
    val onValueChange: (TextFieldValue) -> Unit = { new ->
        val digits = onInput(new.text)
        editing =
            if (digits == new.text) {
                new
            } else {
                // Rejected characters (letters, typed separators) or a reordered ISO paste:
                // keep the cursor after the digits that preceded it.
                val cursor =
                    new.text
                        .take(new.selection.end)
                        .count { it.isDigit() }
                        .coerceAtMost(digits.length)
                TextFieldValue(digits, TextRange(cursor))
            }
    }
    // Enter runs the IME action when pressed, except in a read-only field, and that may move focus:
    // its release then arrives here a second time, or in another field that nobody submitted.
    var enterPending by remember { mutableStateOf(false) }
    val actions =
        remember(keyboardActions, validate) {
            keyboardActions.validating {
                enterPending = false
                validate()
            }
        }
    val textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)
    val supporting: (@Composable () -> Unit)? =
        if (errorMessage != null && showErrorMessage) ({ Text(errorMessage) }) else supportingText
    val fieldModifier =
        modifier
            .onFocusChanged {
                if (focused && !it.isFocused) {
                    enterPending = false
                    if (!submitOnly) validate()
                }
                focused = it.isFocused
            }.onPreviewKeyEvent {
                if (it.key == Key.Enter || it.key == Key.NumPadEnter) {
                    if (it.type == KeyEventType.KeyDown) {
                        // Enter on the trailing button passes through here too.
                        enterPending = focused
                    } else if (it.type == KeyEventType.KeyUp) {
                        if (enterPending || !submitOnly) validate()
                        enterPending = false
                    }
                }
                false
            }.semantics {
                stateDescription?.let { this.stateDescription = it }
                // The field reports the message itself, not only Material's generic "Invalid input".
                errorMessage?.let { error(it) }
            }
    if (outlined) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            label = label,
            placeholder = placeholder,
            trailingIcon = trailingIcon,
            supportingText = supporting,
            isError = errorMessage != null,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = actions,
            singleLine = true,
            shape = shape ?: OutlinedTextFieldDefaults.shape,
            colors = colors ?: OutlinedTextFieldDefaults.colors(),
        )
    } else {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            label = label,
            placeholder = placeholder,
            trailingIcon = trailingIcon,
            supportingText = supporting,
            isError = errorMessage != null,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = actions,
            singleLine = true,
            shape = shape ?: TextFieldDefaults.shape,
            colors = colors ?: TextFieldDefaults.colors(),
        )
    }
}

internal fun KeyboardActions.validating(validate: () -> Unit): KeyboardActions {
    val actions = this

    fun wrap(
        action: (KeyboardActionScope.() -> Unit)?,
        ime: ImeAction,
    ): KeyboardActionScope.() -> Unit =
        {
            validate()
            if (action != null) action() else defaultKeyboardAction(ime)
        }
    return KeyboardActions(
        onDone = wrap(actions.onDone, ImeAction.Done),
        onGo = wrap(actions.onGo, ImeAction.Go),
        onNext = wrap(actions.onNext, ImeAction.Next),
        onPrevious = wrap(actions.onPrevious, ImeAction.Previous),
        onSearch = wrap(actions.onSearch, ImeAction.Search),
        onSend = wrap(actions.onSend, ImeAction.Send),
    )
}
