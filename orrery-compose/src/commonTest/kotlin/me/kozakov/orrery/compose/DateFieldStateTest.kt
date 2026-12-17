package me.kozakov.orrery.compose

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.AnnotatedString
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.InternalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates
import me.kozakov.orrery.core.MonthInputPattern
import me.kozakov.orrery.core.MonthInputValidation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalOrreryApi::class, InternalOrreryApi::class)
class DateFieldStateTest {
    private val anyScope = SaverScope { true }

    private fun dateState(
        pattern: DateInputPattern = DateInputPattern.Us,
        min: LocalDate? = null,
        max: LocalDate? = null,
        disabled: DisabledDates = DisabledDates.None,
    ) = OrreryDateFieldState("", pattern, min, max, disabled)

    @Test
    fun typedDigitsBecomeADate() {
        val state = dateState()
        state.input("0715")
        assertIs<DateInputValidation.Incomplete>(state.validation)
        assertFalse(state.isError)
        state.input("07152026")
        assertEquals(LocalDate(2026, 7, 15), state.value)
        assertFalse(state.isError)
    }

    @Test
    fun separatorsAndLettersAreDropped() {
        val state = dateState()
        state.input("07/15/2026")
        assertEquals("07152026", state.rawDigits)
        state.input("potato")
        assertEquals("", state.rawDigits)
        assertEquals(DateInputValidation.Empty, state.validation)
    }

    @Test
    fun isoPasteIsReorderedToThePattern() {
        val state = dateState(DateInputPattern.European)
        state.input("2026-12-16")
        assertEquals("16122026", state.rawDigits)
        assertEquals(LocalDate(2026, 12, 16), state.value)
    }

    @Test
    fun incompleteInputIsAnErrorOnlyAfterValidate() {
        val state = dateState()
        state.input("071")
        assertFalse(state.isError)
        assertFalse(state.validate())
        assertTrue(state.isError)
        state.input("0715")
        assertFalse(state.isError, "an edit clears the pending error")
    }

    @Test
    fun impossibleOutOfRangeAndDisabledDatesAreErrors() {
        val state =
            dateState(
                min = LocalDate(2026, 1, 1),
                max = LocalDate(2026, 12, 31),
                disabled = DisabledDates { dates(LocalDate(2026, 7, 20)) },
            )
        state.input("02312026")
        assertEquals(DateInputValidation.InvalidDate, state.validation)
        assertTrue(state.isError)
        state.input("07152030")
        assertIs<DateInputValidation.OutOfRange>(state.validation)
        assertNull(state.value)
        state.input("07202026")
        assertIs<DateInputValidation.Disabled>(state.validation)
        assertTrue(state.isError)
    }

    @Test
    fun setDateAndClear() {
        val state = dateState(DateInputPattern.European)
        state.setDate(LocalDate(2026, 3, 9))
        assertEquals("09032026", state.rawDigits)
        state.setDate(LocalDate(-5, 1, 1))
        assertEquals("", state.rawDigits, "years outside 1..9999 cannot be shown")
        state.setDate(LocalDate(2026, 3, 9))
        state.clear()
        assertNull(state.value)
        assertEquals(DateInputValidation.Empty, state.validation)
    }

    @Test
    fun localeChangeRewritesACompleteDate() {
        val state = dateState(DateInputPattern.Us)
        state.input("07152026")
        state.updatePattern(DateInputPattern.European)
        assertEquals("15072026", state.rawDigits)
        assertEquals(LocalDate(2026, 7, 15), state.value)
    }

    @Test
    fun localeChangeNeverTransposesPartialDigits() {
        val state = dateState(DateInputPattern.Us)
        state.input("0715")
        state.updatePattern(DateInputPattern.European)
        assertEquals("", state.rawDigits, "MM/dd to dd.MM clears a partial input")

        val sameOrder = dateState(DateInputPattern.European)
        sameOrder.input("1507")
        sameOrder.updatePattern(DateInputPattern.SlashDmy)
        assertEquals("1507", sameOrder.rawDigits, "dd.MM to dd/MM keeps it")
    }

