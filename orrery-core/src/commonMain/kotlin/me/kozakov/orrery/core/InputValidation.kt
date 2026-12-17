package me.kozakov.orrery.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi

/**
 * The state of a date field's digit buffer, as computed by [validateDateInput].
 *
 * New subtypes may be added in a minor release: do not rely on an exhaustive `when` over this
 * type across versions; add an `else` branch.
 */
@ExperimentalOrreryApi
public sealed interface DateInputValidation {
    /** Nothing has been entered. */
    @ExperimentalOrreryApi
    public data object Empty : DateInputValidation

    /**
     * Fewer digits than a complete date has; usually not an error until the user leaves the field.
     *
     * @property digitsEntered How many digits have been entered.
     * @property expectedDigits How many a complete date has ([DateInputPattern.maxDigits]).
     */
    @ExperimentalOrreryApi
    public class Incomplete(
        public val digitsEntered: Int,
        public val expectedDigits: Int,
    ) : DateInputValidation {
        override fun equals(other: Any?): Boolean =
            other is Incomplete && digitsEntered == other.digitsEntered && expectedDigits == other.expectedDigits

        override fun hashCode(): Int = 31 * digitsEntered + expectedDigits

        override fun toString(): String = "Incomplete(digitsEntered=$digitsEntered, expectedDigits=$expectedDigits)"
    }

    /** The digits name no real date, such as `31.02.2026`, or are not digits at all. */
    @ExperimentalOrreryApi
    public data object InvalidDate : DateInputValidation

    /**
     * A real date outside the allowed bounds.
     *
     * @property date The entered date.
     * @property minDate The earliest allowed date, or null for no lower bound.
     * @property maxDate The latest allowed date, or null for no upper bound.
     */
    @ExperimentalOrreryApi
    public class OutOfRange(
        public val date: LocalDate,
        public val minDate: LocalDate?,
        public val maxDate: LocalDate?,
    ) : DateInputValidation {
        override fun equals(other: Any?): Boolean =
            other is OutOfRange && date == other.date && minDate == other.minDate && maxDate == other.maxDate

        override fun hashCode(): Int = 31 * (31 * date.hashCode() + minDate.hashCode()) + maxDate.hashCode()

        override fun toString(): String = "OutOfRange(date=$date, minDate=$minDate, maxDate=$maxDate)"
    }

    /**
     * A date within the bounds that the field's [DisabledDates] exclude.
     *
     * @property date The entered date.
     */
    @ExperimentalOrreryApi
    public class Disabled(
        public val date: LocalDate,
    ) : DateInputValidation {
        override fun equals(other: Any?): Boolean = other is Disabled && date == other.date

        override fun hashCode(): Int = date.hashCode()

        override fun toString(): String = "Disabled(date=$date)"
    }

    /**
     * An allowed date.
     *
     * @property date The entered date.
     */
    @ExperimentalOrreryApi
    public class Valid(
        public val date: LocalDate,
    ) : DateInputValidation {
        override fun equals(other: Any?): Boolean = other is Valid && date == other.date

        override fun hashCode(): Int = date.hashCode()

        override fun toString(): String = "Valid(date=$date)"
    }
}

/**
 * The state of a month field's digit buffer, as computed by [validateMonthInput].
 *
 * New subtypes may be added in a minor release: do not rely on an exhaustive `when` over this
 * type across versions; add an `else` branch.
 */
@ExperimentalOrreryApi
public sealed interface MonthInputValidation {
    /** Nothing has been entered. */
    @ExperimentalOrreryApi
    public data object Empty : MonthInputValidation

    /**
     * Fewer digits than a complete month has.
     *
     * @property digitsEntered How many digits have been entered.
     * @property expectedDigits How many a complete month has ([MonthInputPattern.maxDigits]).
     */
    @ExperimentalOrreryApi
    public class Incomplete(
        public val digitsEntered: Int,
        public val expectedDigits: Int,
    ) : MonthInputValidation {
        override fun equals(other: Any?): Boolean =
            other is Incomplete && digitsEntered == other.digitsEntered && expectedDigits == other.expectedDigits

        override fun hashCode(): Int = 31 * digitsEntered + expectedDigits

        override fun toString(): String = "Incomplete(digitsEntered=$digitsEntered, expectedDigits=$expectedDigits)"
    }

    /** The digits name no real month, such as `13/2026`, or are not digits at all. */
    @ExperimentalOrreryApi
    public data object InvalidMonth : MonthInputValidation

