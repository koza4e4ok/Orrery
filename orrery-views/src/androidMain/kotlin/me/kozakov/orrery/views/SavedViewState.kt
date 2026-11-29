package me.kozakov.orrery.views

import android.os.Bundle
import android.os.Parcelable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.core.Selection

/**
 * Writes and reads the parts of an [OrreryCalendarView] that survive a configuration change:
 * the selection (as epoch days) and the visible month. Reading never throws: a malformed,
 * oversized or foreign bundle yields null, and the caller re-validates the result.
 */
// Restoring must never crash the host: every failure becomes "nothing saved".
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal object SavedViewState {
    /** More saved days than this is treated as a corrupt bundle (over 27 years of daily picks). */
    const val MAX_SAVED_DAYS: Int = 10_000

    private const val KEY_SUPER = "orrery:super"
    private const val KEY_SINGLE = "orrery:single"
    private const val KEY_RANGE_START = "orrery:rangeStart"
    private const val KEY_RANGE_END = "orrery:rangeEnd"
    private const val KEY_MULTI = "orrery:multi"
    private const val KEY_YEAR = "orrery:year"
    private const val KEY_MONTH = "orrery:month"

    fun write(
        bundle: Bundle,
        superState: Parcelable?,
        selection: Selection,
        visibleMonth: YearMonth?,
    ) {
        bundle.putParcelable(KEY_SUPER, superState)
        selection.single?.let { bundle.putLong(KEY_SINGLE, it.toEpochDays()) }
        selection.rangeStart?.let { bundle.putLong(KEY_RANGE_START, it.toEpochDays()) }
        selection.rangeEnd?.let { bundle.putLong(KEY_RANGE_END, it.toEpochDays()) }
        if (selection.multi.isNotEmpty()) {
            bundle.putLongArray(KEY_MULTI, selection.multi.map { it.toEpochDays() }.toLongArray())
        }
        if (visibleMonth != null) {
            bundle.putInt(KEY_YEAR, visibleMonth.year)
            bundle.putInt(KEY_MONTH, visibleMonth.month.ordinal + 1)
        }
    }

    @Suppress("DEPRECATION") // getParcelable(String, Class) is API 33+.
    fun superState(bundle: Bundle): Parcelable? =
        try {
            bundle.getParcelable(KEY_SUPER)
        } catch (e: RuntimeException) {
            null
        }

    fun readSelection(bundle: Bundle): Selection? =
        try {
            val multi = bundle.getLongArray(KEY_MULTI)
            if (multi != null && multi.size > MAX_SAVED_DAYS) {
                null
            } else {
                Selection(
                    single = bundle.dateOrNull(KEY_SINGLE),
                    rangeStart = bundle.dateOrNull(KEY_RANGE_START),
                    rangeEnd = bundle.dateOrNull(KEY_RANGE_END),
                    multi = multi?.mapTo(LinkedHashSet()) { LocalDate.fromEpochDays(it) } ?: emptySet(),
                )
            }
        } catch (e: RuntimeException) {
            // Out-of-range epoch days, a range with end before start, or a foreign bundle.
            null
        }

    fun readVisibleMonth(bundle: Bundle): YearMonth? =
        try {
            if (bundle.containsKey(KEY_YEAR) && bundle.containsKey(KEY_MONTH)) {
                YearMonth(bundle.getInt(KEY_YEAR), bundle.getInt(KEY_MONTH))
            } else {
                null
            }
        } catch (e: RuntimeException) {
            null
        }

    private fun Bundle.dateOrNull(key: String): LocalDate? =
        if (containsKey(key)) LocalDate.fromEpochDays(getLong(key)) else null
}
