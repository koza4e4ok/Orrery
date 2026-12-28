package me.kozakov.orrery.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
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
 * The state of a date range field's two digit buffers, as computed by [validateDateRangeInput].
 *
 * New subtypes may be added in a minor release: do not rely on an exhaustive `when` over this
 * type across versions; add an `else` branch.
 */
@ExperimentalOrreryApi
public sealed interface DateRangeInputValidation {
    /** Nothing has been entered in either end. */
    @ExperimentalOrreryApi
    public data object Empty : DateRangeInputValidation

    /**
     * At least one end is empty or incomplete and neither is wrong; usually not an error until the
     * user leaves the field.
     *
     * @property start The state of the start date.
     * @property end The state of the end date.
     */
    @ExperimentalOrreryApi
    public class Partial(
        public val start: DateInputValidation,
        public val end: DateInputValidation,
    ) : DateRangeInputValidation {
        override fun equals(other: Any?): Boolean = other is Partial && start == other.start && end == other.end

        override fun hashCode(): Int = 31 * start.hashCode() + end.hashCode()

        override fun toString(): String = "Partial(start=$start, end=$end)"
    }

    /**
     * At least one end is wrong by itself: no real date, out of bounds or disabled.
     *
     * @property start The state of the start date.
     * @property end The state of the end date.
     */
    @ExperimentalOrreryApi
    public class InvalidEndpoint(
        public val start: DateInputValidation,
        public val end: DateInputValidation,
    ) : DateRangeInputValidation {
        override fun equals(other: Any?): Boolean = other is InvalidEndpoint && start == other.start && end == other.end

        override fun hashCode(): Int = 31 * start.hashCode() + end.hashCode()

        override fun toString(): String = "InvalidEndpoint(start=$start, end=$end)"
    }

    /**
     * Both dates are allowed, but the end is before the start.
     *
     * @property start The entered start date.
     * @property end The entered end date.
     */
    @ExperimentalOrreryApi
    public class EndBeforeStart(
        public val start: LocalDate,
        public val end: LocalDate,
    ) : DateRangeInputValidation {
        override fun equals(other: Any?): Boolean = other is EndBeforeStart && start == other.start && end == other.end

        override fun hashCode(): Int = 31 * start.hashCode() + end.hashCode()

        override fun toString(): String = "EndBeforeStart(start=$start, end=$end)"
    }

    /**
     * The range has fewer days than allowed.
     *
     * @property start The entered start date.
     * @property end The entered end date.
     * @property actualDays Days in the range, counting both ends.
     * @property minRangeDays The fewest days allowed.
     */
    @ExperimentalOrreryApi
    public class RangeTooShort(
        public val start: LocalDate,
        public val end: LocalDate,
        public val actualDays: Int,
        public val minRangeDays: Int,
    ) : DateRangeInputValidation {
        override fun equals(other: Any?): Boolean =
            other is RangeTooShort &&
                start == other.start &&
                end == other.end &&
                actualDays == other.actualDays &&
                minRangeDays == other.minRangeDays

        override fun hashCode(): Int = 31 * (31 * (31 * start.hashCode() + end.hashCode()) + actualDays) + minRangeDays

        override fun toString(): String =
            "RangeTooShort(start=$start, end=$end, actualDays=$actualDays, minRangeDays=$minRangeDays)"
    }

    /**
     * The range has more days than allowed.
     *
     * @property start The entered start date.
     * @property end The entered end date.
     * @property actualDays Days in the range, counting both ends.
     * @property maxRangeDays The most days allowed.
     */
    @ExperimentalOrreryApi
    public class RangeTooLong(
        public val start: LocalDate,
        public val end: LocalDate,
        public val actualDays: Int,
        public val maxRangeDays: Int,
    ) : DateRangeInputValidation {
        override fun equals(other: Any?): Boolean =
            other is RangeTooLong &&
                start == other.start &&
                end == other.end &&
                actualDays == other.actualDays &&
                maxRangeDays == other.maxRangeDays

        override fun hashCode(): Int = 31 * (31 * (31 * start.hashCode() + end.hashCode()) + actualDays) + maxRangeDays

        override fun toString(): String =
            "RangeTooLong(start=$start, end=$end, actualDays=$actualDays, maxRangeDays=$maxRangeDays)"
    }

    /**
     * Both ends are allowed, but a day between them is disabled.
     *
     * @property start The entered start date.
     * @property end The entered end date.
     * @property disabledDate The first disabled day in the range.
     */
    @ExperimentalOrreryApi
    public class ContainsDisabled(
        public val start: LocalDate,
        public val end: LocalDate,
        public val disabledDate: LocalDate,
    ) : DateRangeInputValidation {
        override fun equals(other: Any?): Boolean =
            other is ContainsDisabled && start == other.start && end == other.end && disabledDate == other.disabledDate

        override fun hashCode(): Int = 31 * (31 * start.hashCode() + end.hashCode()) + disabledDate.hashCode()

        override fun toString(): String = "ContainsDisabled(start=$start, end=$end, disabledDate=$disabledDate)"
    }

