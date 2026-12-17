@file:OptIn(InternalOrreryApi::class)

package me.kozakov.orrery.views

import android.content.Context
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.util.Log
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.compose.CalendarDefaults
import me.kozakov.orrery.compose.DateFieldDefaults
import me.kozakov.orrery.compose.DateFieldPickerDialog
import me.kozakov.orrery.compose.DatePickerDefaults
import me.kozakov.orrery.compose.OrreryDateField
import me.kozakov.orrery.compose.OrreryDateFieldState
import me.kozakov.orrery.compose.OrreryOutlinedDateField
import me.kozakov.orrery.compose.currentDate
import me.kozakov.orrery.compose.internal.newOrreryDateFieldState
import me.kozakov.orrery.compose.internal.updateOrreryDateFieldBounds
import me.kozakov.orrery.compose.internal.updateOrreryDateFieldPattern
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates

/**
 * A masked date text field for View-based (XML) layouts: the Orrery Compose date field
 * (`OrreryOutlinedDateField` or `OrreryDateField`) wrapped in an [AbstractComposeView], so it
 * needs no Compose code in the host app. The user types digits only; the separators of the
 * [pattern] (by default the locale's numeric date format) are inserted as they type, and a
 * calendar button opens Orrery's date picker dialog.
 *
 * Configure it with the `orrery*` XML attributes (see each property) or from code. Dates in XML
 * are strict ISO `yyyy-MM-dd`; a malformed value or pattern fails inflation with an
 * [IllegalArgumentException] naming the attribute.
 *
 * [date] is the entered date when the input is a complete, real date inside [minDate]..[maxDate]
 * that is not in [disabledDates], and null otherwise; [validation] tells why. Every change of
 * [date] (typing, the picker, setters) goes to [onDateChangedListener]. Give the view an
 * `android:id` to keep the typed digits and an open picker across configuration changes.
 *
 * Dates are kotlinx-datetime [LocalDate]s; every date setter also has a `(year, month,
 * dayOfMonth)` overload with a 1-based month for Java callers. Colors follow the context's theme
 * exactly as in [OrreryCalendarView].
 *
 * All members must be called on the main thread.
 */
