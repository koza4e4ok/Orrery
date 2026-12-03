package me.kozakov.orrery.views

import androidx.annotation.ColorInt
import kotlinx.datetime.LocalDate

/**
 * A mark on one [date] of an [OrreryCalendarView], the counterpart of CalendarView's scheme
 * dates: a dot in [colorArgb] below the day number and an optional short [label] in the same
 * colour. Set marks with [OrreryCalendarView.marks].
 *
 * Give a mark a [label] when it carries meaning: colour alone is not accessible, and a day with
 * colour-only marks is announced by TalkBack only as "N events". The label is part of the day's
 * accessibility announcement, so keep it short and do not put sensitive text in it. Labels are
 * hidden at [OrreryDensity.Compact].
 *
 * [colorArgb] is drawn exactly as given, also in dark themes: choosing colours with enough
 * contrast against the calendar's background is up to the app. On a selected day's filled
 * circle, dots and label take the selection's content colour instead, so they stay readable.
 */
public class DayMark
    @JvmOverloads
    constructor(
        /** The marked date. */
        public val date: LocalDate,
        /** The ARGB colour of the dot and the label, e.g. from `ContextCompat.getColor`. */
        @ColorInt public val colorArgb: Int,
        /**
         * A short text below the day number; null (the default) for a dot only. It gets one line
         * of the cell's width and is ellipsized when it does not fit, which at large font scales
         * on narrow screens can leave only its first letter (#178); TalkBack still reads it whole.
         */
        public val label: String? = null,
    ) {
        /**
         * A mark on [year]-[month]-[dayOfMonth] (month 1..12) for Java callers.
         *
         * @throws IllegalArgumentException if the values are no valid date, e.g. month 13 or
         *   February 30.
         */
        @JvmOverloads
        public constructor(
            year: Int,
            month: Int,
            dayOfMonth: Int,
            @ColorInt colorArgb: Int,
            label: String? = null,
        ) : this(LocalDate(year, month, dayOfMonth), colorArgb, label)

        /** Returns a copy of this mark with the given properties replaced. */
        public fun copy(
            date: LocalDate = this.date,
            @ColorInt colorArgb: Int = this.colorArgb,
            label: String? = this.label,
        ): DayMark = DayMark(date, colorArgb, label)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is DayMark) return false
            return date == other.date && colorArgb == other.colorArgb && label == other.label
        }

        override fun hashCode(): Int {
            var result = date.hashCode()
            result = 31 * result + colorArgb
            result = 31 * result + label.hashCode()
            return result
        }

        override fun toString(): String = "DayMark(date=$date, colorArgb=#${"%08X".format(colorArgb)}, label=$label)"
    }