    /**
     * A real month outside the allowed bounds.
     *
     * @property month The entered month.
     * @property minMonth The earliest allowed month, or null for no lower bound.
     * @property maxMonth The latest allowed month, or null for no upper bound.
     */
    @ExperimentalOrreryApi
    public class OutOfRange(
        public val month: YearMonth,
        public val minMonth: YearMonth?,
        public val maxMonth: YearMonth?,
    ) : MonthInputValidation {
        override fun equals(other: Any?): Boolean =
            other is OutOfRange && month == other.month && minMonth == other.minMonth && maxMonth == other.maxMonth

        override fun hashCode(): Int = 31 * (31 * month.hashCode() + minMonth.hashCode()) + maxMonth.hashCode()

        override fun toString(): String = "OutOfRange(month=$month, minMonth=$minMonth, maxMonth=$maxMonth)"
    }

    /**
     * An allowed month.
     *
     * @property month The entered month.
     */
    @ExperimentalOrreryApi
    public class Valid(
        public val month: YearMonth,
    ) : MonthInputValidation {
        override fun equals(other: Any?): Boolean = other is Valid && month == other.month

        override fun hashCode(): Int = month.hashCode()

        override fun toString(): String = "Valid(month=$month)"
    }
}

/**
 * Validates a date field's [digits] (the buffer from [DateInputPattern.extractDigits]) against
 * [pattern], checking in this order: [DateInputValidation.Empty]; text that is not up to
 * [DateInputPattern.maxDigits] ASCII digits is [DateInputValidation.InvalidDate]; fewer digits are
 * [DateInputValidation.Incomplete]; then [DateInputValidation.InvalidDate] for no real date,
 * [DateInputValidation.OutOfRange] outside [minDate]..[maxDate] (both inclusive, null for no bound),
 * [DateInputValidation.Disabled] for a date in [disabledDates], else [DateInputValidation.Valid].
 *
 * The bounds are checked before [disabledDates], so its predicates run only for a complete,
 * real, in-range date and never on partial keystrokes.
 */
@ExperimentalOrreryApi
public fun validateDateInput(
    digits: String,
    pattern: DateInputPattern,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: DisabledDates = DisabledDates.None,
): DateInputValidation {
    if (digits.isEmpty()) return DateInputValidation.Empty
    if (!isDigitBuffer(digits, pattern.maxDigits)) return DateInputValidation.InvalidDate
    if (digits.length < pattern.maxDigits) {
        return DateInputValidation.Incomplete(digits.length, pattern.maxDigits)
    }
    val date = pattern.parse(digits) ?: return DateInputValidation.InvalidDate
    return when {
        (minDate != null && date < minDate) || (maxDate != null && date > maxDate) ->
            DateInputValidation.OutOfRange(date, minDate, maxDate)
        date in disabledDates -> DateInputValidation.Disabled(date)
        else -> DateInputValidation.Valid(date)
    }
}

/**
 * Validates a month field's [digits] (the buffer from [MonthInputPattern.extractDigits]) against
 * [pattern], checking in this order: [MonthInputValidation.Empty]; text that is not up to
 * [MonthInputPattern.maxDigits] ASCII digits is [MonthInputValidation.InvalidMonth]; fewer digits
 * are [MonthInputValidation.Incomplete]; then [MonthInputValidation.InvalidMonth] for no real
 * month, [MonthInputValidation.OutOfRange] outside [minMonth]..[maxMonth] (both inclusive, null for
 * no bound), else [MonthInputValidation.Valid].
 */
@ExperimentalOrreryApi
public fun validateMonthInput(
    digits: String,
    pattern: MonthInputPattern,
    minMonth: YearMonth? = null,
    maxMonth: YearMonth? = null,
): MonthInputValidation {
    if (digits.isEmpty()) return MonthInputValidation.Empty
    if (!isDigitBuffer(digits, pattern.maxDigits)) return MonthInputValidation.InvalidMonth
    if (digits.length < pattern.maxDigits) {
        return MonthInputValidation.Incomplete(digits.length, pattern.maxDigits)
    }
    val month = pattern.parse(digits) ?: return MonthInputValidation.InvalidMonth
    val outOfRange = (minMonth != null && month < minMonth) || (maxMonth != null && month > maxMonth)
    return if (outOfRange) {
        MonthInputValidation.OutOfRange(month, minMonth, maxMonth)
    } else {
        MonthInputValidation.Valid(month)
    }
}

/** Whether [digits] is at most [maxDigits] ASCII digits; checks the length first, so long text is O(1). */
private fun isDigitBuffer(
    digits: String,
    maxDigits: Int,
): Boolean = digits.length <= maxDigits && digits.all { it in '0'..'9' }
