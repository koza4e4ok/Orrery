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
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.compose.DateFieldDefaults
import me.kozakov.orrery.compose.DatePickerDefaults
import me.kozakov.orrery.compose.MonthFieldPickerDialog
import me.kozakov.orrery.compose.OrreryMonthField
import me.kozakov.orrery.compose.OrreryMonthFieldState
import me.kozakov.orrery.compose.OrreryOutlinedMonthField
import me.kozakov.orrery.compose.currentDate
import me.kozakov.orrery.compose.internal.newOrreryMonthFieldState
import me.kozakov.orrery.compose.internal.updateOrreryMonthFieldBounds
import me.kozakov.orrery.compose.internal.updateOrreryMonthFieldPattern
import me.kozakov.orrery.core.MonthInputPattern
import me.kozakov.orrery.core.MonthInputValidation

/**
 * A masked month-and-year text field for View-based (XML) layouts, e.g. for a birth month or a
 * card expiry date: the Orrery Compose month field (`OrreryOutlinedMonthField` or
 * `OrreryMonthField`) wrapped in an [AbstractComposeView]. It behaves like
 * [OrreryDateInputView] for months: the user types digits only, the separators of the
 * [pattern] (by default the locale's numeric month format) are inserted as they type, and a
 * calendar button opens Orrery's month picker dialog.
 *
 * Months in XML are strict ISO `yyyy-MM`; a malformed value or pattern fails inflation with an
 * [IllegalArgumentException] naming the attribute. [month] is the entered month when the input
 * is a complete month inside [minMonth]..[maxMonth], and null otherwise. Every change of [month]
 * goes to [onMonthChangedListener]. Give the view an `android:id` to keep the typed digits and
 * an open picker across configuration changes.
 *
 * Months are kotlinx-datetime [YearMonth]s; every month setter also has a `(year, month)`
 * overload with a 1-based month for Java callers.
 *
 * All members must be called on the main thread.
 */
