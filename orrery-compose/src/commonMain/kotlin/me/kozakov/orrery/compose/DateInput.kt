package me.kozakov.orrery.compose

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates

/**
 * The date text field of the picker dialogs' input mode: masked entry in the locale's numeric
 * format on the orrery-core input engine, shared with [OrreryOutlinedDateField], with error
 * supporting text. [onValueChange] receives the date once it is complete, real, inside
 * [bounds] and not disabled, and null otherwise. An unfinished date becomes an error on Enter or
 * focus loss. [externalError] overlays cross-field validation from the range dialog. With
 * [requestInitialFocus] the field takes focus when it enters the composition, i.e. when a
 * dialog opens in or switches to input mode.
 */
@OptIn(ExperimentalOrreryApi::class)
@Composable
internal fun DateInputField(
    value: LocalDate?,
    onValueChange: (LocalDate?) -> Unit,
    label: String,
    bounds: ClosedRange<LocalDate>,
    isDisabled: (LocalDate) -> Boolean,
    strings: DatePickerStrings,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    externalError: String? = null,
    requestInitialFocus: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    if (requestInitialFocus) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }
    val disabled = remember(isDisabled) { DisabledDates { predicate(isDisabled) } }
    val state =
        rememberOrreryDateFieldState(
            initialDate = value,
            minDate = bounds.start,
            maxDate = bounds.endInclusive,
            disabledDates = disabled,
        )
    // Sync external writes (e.g. mode toggle after picking) without clobbering typing.
    LaunchedEffect(value) {
        if (value != state.value) state.setDate(value)
    }
    val displayPattern = remember(state.pattern) { state.pattern.displayPlaceholder(PlatformDateFormat::uppercase) }
    val ownError =
        if (!state.isError) {
            null
        } else {
            when (state.validation) {
                is DateInputValidation.OutOfRange -> strings.outOfRangeError
                is DateInputValidation.Disabled -> strings.disabledDateError
                else -> strings.invalidFormatError.formatTemplate(displayPattern)
            }
        }
    MaskedTextField(
        outlined = true,
        rawDigits = state.rawDigits,
        onInput = { text ->
            val before = state.value
            state.input(text)
            if (state.value != before) onValueChange(state.value)
            state.rawDigits
        },
        validate = { state.validate() },
        visualTransformation = remember(state.pattern) { DateMaskVisualTransformation(state.pattern) },
        modifier = modifier.focusRequester(focusRequester),
        enabled = true,
        readOnly = false,
        label = { Text(label) },
        placeholder = { Text(displayPattern) },
        // Keep the supporting-text slot reserved so validation errors do not shift the dialog.
        supportingText = {},
        errorMessage = ownError ?: externalError,
        stateDescription = null,
        trailingIcon = null,
        keyboardOptions = keyboardOptions.copy(keyboardType = KeyboardType.Number, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions.Default,
        colors = null,
        shape = null,
    )
}
