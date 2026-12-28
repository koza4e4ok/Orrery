package me.kozakov.orrery.compose

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateRangeInputValidation
import me.kozakov.orrery.core.DisabledDates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalOrreryApi::class, InternalOrreryApi::class)
class DateRangeFieldStateTest {
    private val anyScope = SaverScope { true }

    private fun rangeState(
        pattern: DateInputPattern = DateInputPattern.Us,
        min: LocalDate? = null,
        max: LocalDate? = null,
        disabled: DisabledDates = DisabledDates.None,
        disallowDisabledInRange: Boolean = false,
        minRangeDays: Int = 1,
        maxRangeDays: Int? = null,
    ) = OrreryDateRangeFieldState(pattern, min, max, disabled, disallowDisabledInRange, minRangeDays, maxRangeDays)

    private fun OrreryDateRangeFieldState.type(
        start: String,
        end: String,
    ) {
        inputStart(start)
        inputEnd(end)
    }

    @Test
    fun twoTypedDatesBecomeARange() {
        val state = rangeState()
        assertEquals(DateRangeInputValidation.Empty, state.validation)
        state.inputStart("03142026")
        assertIs<DateRangeInputValidation.Partial>(state.validation)
        assertEquals(LocalDate(2026, 3, 14), state.startDate)
        assertNull(state.value)
        assertFalse(state.isError)
        state.inputEnd("03202026")
        assertEquals(LocalDate(2026, 3, 14)..LocalDate(2026, 3, 20), state.value)
        assertFalse(state.isError)
    }

    @Test
    fun missingEndIsAnErrorOnlyAfterValidateAndUntilTheNextEdit() {
        val state = rangeState()
        state.inputStart("03142026")
        assertFalse(state.validate())
        assertTrue(state.isError && state.isEndMissing && !state.isStartMissing)
        state.inputEnd("0")
        assertFalse(state.isError)
        state.type("", "03202026")
        state.validate()
        assertTrue(state.isError && state.isStartMissing && !state.isEndMissing)
    }

    @Test
    fun anEmptyRangeIsNoError() {
        val state = rangeState()
        assertFalse(state.validate())
        assertFalse(state.isError)
    }

    @Test
    fun wrongEndpointWinsOverRangeRules() {
        val state = rangeState(max = LocalDate(2026, 12, 31), minRangeDays = 3)
        state.type("03142027", "03102026")
        assertIs<DateRangeInputValidation.InvalidEndpoint>(state.validation)
        assertTrue(state.isError)
        state.type("02312026", "")
        assertIs<DateRangeInputValidation.InvalidEndpoint>(state.validation)
    }

    @Test
    fun reversedRangeWinsOverItsLength() {
        val state = rangeState(minRangeDays = 3)
        state.type("03142026", "03132026")
        assertIs<DateRangeInputValidation.EndBeforeStart>(state.validation)
        assertTrue(state.isError)
        assertNull(state.value)
    }

    @Test
    fun rangeDaysCountBothEnds() {
        val state = rangeState(minRangeDays = 2, maxRangeDays = 3)
        state.type("03142026", "03142026")
        assertEquals(1, assertIs<DateRangeInputValidation.RangeTooShort>(state.validation).actualDays)
        state.inputEnd("03152026")
        assertIs<DateRangeInputValidation.Valid>(state.validation)
        state.inputEnd("03162026")
        assertIs<DateRangeInputValidation.Valid>(state.validation)
        state.inputEnd("03172026")
        assertEquals(4, assertIs<DateRangeInputValidation.RangeTooLong>(state.validation).actualDays)
        assertTrue(state.isError)
    }

    @Test
    fun disabledDayInsideIsAnErrorOnlyWhenDisallowed() {
        val disabled = DisabledDates { dates(LocalDate(2026, 3, 16)) }
        val allowed = rangeState(disabled = disabled)
        allowed.type("03142026", "03202026")
        assertIs<DateRangeInputValidation.Valid>(allowed.validation)
        val disallowed = rangeState(disabled = disabled, disallowDisabledInRange = true)
        disallowed.type("03142026", "03202026")
        assertIs<DateRangeInputValidation.ContainsDisabled>(disallowed.validation)
        assertTrue(disallowed.isError)
        // The length is checked before the days inside.
        val short = rangeState(disabled = disabled, disallowDisabledInRange = true, minRangeDays = 30)
        short.type("03142026", "03202026")
        assertIs<DateRangeInputValidation.RangeTooShort>(short.validation)
    }

    @Test
    fun setRangeAndClearDropPendingErrors() {
        val state = rangeState()
        state.type("0314", "")
        state.validate()
        assertTrue(state.isError)
        state.setRange(LocalDate(2026, 3, 14), null)
        assertFalse(state.isError)
        assertEquals("03142026", state.startState.rawDigits)
        state.validate()
        assertTrue(state.isError)
        state.clear()
        assertFalse(state.isError)
        assertEquals(DateRangeInputValidation.Empty, state.validation)
    }