@ExperimentalOrreryApi
@Suppress("TooManyFunctions")
public class OrreryMonthInputView
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0,
    ) : AbstractComposeView(context, attrs, defStyleAttr) {
        /** Receives every change of [month]. */
        @ExperimentalOrreryApi
        public fun interface OnMonthChangedListener {
            /** Called on the main thread after [view]'s month became [month] (null: no valid month). */
            public fun onMonthChanged(
                view: OrreryMonthInputView,
                month: YearMonth?,
            )
        }

        /** Replaces the built-in picker dialog when the calendar button is tapped. */
        @ExperimentalOrreryApi
        public fun interface OnPickerClickListener {
            /** Called on the main thread instead of opening the built-in picker of [view]. */
            public fun onPickerClick(view: OrreryMonthInputView)
        }

        /** Receives the keyboard's action key ([imeAction]). */
        @ExperimentalOrreryApi
        public fun interface OnImeActionListener {
            /** Called on the main thread after [view] validated its input on the action key. */
            public fun onImeAction(view: OrreryMonthInputView)
        }

        private val xml = readInputViewAttrs(context, attrs, defStyleAttr, MonthInputStyleable, VIEW_NAME)
        private var patternText: String? = xml.pattern
        private val fieldState: OrreryMonthFieldState =
            newOrreryMonthFieldState(xmlAttribute(VIEW_NAME) { xml.pattern?.let { parsePattern(it, "orreryPattern") } })
        private var labelValue: String? by mutableStateOf(xml.label)
        private var externalErrorValue: String? by mutableStateOf(null)
        private var showPickerButtonValue: Boolean by mutableStateOf(xml.showPickerButton)
        private var fieldStyleValue: OrreryFieldStyle by mutableStateOf(xml.fieldStyle)
        private var inputEnabledValue: Boolean by mutableStateOf(xml.inputEnabled)
        private var imeActionValue: OrreryImeAction by mutableStateOf(xml.imeAction)
        private var pickerOpen: Boolean by mutableStateOf(false)
        private var reportedMonth: YearMonth? = null
        private var warnedMissingId = false

        /** Receives every change of [month]; null for none. */
        public var onMonthChangedListener: OnMonthChangedListener? = null

        /** Replaces the built-in picker dialog when set; null opens the built-in one. */
        public var onPickerClickListener: OnPickerClickListener? = null

        /** Receives the keyboard action key; null keeps its default (close the keyboard, move focus). */
        public var onImeActionListener: OnImeActionListener? = null

        init {
            xmlAttribute(VIEW_NAME) {
                setMonthRange(
                    xml.min?.let { parseIsoMonth(it, "orreryMinMonth") },
                    xml.max?.let { parseIsoMonth(it, "orreryMaxMonth") },
                )
            }
        }

        /**
         * The entered month, or null while the input is empty, incomplete or invalid. Setting it
         * shows the month in the [pattern] (null clears the field); a month outside the bounds is
         * shown with its error and reads back as null.
         */
        public var month: YearMonth?
            get() = fieldState.value
            set(value) {
                fieldState.setMonth(value)
                reportChange()
            }

        /** Sets [month] to [year]-[month] (month 1..12). */
        public fun setMonth(
            year: Int,
            month: Int,
        ) {
            this.month = YearMonth(year, month)
        }

        /** The current input checked against the pattern and the bounds. */
        public val validation: MonthInputValidation
            get() = fieldState.validation

        /**
         * Earliest accepted month (inclusive), or null for no limit; XML `orreryMinMonth`.
         *
         * @throws IllegalArgumentException if it is after [maxMonth]; use [setMonthRange] to move both.
         */
        public var minMonth: YearMonth?
            get() = fieldState.minMonth
            set(value) = setMonthRange(value, maxMonth)

        /**
         * Latest accepted month (inclusive), or null for no limit; XML `orreryMaxMonth`.
         *
         * @throws IllegalArgumentException if it is before [minMonth]; use [setMonthRange] to move both.
         */
        public var maxMonth: YearMonth?
            get() = fieldState.maxMonth
            set(value) = setMonthRange(minMonth, value)

        /**
         * Sets [minMonth] and [maxMonth] together (either may be null for no limit).
         *
         * @throws IllegalArgumentException if [min] is after [max].
         */
        public fun setMonthRange(
            min: YearMonth?,
            max: YearMonth?,
        ) {
            require(min == null || max == null || min <= max) { "minMonth $min must not be after maxMonth $max" }
            updateOrreryMonthFieldBounds(fieldState, min, max)
            reportChange()
        }

        /** Sets [minMonth] to [year]-[month] (month 1..12). */
        public fun setMinMonth(
            year: Int,
            month: Int,
        ) {
            minMonth = YearMonth(year, month)
        }

        /** Sets [maxMonth] to [year]-[month] (month 1..12). */
        public fun setMaxMonth(
            year: Int,
            month: Int,
        ) {
            maxMonth = YearMonth(year, month)
        }

        /**
         * The input pattern, java.time style (e.g. `MM/yy` for a card expiry), or null for the
         * locale's numeric month format; XML `orreryPattern`. A two-digit year falls in 2000..2099.
         *
         * @throws IllegalArgumentException if the pattern is invalid (see `MonthInputPattern.parse`).
         */
        public var pattern: String?
            get() = patternText
            set(value) {
                val parsed = value?.let { parsePattern(it, "pattern") }
                patternText = value
                updateOrreryMonthFieldPattern(fieldState, parsed)
                reportChange()
            }

        /** The field label, or null for the localized default ("Month and year"); XML `orreryLabel`. */
        public var label: String?
            get() = labelValue
            set(value) {
                labelValue = value
            }

        /** An error of the app's own, shown and announced while non-null; it does not change [month]. */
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

        /** Shows an incomplete input as an error, as Enter does, and returns whether [month] is non-null. */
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

        /** Closes the built-in picker dialog without changing [month]. */
        public fun dismissPicker() {
            pickerOpen = false
        }

        /** Renders the field; called by [AbstractComposeView], not by apps. */
        @Composable
        override fun Content() {
            val configuration = LocalConfiguration.current
            val colorScheme = remember(configuration) { themeColorScheme(context) }
            LaunchedEffect(configuration) {
                if (patternText == null) {
                    updateOrreryMonthFieldPattern(fieldState, null)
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
            val strings = DateFieldDefaults.monthStrings()
            val pickerStrings = DatePickerDefaults.monthPickerStrings()
            val today = currentDate()
            val label = labelValue
            val ime = imeActionValue.toCompose()
            val actions = remember { imeActions() }
            val onPickerClick: () -> Unit = { pickerButtonClicked() }
            when (fieldStyleValue) {
                OrreryFieldStyle.Filled ->
                    OrreryMonthField(
                        state = fieldState,
                        onMonthChange = { reportChange() },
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
                    OrreryOutlinedMonthField(
                        state = fieldState,
                        onMonthChange = { reportChange() },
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
                MonthFieldPickerDialog(
                    state = fieldState,
                    onClose = { pickerOpen = false },
                    onMonthChange = { reportChange() },
                    strings = strings,
                    pickerStrings = pickerStrings,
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
                        listener.onImeAction(this@OrreryMonthInputView)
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
                Log.w(LOG_TAG, "OrreryMonthInputView has no android:id: its input is lost on rotation")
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
                    twoDigitYearBase = fieldState.pattern.twoDigitYearBase,
                    showIncompleteError = fieldState.incompleteIsError,
                    pickerOpen = pickerOpen,
                )
            }

        /**
         * Restores what [onSaveInstanceState] saved, validated against the settings in effect at
         * restore time; it does not notify [onMonthChangedListener]. Digits saved in another pattern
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
            val text = saved.pattern
            val base = saved.twoDigitYearBase
            val savedPattern = if (text != null && base != null) MonthInputPattern.parseOrNull(text, base) else null
            if (savedPattern != null) {
                fieldState.restore(saved.digits, saved.showIncompleteError, savedPattern)
            } else {
                fieldState.restore("", incompleteIsError = false, savedPattern = fieldState.pattern)
            }
            pickerOpen = saved.pickerOpen
            reportedMonth = fieldState.value
        }

        private fun reportChange() {
            val current = fieldState.value
            if (current == reportedMonth) return
            reportedMonth = current
            onMonthChangedListener?.onMonthChanged(this, current)
        }

        private companion object {
            const val VIEW_NAME = "OrreryMonthInputView"
            const val LOG_TAG = "OrreryMonthInputView"

            fun parsePattern(
                value: String,
                attribute: String,
            ): MonthInputPattern =
                try {
                    MonthInputPattern.parse(value)
                } catch (e: IllegalArgumentException) {
                    throw IllegalArgumentException("$attribute: invalid month pattern \"$value\": ${e.message}", e)
                }
        }
    }