    @Test
    fun localeChangeKeepsAnOutOfRangeDateInTheNewOrder() {
        val state = dateState(DateInputPattern.Us, max = LocalDate(2026, 1, 1))
        state.input("07152030")
        state.updatePattern(DateInputPattern.Japanese)
        assertEquals("20300715", state.rawDigits)
    }

    @Test
    fun saverRestoresDigitsPatternAndPendingError() {
        val saver = OrreryDateFieldState.saver(DateInputPattern.Us, null, null, DisabledDates.None)
        val state = dateState()
        state.input("0715")
        state.validate()
        val saved = with(saver) { anyScope.save(state) }!!
        val restored = saver.restore(saved)!!
        assertEquals("0715", restored.rawDigits)
        assertTrue(restored.isError)
    }

    @Test
    fun saverAppliesALocaleChangeThatHappenedWhileSaved() {
        val state = dateState(DateInputPattern.Us)
        state.input("07152026")
        val saved =
            with(OrreryDateFieldState.saver(DateInputPattern.Us, null, null, DisabledDates.None)) {
                anyScope.save(state)
            }!!
        val restored =
            OrreryDateFieldState
                .saver(
                    DateInputPattern.European,
                    null,
                    null,
                    DisabledDates.None,
                ).restore(saved)!!
        assertEquals(DateInputPattern.European, restored.pattern)
        assertEquals(LocalDate(2026, 7, 15), restored.value)
    }

    @Test
    fun saverRejectsTamperedState() {
        val saver = OrreryDateFieldState.saver(DateInputPattern.Us, null, null, DisabledDates.None)
        val restored = saver.restore(listOf("x".repeat(10_000) + "12", "not a pattern", false))!!
        assertEquals(DateInputPattern.Us, restored.pattern)
        assertTrue(restored.rawDigits.length <= 8)
    }

    @Test
    fun restoreReadsDigitsInTheSavedPatternThenMovesThemToTheCurrentOne() {
        // Saved under MM/dd/yyyy (July 8), restored after a switch to dd.MM.yyyy: never August 7.
        val complete = dateState(DateInputPattern.European)
        complete.restore("07082026", incompleteIsError = false, savedPattern = DateInputPattern.Us)
        assertEquals(DateInputPattern.European, complete.pattern)
        assertEquals("08072026", complete.rawDigits)
        assertEquals(LocalDate(2026, 7, 8), complete.value)

        val partial = dateState(DateInputPattern.European)
        partial.restore("0708", incompleteIsError = true, savedPattern = DateInputPattern.Us)
        assertEquals(DateInputPattern.European, partial.pattern)
        assertEquals("", partial.rawDigits, "a partial input in another field order is cleared")

        val samePattern = dateState(DateInputPattern.Us)
        samePattern.restore("0708", incompleteIsError = true, savedPattern = DateInputPattern.Us)
        assertEquals("0708", samePattern.rawDigits)
        assertTrue(samePattern.isError)

        val month = OrreryMonthFieldState("", MonthInputPattern.Iso, null, null)
        month.restore("042031", incompleteIsError = false, savedPattern = MonthInputPattern.MmYyyy)
        assertEquals(MonthInputPattern.Iso, month.pattern)
        assertEquals("203104", month.rawDigits)
        assertEquals(YearMonth(2031, 4), month.value)
    }

    @Test
    fun monthFieldTypesValidatesAndRewrites() {
        val state = OrreryMonthFieldState("", MonthInputPattern.MmYyyy, YearMonth(2026, 1), null)
        state.input("12")
        assertIs<MonthInputValidation.Incomplete>(state.validation)
        state.input("132026")
        assertEquals(MonthInputValidation.InvalidMonth, state.validation)
        state.input("122025")
        assertIs<MonthInputValidation.OutOfRange>(state.validation)
        state.input("2027-03")
        assertEquals(YearMonth(2027, 3), state.value, "ISO paste")
        state.updatePattern(MonthInputPattern.Iso)
        assertEquals("202703", state.rawDigits)
        state.input("2027")
        state.updatePattern(MonthInputPattern.MmYyyy)
        assertEquals("", state.rawDigits, "yyyy-MM to MM/yyyy clears a partial input")
    }