    @Test
    fun rangeDaysAreChecked() {
        assertFailsWith<IllegalArgumentException> { rangeState(minRangeDays = 0) }
        assertFailsWith<IllegalArgumentException> { rangeState(minRangeDays = 5, maxRangeDays = 4) }
    }

    @Test
    fun localeChangeRewritesCompleteDatesAndNeverTransposesPartialOnes() {
        val state = rangeState()
        state.type("03042026", "0305")
        state.updatePattern(DateInputPattern.European)
        assertEquals("04032026", state.startState.rawDigits)
        assertEquals(LocalDate(2026, 3, 4), state.startDate)
        assertTrue(state.endState.rawDigits != "0305", "kept in the new order: ${state.endState.rawDigits}")
    }

    @Test
    fun saverRestoresBothEndsAndPendingErrors() {
        val state = rangeState()
        state.type("0314", "")
        state.validate()
        val saver = OrreryDateRangeFieldState.saver { rangeState() }
        val restored = saver.restore(with(saver) { anyScope.save(state) }!!)!!
        assertEquals("0314", restored.startState.rawDigits)
        assertEquals("", restored.endState.rawDigits)
        assertTrue(restored.startState.isError)
        assertTrue(restored.isEndMissing)
    }

    @Test
    fun saverAppliesALocaleChangeThatHappenedWhileSaved() {
        val state = rangeState()
        state.type("03042026", "03052026")
        val saver = OrreryDateRangeFieldState.saver { rangeState(DateInputPattern.European) }
        val restored = saver.restore(with(saver) { anyScope.save(state) }!!)!!
        assertEquals(LocalDate(2026, 3, 4)..LocalDate(2026, 3, 5), restored.value)
        assertEquals("04032026", restored.startState.rawDigits)
    }

    @Test
    fun saverReadsCorruptStateAsEmptyOrBounded() {
        val saver = OrreryDateRangeFieldState.saver { rangeState() }
        val empty =
            listOf<Any>(
                "not a list",
                42,
                emptyList<Any>(),
                listOf(1, null, "true", 7, "x", 3.0),
            )
        for (saved in empty) {
            val restored = saver.restore(saved)!!
            assertEquals(DateRangeInputValidation.Empty, restored.validation, "$saved")
            assertFalse(restored.isError, "$saved")
            assertEquals(DateInputPattern.Us, restored.pattern)
        }
        val short = saver.restore(listOf("03142026"))!!
        assertEquals(LocalDate(2026, 3, 14), short.startDate)
        val oversized = saver.restore(listOf("x".repeat(10_000) + "12", "9".repeat(10_000), true, true, true, "??"))!!
        assertTrue(oversized.startState.rawDigits.length <= 8)
        assertTrue(oversized.endState.rawDigits.length <= 8)
        assertEquals(DateInputPattern.Us, oversized.pattern)
    }

    @Test
    fun adaptiveLayoutNeedsRoomForBothDatesAtTheFontScale() {
        val adaptive = DateRangeFieldLayout.Adaptive
        assertFalse(adaptive.isSideBySide(320.dp, 1f))
        assertFalse(adaptive.isSideBySide(359.dp, 1f))
        assertTrue(adaptive.isSideBySide(360.dp, 1f))
        assertTrue(adaptive.isSideBySide(360.dp, 0.85f))
        assertFalse(adaptive.isSideBySide(411.dp, 1.5f))
        assertFalse(adaptive.isSideBySide(411.dp, 2f))
        assertTrue(adaptive.isSideBySide(720.dp, 2f))
        assertTrue(DateRangeFieldLayout.SideBySide.isSideBySide(200.dp, 2f))
        assertFalse(DateRangeFieldLayout.Stacked.isSideBySide(1000.dp, 1f))
    }

    @Test
    fun timePeriodPatternsAreRead() {
        fun read(pattern: String) = timePeriodFormatOf(pattern, "am", "pm").let { it.position to it.separator }
        assertEquals(DayPeriodPosition.Trailing to ":", read("h:mm a"))
        assertEquals(DayPeriodPosition.Leading to ":", read("ah:mm"))
        assertEquals(DayPeriodPosition.Leading to ".", read("a h.mm"))
        assertEquals(DayPeriodPosition.Trailing to ":", read("h':'mm' 'a"))
        assertEquals(DayPeriodPosition.Trailing to ":", read("h:mm"))
        assertEquals(DayPeriodPosition.Trailing to ":", read("hmm a"))
        assertEquals(DayPeriodPosition.Trailing to ":", read("'a 'h:mm a"))
    }
}
