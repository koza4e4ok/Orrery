package me.kozakov.orrery.views

import android.os.Bundle
import android.os.Parcelable

/**
 * Writes and reads the parts of an [OrreryDateInputView] or [OrreryMonthInputView] that survive
 * a configuration change: the typed digits, the pattern they were typed in, whether an
 * incomplete entry shows as an error, and whether the picker dialog is open (design #198,
 * section 5.4). The pattern lets a restore after a locale change rewrite the digits in the new
 * field order instead of transposing them (design 4.1). Reading never throws: a malformed,
 * oversized or foreign bundle reads as nothing saved, and the digits are cut down to at most
 * [MAX_DIGITS] ASCII digits before the field state re-extracts them. The views parse the
 * pattern text themselves and restore an empty field when it is missing or invalid.
 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal object InputSavedState {
    /** The longest input either field accepts (yyyyMMdd). */
    const val MAX_DIGITS: Int = 8

    /** Saved text longer than this is treated as corrupt rather than trimmed. */
    private const val MAX_SAVED_CHARS: Int = 64

    private const val NO_BASE = Int.MIN_VALUE

    private const val KEY_SUPER = "orrery:super"
    private const val KEY_DIGITS = "orrery:digits"
    private const val KEY_PATTERN = "orrery:pattern"
    private const val KEY_TWO_DIGIT_YEAR_BASE = "orrery:twoDigitYearBase"
    private const val KEY_SHOW_INCOMPLETE_ERROR = "orrery:showIncompleteError"
    private const val KEY_PICKER_OPEN = "orrery:pickerOpen"

    /** What [read] found; every part defaults to the empty state. */
    class Saved(
        val digits: String,
        /** The pattern text the digits were typed in, unparsed; null when missing or too long. */
        val pattern: String?,
        /** The month pattern's two-digit year base; null when missing (always for the date view). */
        val twoDigitYearBase: Int?,
        val showIncompleteError: Boolean,
        val pickerOpen: Boolean,
    )

    private val EMPTY =
        Saved(
            digits = "",
            pattern = null,
            twoDigitYearBase = null,
            showIncompleteError = false,
            pickerOpen = false,
        )

    @Suppress("LongParameterList") // One argument per saved key.
    fun write(
        bundle: Bundle,
        superState: Parcelable?,
        digits: String,
        pattern: String,
        twoDigitYearBase: Int?,
        showIncompleteError: Boolean,
        pickerOpen: Boolean,
    ) {
        bundle.putParcelable(KEY_SUPER, superState)
        bundle.putString(KEY_DIGITS, digits)
        bundle.putString(KEY_PATTERN, pattern)
        if (twoDigitYearBase != null) bundle.putInt(KEY_TWO_DIGIT_YEAR_BASE, twoDigitYearBase)
        bundle.putBoolean(KEY_SHOW_INCOMPLETE_ERROR, showIncompleteError)
        bundle.putBoolean(KEY_PICKER_OPEN, pickerOpen)
    }

    /** The superclass state, or null when it is missing or unreadable. */
    @Suppress("DEPRECATION") // getParcelable(String, Class) is API 33+.
    fun superState(bundle: Bundle): Parcelable? =
        try {
            bundle.getParcelable(KEY_SUPER)
        } catch (e: RuntimeException) {
            null
        }

    fun read(bundle: Bundle): Saved =
        try {
            val raw = bundle.getString(KEY_DIGITS)
            val digits =
                if (raw == null || raw.length > MAX_SAVED_CHARS) {
                    ""
                } else {
                    raw.filter { it in '0'..'9' }.take(MAX_DIGITS)
                }
            val pattern = bundle.getString(KEY_PATTERN)?.takeIf { it.length <= MAX_SAVED_CHARS }
            // A missing key or a value of another type reads as the sentinel.
            val base = bundle.getInt(KEY_TWO_DIGIT_YEAR_BASE, NO_BASE).takeIf { it != NO_BASE }
            Saved(
                digits = digits,
                pattern = pattern,
                twoDigitYearBase = base,
                showIncompleteError = digits.isNotEmpty() && bundle.getBoolean(KEY_SHOW_INCOMPLETE_ERROR, false),
                pickerOpen = bundle.getBoolean(KEY_PICKER_OPEN, false),
            )
        } catch (e: RuntimeException) {
            EMPTY
        }
}