    @Test
    fun monthFieldSaverRoundTrips() {
        val saver = OrreryMonthFieldState.saver(MonthInputPattern.MmYy, null, null)
        val state = OrreryMonthFieldState("", MonthInputPattern.MmYy, null, null)
        state.setMonth(YearMonth(2031, 4))
        val restored = saver.restore(with(saver) { anyScope.save(state) }!!)!!
        assertEquals(YearMonth(2031, 4), restored.value)
        assertEquals(MonthInputPattern.MmYy, restored.pattern)
    }

    @Test
    fun maskShowsOnlyTypedDigitsAndSeparators() {
        val mask = DateMaskVisualTransformation(DateInputPattern.Us)
        assertEquals("", mask.filter(AnnotatedString("")).text.text)
        assertEquals("12/04", mask.filter(AnnotatedString("1204")).text.text)
        assertEquals("12/04/2026", mask.filter(AnnotatedString("12042026")).text.text)
    }

    @Test
    fun maskOffsetMappingIsMonotonicAndRoundTrips() {
        for (pattern in listOf(DateInputPattern.Us, DateInputPattern.Iso, DateInputPattern.parse("yyyy年MM月dd日"))) {
            val mask = DateMaskVisualTransformation(pattern)
            for (length in 0..8) {
                val raw = "12345678".take(length)
                val out = mask.filter(AnnotatedString(raw))
                var previous = -1
                for (offset in 0..length) {
                    val shown = out.offsetMapping.originalToTransformed(offset)
                    assertTrue(shown in 0..out.text.length && shown >= previous, "${pattern.pattern} $length $offset")
                    assertEquals(offset, out.offsetMapping.transformedToOriginal(shown))
                    previous = shown
                }
                for (shown in 0..out.text.length) {
                    assertTrue(out.offsetMapping.transformedToOriginal(shown) in 0..length)
                }
            }
        }
    }

    @Test
    fun monthPatternNormalizationWidensTheYear() {
        assertEquals("yyyy/MM", normalizeMonthInputPattern("y/MM"))
        assertEquals("MM.yyyy", normalizeMonthInputPattern("MM.y"))
        assertEquals("yyyy-MM", normalizeMonthInputPattern("not a pattern"))
    }

    @Test
    fun monthFieldPatternChangeWithCustomTwoDigitYearBaseNeverTransposesPartialDigits() {
        val mmYy = MonthInputPattern.parse("MM/yy", twoDigitYearBase = 1900)
        val yyMm = MonthInputPattern.parse("yy/MM", twoDigitYearBase = 1900)
        val mmDotYy = MonthInputPattern.parse("MM.yy", twoDigitYearBase = 1900)

        val state = OrreryMonthFieldState("", mmYy, null, null)
        state.input("05")
        state.updatePattern(yyMm)
        assertEquals("", state.rawDigits, "MM/yy to yy/MM with base 1900 must clear partial input")

        state.input("05")
        state.updatePattern(mmYy)
        assertEquals("", state.rawDigits, "yy/MM to MM/yy with base 1900 must clear partial input")

        state.input("05")
        state.updatePattern(mmDotYy)
        assertEquals("05", state.rawDigits, "MM/yy to MM.yy with base 1900 keeps partial input")
    }

    @Test
    fun pickerYearRangeNeverReturnsEmptyRangeWhenBoundsAreInverted() {
        val state =
            dateState(
                min = LocalDate(2030, 1, 1),
                max = LocalDate(2025, 12, 31),
            )
        val range = pickerYearRange(state)
        assertFalse(range.isEmpty())
        assertEquals(2030..2030, range)
    }
}