    /**
     * An allowed range.
     *
     * @property start The entered start date.
     * @property end The entered end date.
     */
    @ExperimentalOrreryApi
    public class Valid(
        public val start: LocalDate,
        public val end: LocalDate,
    ) : DateRangeInputValidation {
        /** The range from [start] to [end], both inclusive. */
        public val range: ClosedRange<LocalDate> get() = start..end

        override fun equals(other: Any?): Boolean = other is Valid && start == other.start && end == other.end

        override fun hashCode(): Int = 31 * start.hashCode() + end.hashCode()

        override fun toString(): String = "Valid(start=$start, end=$end)"
    }
}

/**
 * The state of a time field's digit buffer and AM/PM choice, as computed by [validateTimeInput].
 *
 * New subtypes may be added in a minor release: do not rely on an exhaustive `when` over this
 * type across versions; add an `else` branch.
 */
@ExperimentalOrreryApi
public sealed interface TimeInputValidation {
    /** No digits have been entered. */
    @ExperimentalOrreryApi
    public data object Empty : TimeInputValidation

    /**
     * Fewer digits than a complete time has; usually not an error until the user leaves the field.
     *
     * @property digitsEntered How many digits have been entered.
     * @property expectedDigits How many a complete time has ([TimeInputPattern.maxDigits]).
     */
    @ExperimentalOrreryApi
    public class Incomplete(
        public val digitsEntered: Int,
        public val expectedDigits: Int,
    ) : TimeInputValidation {
        override fun equals(other: Any?): Boolean =
            other is Incomplete && digitsEntered == other.digitsEntered && expectedDigits == other.expectedDigits

        override fun hashCode(): Int = 31 * digitsEntered + expectedDigits

        override fun toString(): String = "Incomplete(digitsEntered=$digitsEntered, expectedDigits=$expectedDigits)"
    }

    /** The digits name no time on the field's clock, such as `24:00`, or are not digits at all. */
    @ExperimentalOrreryApi
    public data object InvalidTime : TimeInputValidation

    /** The digits are a 12-hour time, but neither AM nor PM has been chosen. */
    @ExperimentalOrreryApi
    public data object MissingPeriod : TimeInputValidation

    /**
     * A real time outside the allowed bounds.
     *
     * @property time The entered time.
     * @property minTime The earliest allowed time, or null for no lower bound.
     * @property maxTime The latest allowed time, or null for no upper bound.
     */
    @ExperimentalOrreryApi
    public class OutOfRange(
        public val time: LocalTime,
        public val minTime: LocalTime?,
        public val maxTime: LocalTime?,
    ) : TimeInputValidation {
        override fun equals(other: Any?): Boolean =
            other is OutOfRange && time == other.time && minTime == other.minTime && maxTime == other.maxTime

        override fun hashCode(): Int = 31 * (31 * time.hashCode() + minTime.hashCode()) + maxTime.hashCode()

        override fun toString(): String = "OutOfRange(time=$time, minTime=$minTime, maxTime=$maxTime)"
    }