@ExperimentalOrreryApi
@Suppress("TooManyFunctions")
public class OrreryDateInputView
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0,
    ) : AbstractComposeView(context, attrs, defStyleAttr) {
        /** Receives every change of [date]. */
        @ExperimentalOrreryApi
        public fun interface OnDateChangedListener {
            /** Called on the main thread after [view]'s date became [date] (null: no valid date). */
            public fun onDateChanged(
                view: OrreryDateInputView,
                date: LocalDate?,
            )
        }

        /** Replaces the built-in picker dialog when the calendar button is tapped. */
        @ExperimentalOrreryApi
        public fun interface OnPickerClickListener {
            /** Called on the main thread instead of opening the built-in picker of [view]. */
            public fun onPickerClick(view: OrreryDateInputView)
        }

        /** Receives the keyboard's action key ([imeAction]). */
        @ExperimentalOrreryApi
        public fun interface OnImeActionListener {
            /** Called on the main thread after [view] validated its input on the action key. */
            public fun onImeAction(view: OrreryDateInputView)
        }

        private val xml = readInputViewAttrs(context, attrs, defStyleAttr, DateInputStyleable, VIEW_NAME)
        private var patternText: String? = xml.pattern
        private val fieldState: OrreryDateFieldState =
            newOrreryDateFieldState(xmlAttribute(VIEW_NAME) { xml.pattern?.let { parsePattern(it, "orreryPattern") } })
        private var labelValue: String? by mutableStateOf(xml.label)
        private var externalErrorValue: String? by mutableStateOf(null)
        private var showPickerButtonValue: Boolean by mutableStateOf(xml.showPickerButton)
        private var fieldStyleValue: OrreryFieldStyle by mutableStateOf(xml.fieldStyle)
        private var inputEnabledValue: Boolean by mutableStateOf(xml.inputEnabled)
        private var imeActionValue: OrreryImeAction by mutableStateOf(xml.imeAction)
        private var pickerOpen: Boolean by mutableStateOf(false)
        private var reportedDate: LocalDate? = null
        private var warnedMissingId = false

        /** Receives every change of [date]; null for none. */
        public var onDateChangedListener: OnDateChangedListener? = null

        /** Replaces the built-in picker dialog when set; null opens the built-in one. */
        public var onPickerClickListener: OnPickerClickListener? = null

        /** Receives the keyboard action key; null keeps its default (close the keyboard, move focus). */
        public var onImeActionListener: OnImeActionListener? = null

        init {
            xmlAttribute(VIEW_NAME) {
                setDateRange(
                    xml.min?.let { parseIsoDate(it, "orreryMinDate") },
                    xml.max?.let { parseIsoDate(it, "orreryMaxDate") },
                )
            }
        }

        /**
         * The entered date, or null while the input is empty, incomplete or invalid. Setting it
         * shows the date in the [pattern] (null clears the field); a date the bounds or
         * [disabledDates] reject is shown with its error and reads back as null.
         */
        public var date: LocalDate?
            get() = fieldState.value
            set(value) {
                fieldState.setDate(value)
                reportChange()
            }

        /** Sets [date] to [year]-[month]-[dayOfMonth] (month 1..12). */
        public fun setDate(
            year: Int,
            month: Int,
            dayOfMonth: Int,
        ) {
            date = LocalDate(year, month, dayOfMonth)
        }

        /** The current input checked against the pattern, the bounds and the disabled dates. */
        public val validation: DateInputValidation
            get() = fieldState.validation

        /**
         * Earliest accepted date (inclusive), or null for no limit; XML `orreryMinDate`.
         *
         * @throws IllegalArgumentException if it is after [maxDate]; use [setDateRange] to move both.
         */
        public var minDate: LocalDate?
            get() = fieldState.minDate
            set(value) = setDateRange(value, maxDate)

        /**
         * Latest accepted date (inclusive), or null for no limit; XML `orreryMaxDate`.
         *
         * @throws IllegalArgumentException if it is before [minDate]; use [setDateRange] to move both.
         */
        public var maxDate: LocalDate?
            get() = fieldState.maxDate
            set(value) = setDateRange(minDate, value)

        /**
         * Sets [minDate] and [maxDate] together (either may be null for no limit).
         *
         * @throws IllegalArgumentException if [min] is after [max].
         */
        public fun setDateRange(
            min: LocalDate?,
            max: LocalDate?,
        ) {
            require(min == null || max == null || min <= max) { "minDate $min must not be after maxDate $max" }
            updateOrreryDateFieldBounds(fieldState, min, max, fieldState.disabledDates)
            reportChange()
        }

        /** Sets [minDate] to [year]-[month]-[dayOfMonth] (month 1..12). */
        public fun setMinDate(
            year: Int,
            month: Int,
            dayOfMonth: Int,
        ) {
            minDate = LocalDate(year, month, dayOfMonth)
        }

        /** Sets [maxDate] to [year]-[month]-[dayOfMonth] (month 1..12). */
        public fun setMaxDate(
            year: Int,
            month: Int,
            dayOfMonth: Int,
        ) {
            maxDate = LocalDate(year, month, dayOfMonth)
        }

        /** Dates the field rejects even inside [minDate]..[maxDate]; the picker greys them out. */
        public var disabledDates: DisabledDates
            get() = fieldState.disabledDates
            set(value) {
                updateOrreryDateFieldBounds(fieldState, minDate, maxDate, value)
                reportChange()
            }

        /**
         * The input pattern, java.time style (e.g. `dd.MM.yyyy`), or null for the locale's numeric
         * date format; XML `orreryPattern`. A complete date is kept in the new pattern; a partial
         * input is kept only when the field order is unchanged.
         *
         * @throws IllegalArgumentException if the pattern is invalid (see `DateInputPattern.parse`).
         */
        public var pattern: String?
            get() = patternText
            set(value) {
                val parsed = value?.let { parsePattern(it, "pattern") }
                patternText = value
                updateOrreryDateFieldPattern(fieldState, parsed)
                reportChange()
            }

        /** The field label, or null for the localized default ("Date"); XML `orreryLabel`. */
        public var label: String?
            get() = labelValue
            set(value) {
                labelValue = value
            }

        /**
         * An error of the app's own (e.g. a server-side check), shown and announced as the field's
         * error while non-null; it does not change [date].
         */
        public var externalError: String?
            get() = externalErrorValue
            set(value) {
                externalErrorValue = value
            }

        /** Whether the calendar button that opens the picker is shown; XML `orreryShowPickerButton`. */
        public var showPickerButton: Boolean
            get() = showPickerButtonValue
            set(value) {
                showPickerButtonValue = value
            }

        /** Outlined or filled text field; XML `orreryFieldStyle`. */
        public var fieldStyle: OrreryFieldStyle
            get() = fieldStyleValue
            set(value) {
                fieldStyleValue = value
            }

        /** Whether the user can edit the field and open the picker; XML `orreryInputEnabled`. */
        public var inputEnabled: Boolean
            get() = inputEnabledValue
            set(value) {
                inputEnabledValue = value
            }

        /** The keyboard's action key; XML `orreryImeAction`. */
        public var imeAction: OrreryImeAction
            get() = imeActionValue
            set(value) {
                imeActionValue = value
            }

        /** Whether the built-in picker dialog is open. */
        public val isPickerOpen: Boolean
            get() = pickerOpen

        /** Shows an incomplete input as an error, as Enter does, and returns whether [date] is non-null. */
        public fun validate(): Boolean = fieldState.validate()

        /** Empties the field. */
        public fun clear() {
            fieldState.clear()
            reportChange()
        }

        /** Opens the built-in picker dialog (also when [onPickerClickListener] is set). */
        public fun openPicker() {
            pickerOpen = true
        }

        /** Closes the built-in picker dialog without changing [date]. */
        public fun dismissPicker() {
            pickerOpen = false
        }

        /** Renders the field; called by [AbstractComposeView], not by apps. */
        @Composable
        override fun Content() {
            val configuration = LocalConfiguration.current
            val colorScheme = remember(configuration) { themeColorScheme(context) }
            // A locale change re-resolves the default pattern, as rememberOrreryDateFieldState does.
            LaunchedEffect(configuration) {
                if (patternText == null) {
                    updateOrreryDateFieldPattern(fieldState, null)
                    reportChange()
                }
            }
            // The view is the only store of saved state (see OrreryCalendarView.Content).
            val noSaving = remember { SaveableStateRegistry(restoredValues = null) { true } }
            CompositionLocalProvider(LocalSaveableStateRegistry provides noSaving) {
                MaterialTheme(colorScheme = colorScheme) {
                    CompositionLocalProvider(LocalContentColor provides colorScheme.onSurface) {
                        Field()
                    }
                }
            }
        }

        @Composable
        private fun Field() {
            val strings = DateFieldDefaults.strings()
            val pickerStrings = DatePickerDefaults.strings()
            val today = currentDate()
            val label = labelValue
            val ime = imeActionValue.toCompose()
            val actions = remember { imeActions() }
            val onPickerClick: () -> Unit = { pickerButtonClicked() }
            when (fieldStyleValue) {
                OrreryFieldStyle.Filled ->
                    OrreryDateField(
                        state = fieldState,
                        onDateChange = { reportChange() },
                        enabled = inputEnabledValue,
                        label = { Text(label ?: strings.label) },
                        externalError = externalErrorValue,
                        showPickerButton = showPickerButtonValue,
                        onPickerClick = onPickerClick,
                        keyboardOptions = DateFieldDefaults.keyboardOptions(ime),
                        keyboardActions = actions,
                        strings = strings,
                        today = today,
                    )
                OrreryFieldStyle.Outlined ->
                    OrreryOutlinedDateField(
                        state = fieldState,
                        onDateChange = { reportChange() },
                        enabled = inputEnabledValue,
                        label = { Text(label ?: strings.label) },
                        externalError = externalErrorValue,
                        showPickerButton = showPickerButtonValue,
                        onPickerClick = onPickerClick,
                        keyboardOptions = DateFieldDefaults.keyboardOptions(ime),
                        keyboardActions = actions,
                        strings = strings,
                        today = today,
                    )
            }
            if (pickerOpen) {
                DateFieldPickerDialog(
                    state = fieldState,
                    onClose = { pickerOpen = false },
                    onDateChange = { reportChange() },
                    strings = strings,
                    pickerStrings = pickerStrings,
                    pickerDayColors = CalendarDefaults.dayColors(),
                    pickerDayShapes = CalendarDefaults.dayShapes(),
                    today = today,
                )
            }
        }

        private fun pickerButtonClicked() {
            val listener = onPickerClickListener
            if (listener != null) {
                listener.onPickerClick(this)
            } else {
                pickerOpen = true
            }
        }

        /** Each action key goes to the listener, or else to that key's own default action. */
        private fun imeActions(): KeyboardActions {
            fun action(ime: ImeAction): KeyboardActionScope.() -> Unit =
                {
                    val listener = onImeActionListener
                    if (listener != null) {
                        listener.onImeAction(this@OrreryDateInputView)
                    } else {
                        defaultKeyboardAction(ime)
                    }
                }
            return KeyboardActions(
                onDone = action(ImeAction.Done),
                onGo = action(ImeAction.Go),
                onNext = action(ImeAction.Next),
                onPrevious = action(ImeAction.Previous),
                onSearch = action(ImeAction.Search),
                onSend = action(ImeAction.Send),
            )
        }

        /** Warns once per view when it has no id, because its state would not be saved. */
        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (id == NO_ID && isSaveEnabled && !warnedMissingId) {
                warnedMissingId = true
                Log.w(LOG_TAG, "OrreryDateInputView has no android:id: its input is lost on rotation")
            }
        }

        /** Saves the typed digits, their pattern and whether the picker is open; needs an `android:id`. */
        override fun onSaveInstanceState(): Parcelable =
            Bundle().also {
                InputSavedState.write(
                    it,
                    super.onSaveInstanceState(),
                    digits = fieldState.rawDigits,
                    pattern = fieldState.pattern.pattern,
                    twoDigitYearBase = null,
                    showIncompleteError = fieldState.incompleteIsError,
                    pickerOpen = pickerOpen,
                )
            }

        /**
         * Restores what [onSaveInstanceState] saved, validated against the settings in effect at
         * restore time; it does not notify [onDateChangedListener]. Digits saved in another pattern
         * (after a locale change) are rewritten in the current one, never transposed; a partial
         * input in another field order is cleared. A malformed bundle restores an empty field.
         */
        override fun onRestoreInstanceState(state: Parcelable?) {
            if (state !is Bundle) {
                super.onRestoreInstanceState(state)
                return
            }
            super.onRestoreInstanceState(InputSavedState.superState(state))
            val saved = InputSavedState.read(state)
            val savedPattern = saved.pattern?.let { DateInputPattern.parseOrNull(it) }
            if (savedPattern != null) {
                fieldState.restore(saved.digits, saved.showIncompleteError, savedPattern)
            } else {
                fieldState.restore("", incompleteIsError = false, savedPattern = fieldState.pattern)
            }
            pickerOpen = saved.pickerOpen
            reportedDate = fieldState.value
        }

        private fun reportChange() {
            val current = fieldState.value
            if (current == reportedDate) return
            reportedDate = current
            onDateChangedListener?.onDateChanged(this, current)
        }

        private companion object {
            const val VIEW_NAME = "OrreryDateInputView"
            const val LOG_TAG = "OrreryDateInputView"

            fun parsePattern(
                value: String,
                attribute: String,
            ): DateInputPattern =
                try {
                    DateInputPattern.parse(value)
                } catch (e: IllegalArgumentException) {
                    throw IllegalArgumentException("$attribute: invalid date pattern \"$value\": ${e.message}", e)
                }
        }
    }

/** The Compose IME action for [OrreryImeAction]. */
@ExperimentalOrreryApi
internal fun OrreryImeAction.toCompose(): ImeAction =
    when (this) {
        OrreryImeAction.Done -> ImeAction.Done
        OrreryImeAction.Next -> ImeAction.Next
        OrreryImeAction.Unspecified -> ImeAction.Default
    }