    /**
     * An allowed time.
     *
     * @property time The entered time.
     */
    @ExperimentalOrreryApi
    public class Valid(
        public val time: LocalTime,
    ) : TimeInputValidation {
        override fun equals(other: Any?): Boolean = other is Valid && time == other.time

        override fun hashCode(): Int = time.hashCode()

        override fun toString(): String = "Valid(time=$time)"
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

/**
 * Validates a date range field's [startDigits] and [endDigits], checking in this order:
 *
 * 1. Each end by itself with [validateDateInput], using [pattern], [minDate], [maxDate] and
 *    [disabledDates]. Both empty is [DateRangeInputValidation.Empty]; an invalid, out-of-range or
 *    disabled end is [DateRangeInputValidation.InvalidEndpoint], even while the other is
 *    unfinished; otherwise an empty or incomplete end is [DateRangeInputValidation.Partial].
 * 2. [DateRangeInputValidation.EndBeforeStart].
 * 3. [DateRangeInputValidation.RangeTooShort] and [DateRangeInputValidation.RangeTooLong], with
 *    both ends counted: a range that starts and ends on the same day has 1 day.
 * 4. With [disallowDisabledInRange], [DateRangeInputValidation.ContainsDisabled] for the first
 *    day between the ends that is in [disabledDates].
 *
 * Anything else is [DateRangeInputValidation.Valid]. The days between the ends are looked at last,
 * so set [maxRangeDays] to bound that work.
 *
 * @throws IllegalArgumentException if [minRangeDays] is below 1 or [maxRangeDays] below [minRangeDays].
 */
@ExperimentalOrreryApi
public fun validateDateRangeInput(
    startDigits: String,
    endDigits: String,
    pattern: DateInputPattern,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    disabledDates: DisabledDates = DisabledDates.None,
    disallowDisabledInRange: Boolean = false,
    minRangeDays: Int = 1,
    maxRangeDays: Int? = null,
): DateRangeInputValidation {
    requireValidRangeDays(minRangeDays, maxRangeDays)
    val start = validateDateInput(startDigits, pattern, minDate, maxDate, disabledDates)
    val end = validateDateInput(endDigits, pattern, minDate, maxDate, disabledDates)
    return when {
        start == DateInputValidation.Empty && end == DateInputValidation.Empty -> DateRangeInputValidation.Empty
        start.isWrong() || end.isWrong() -> DateRangeInputValidation.InvalidEndpoint(start, end)
        start is DateInputValidation.Valid && end is DateInputValidation.Valid ->
            validateRange(
                start.date,
                end.date,
                disabledDates.takeIf { disallowDisabledInRange } ?: DisabledDates.None,
                minRangeDays,
                maxRangeDays,
            )
        else -> DateRangeInputValidation.Partial(start, end)
    }
}

@OptIn(ExperimentalOrreryApi::class)
private fun DateInputValidation.isWrong(): Boolean =
    when (this) {
        DateInputValidation.InvalidDate, is DateInputValidation.OutOfRange, is DateInputValidation.Disabled -> true
        DateInputValidation.Empty, is DateInputValidation.Incomplete, is DateInputValidation.Valid -> false
    }

@OptIn(ExperimentalOrreryApi::class)
private fun validateRange(
    start: LocalDate,
    end: LocalDate,
    disabledInside: DisabledDates,
    minRangeDays: Int,
    maxRangeDays: Int?,
): DateRangeInputValidation {
    if (end < start) return DateRangeInputValidation.EndBeforeStart(start, end)
    val days = start.daysUntil(end) + 1
    if (days < minRangeDays) return DateRangeInputValidation.RangeTooShort(start, end, days, minRangeDays)
    if (maxRangeDays != null && days > maxRangeDays) {
        return DateRangeInputValidation.RangeTooLong(start, end, days, maxRangeDays)
    }
    val blocked =
        if (disabledInside == DisabledDates.None) {
            null
        } else {
            // The ends have already passed validateDateInput.
            firstDisabledInRange(start.plus(1, DateTimeUnit.DAY), end.minus(1, DateTimeUnit.DAY), disabledInside)
        }
    return if (blocked != null) {
        DateRangeInputValidation.ContainsDisabled(start, end, blocked)
    } else {
        DateRangeInputValidation.Valid(start, end)
    }
}

/**
 * Validates a time field's [digits] (the buffer from [TimeInputPattern.extractDigits] or
 * [TimeInputPattern.extractInput]) against [pattern] on the clock named by [is24Hour], checking in
 * this order: [TimeInputValidation.Empty]; text that is not up to [TimeInputPattern.maxDigits]
 * ASCII digits is [TimeInputValidation.InvalidTime]; fewer digits are
 * [TimeInputValidation.Incomplete]; then [TimeInputValidation.InvalidTime] for no time on that
 * clock, [TimeInputValidation.MissingPeriod] for a 12-hour time without a [period] (AM is never
 * assumed), [TimeInputValidation.OutOfRange] outside [minTime]..[maxTime] (both inclusive, null
 * for no bound), else [TimeInputValidation.Valid]. [period] is ignored with [is24Hour].
 *
 * @throws IllegalArgumentException if [minTime] is after [maxTime]: bounds do not wrap past midnight.
 */
@ExperimentalOrreryApi
public fun validateTimeInput(
    digits: String,
    is24Hour: Boolean,
    period: DayPeriod? = null,
    pattern: TimeInputPattern = TimeInputPattern.Colon,
    minTime: LocalTime? = null,
    maxTime: LocalTime? = null,
): TimeInputValidation {
    require(minTime == null || maxTime == null || minTime <= maxTime) { "minTime must not be after maxTime" }
    if (digits.isEmpty()) return TimeInputValidation.Empty
    if (!isDigitBuffer(digits, pattern.maxDigits)) return TimeInputValidation.InvalidTime
    if (digits.length < pattern.maxDigits) {
        return TimeInputValidation.Incomplete(digits.length, pattern.maxDigits)
    }
    // Whether the digits are a time does not depend on which period is chosen.
    val time = pattern.parse(digits, is24Hour, period ?: DayPeriod.Am)
    return when {
        time == null -> TimeInputValidation.InvalidTime
        !is24Hour && period == null -> TimeInputValidation.MissingPeriod
        isOutside(time, minTime, maxTime) ->
            TimeInputValidation.OutOfRange(time, minTime, maxTime)
        else -> TimeInputValidation.Valid(time)
    }
}

private fun isOutside(
    time: LocalTime,
    minTime: LocalTime?,
    maxTime: LocalTime?,
): Boolean = (minTime != null && time < minTime) || (maxTime != null && time > maxTime)

/** Whether [digits] is at most [maxDigits] ASCII digits; checks the length first, so long text is O(1). */
private fun isDigitBuffer(
    digits: String,
    maxDigits: Int,
): Boolean = digits.length <= maxDigits && digits.all { it in '0'..'9' }
