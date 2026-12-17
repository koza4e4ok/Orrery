package me.kozakov.orrery.core

import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

@OptIn(ExperimentalOrreryApi::class)
class MonthInputPatternTest {
    private val dec2026 = YearMonth(2026, 12)

    @Test
    fun localePatternsNormalizeFormatAndRoundTrip() {
        val cases =
            listOf(
                Triple("M/y", "MM/yyyy", "12/2026"),
                Triple("MM.y", "MM.yyyy", "12.2026"),
                Triple("y/M", "yyyy/MM", "2026/12"),
                Triple("y年M月", "yyyy年MM月", "2026年12月"),
                Triple("LL/uuuu", "MM/yyyy", "12/2026"),
                Triple("MM/yy", "MM/yy", "12/26"),
                Triple("yyyy-MM", "yyyy-MM", "2026-12"),
            )
        for ((raw, normalized, formatted) in cases) {
            val pattern = MonthInputPattern.parse(raw)
            assertEquals(normalized, pattern.pattern, raw)
            assertEquals(formatted, pattern.format(dec2026), raw)
            val digits = pattern.extractDigits(formatted)
            assertEquals(pattern.maxDigits, digits.length, raw)
            assertEquals(formatted, pattern.formatDigits(digits), raw)
            assertEquals(dec2026, pattern.parse(digits), raw)
        }
    }

    @Test
    fun presetsAndDigitCounts() {
        assertEquals("MM/yyyy", MonthInputPattern.MmYyyy.pattern)
        assertEquals(6, MonthInputPattern.MmYyyy.maxDigits)
        assertEquals("MM/yy", MonthInputPattern.MmYy.pattern)
        assertEquals(4, MonthInputPattern.MmYy.maxDigits)
        assertEquals("yyyy-MM", MonthInputPattern.Iso.pattern)
        assertEquals("MM/YYYY", MonthInputPattern.MmYyyy.displayPlaceholder())
        assertEquals("MM/YY", MonthInputPattern.MmYy.displayPlaceholder())
    }

    @Test
    fun partialInput() {
        val pattern = MonthInputPattern.MmYyyy
        assertEquals("1", pattern.formatDigits("1"))
        assertEquals("12", pattern.formatDigits("12"))
        assertEquals("12/2", pattern.formatDigits("122"))
        assertEquals("12/2026", pattern.formatDigits("122026"))
        assertEquals("2026年1", MonthInputPattern.parse("y年M月").formatDigits("20261"))
        assertEquals("2026年12月", MonthInputPattern.parse("y年M月").formatDigits("202612"))
    }

    @Test
    fun parseIsStrict() {
        val pattern = MonthInputPattern.MmYyyy
        assertEquals(YearMonth(1, 1), pattern.parse("010001"))
        assertNull(pattern.parse("000001"))
        assertNull(pattern.parse("132026"))
        assertNull(pattern.parse("010000"))
        assertNull(pattern.parse("12202"))
        assertNull(pattern.parse("12/2026"))
    }

    @Test
    fun twoDigitYearWindow() {
        assertEquals(YearMonth(2026, 12), MonthInputPattern.MmYy.parse("1226"))
        assertEquals(YearMonth(2099, 1), MonthInputPattern.MmYy.parse("0199"))
        assertEquals(YearMonth(2000, 1), MonthInputPattern.MmYy.parse("0100"))

        val sliding = MonthInputPattern.parse("MM/yy", twoDigitYearBase = 1950)
        assertEquals(YearMonth(1960, 5), sliding.parse("0560"))
        assertEquals(YearMonth(2026, 5), sliding.parse("0526"))
        assertEquals(YearMonth(1950, 5), sliding.parse("0550"))
        assertEquals(YearMonth(2049, 5), sliding.parse("0549"))
        assertEquals("05/60", sliding.format(YearMonth(1960, 5)))
        assertFailsWith<IllegalArgumentException> { sliding.format(YearMonth(2050, 5)) }
        assertFailsWith<IllegalArgumentException> { MonthInputPattern.MmYy.format(YearMonth(1999, 12)) }

        assertEquals(9900, MonthInputPattern.parse("MM/yy", twoDigitYearBase = 20000).twoDigitYearBase)
        assertEquals(0, MonthInputPattern.parse("MM/yy", twoDigitYearBase = -5).twoDigitYearBase)
        // Year 0 cannot be entered.
        assertNull(MonthInputPattern.parse("MM/yy", twoDigitYearBase = 0).parse("0100"))
        assertEquals(YearMonth(99, 1), MonthInputPattern.parse("MM/yy", twoDigitYearBase = 0).parse("0199"))
    }

    @Test
    fun isoPasteConvertsToTheTargetOrder() {
        assertEquals("122026", MonthInputPattern.MmYyyy.extractDigits("2026-12"))
        assertEquals("1226", MonthInputPattern.MmYy.extractDigits(" 2026-12 "))
        assertEquals("202612", MonthInputPattern.Iso.extractDigits("2026-12"))
        // The year is outside the two-digit window, or the month is not real: in-order digits.
        assertEquals("1999", MonthInputPattern.MmYy.extractDigits("1999-12"))
        assertEquals("202613", MonthInputPattern.MmYyyy.extractDigits("2026-13"))
        assertEquals("202612", MonthInputPattern.MmYyyy.extractDigits("2026-12", allowIsoFallback = false))
        // Invisible format characters around the value (LRM, RLM, BOM, isolates) are ignored.
        assertEquals("122026", MonthInputPattern.MmYyyy.extractDigits("\u200E2026-12"))
        assertEquals("1226", MonthInputPattern.MmYy.extractDigits("\uFEFF2026-12\u200F"))
        assertEquals("202612", MonthInputPattern.Iso.extractDigits("\u2067 2026-12 \u2069"))
    }

    @Test
    fun isoPasteAtTheTwoDigitYearWindowEdges() {
        val sliding = MonthInputPattern.parse("MM/yy", twoDigitYearBase = 1950)
        assertEquals("0150", sliding.extractDigits("1950-01"))
        assertEquals(YearMonth(1950, 1), sliding.parse(sliding.extractDigits("1950-01")))
        assertEquals("1249", sliding.extractDigits("2049-12"))
        assertEquals(YearMonth(2049, 12), sliding.parse(sliding.extractDigits("2049-12")))
        // Just outside the window: in-order digits.
        assertEquals("2050", sliding.extractDigits("2050-01"))
        assertEquals("1949", sliding.extractDigits("1949-12"))
    }

    @Test
    fun formatRejectsYearsOutsideTheInputRange() {
        assertEquals("01/0001", MonthInputPattern.MmYyyy.format(YearMonth(1, 1)))
        assertEquals("12/9999", MonthInputPattern.MmYyyy.format(YearMonth(9999, 12)))
        for (pattern in listOf(MonthInputPattern.MmYyyy, MonthInputPattern.Iso)) {
            assertFailsWith<IllegalArgumentException> { pattern.format(YearMonth(0, 1)) }
            assertFailsWith<IllegalArgumentException> { pattern.format(YearMonth(10000, 1)) }
        }
    }

    @Test
    fun formatDigitsSanitizesForeignInput() {
        val pattern = MonthInputPattern.MmYyyy
        assertEquals("12", pattern.formatDigits("a1b2"))
        assertEquals("12/3", pattern.formatDigits("a1b2c3"))
        assertEquals("12/2026", pattern.formatDigits("1220269999"))
        assertEquals("12/2026", pattern.formatDigits("１２２０２６"))
        assertEquals("12/2026", pattern.formatDigits("١٢٢٠٢٦"))
        assertEquals("12/2026", pattern.formatDigits("1\u202E2/2026"))
        // No ISO conversion here, unlike extractDigits.
        assertEquals("20/2612", pattern.formatDigits("2026-12"))
        assertEquals("", pattern.formatDigits("x".repeat(1_000_000) + "122026"))
    }

    @Test
    fun parseRejectsNonAsciiDigits() {
        assertNull(MonthInputPattern.MmYyyy.parse("１２２０２６"))
        assertNull(MonthInputPattern.MmYyyy.parse("١٢٢٠٢٦"))
        assertNull(MonthInputPattern.MmYyyy.parse("१२२०२६"))
        assertNull(MonthInputPattern.MmYy.parse("１２２６"))
        assertEquals(YearMonth(2026, 12), MonthInputPattern.MmYyyy.parse("122026"))
    }

    @Test
    fun apostropheOnlyLiteralsRoundTrip() {
        val cases =
            listOf(
                Triple("MM''yy", "MM''yy", "12'26"),
                Triple("MM''yyyy", "MM''yyyy", "12'2026"),
                Triple("yyyy''''MM", "yyyy''''MM", "2026''12"),
                Triple("''MM/yy", "''MM/yy", "'12/26"),
            )
        for ((raw, normalized, formatted) in cases) {
            val pattern = MonthInputPattern.parse(raw)
            assertEquals(normalized, pattern.pattern, raw)
            assertEquals(pattern, MonthInputPattern.parse(pattern.pattern), raw)
            assertEquals(formatted, pattern.format(dec2026), raw)
            assertEquals(formatted, MonthInputPattern.parse(pattern.pattern).format(dec2026), raw)
            assertEquals(dec2026, pattern.parse(pattern.extractDigits(formatted)), raw)
        }
    }

    @Test
    fun invalidPatternsAreRejected() {
        val invalid =
            listOf("MM", "yyyy", "dd/MM/yyyy", "MM/yyyyy", "MMM yyyy", "MM/yy/MM", "MM\u202E/yyyy", "MM/yyyy0")
        for (pattern in invalid) {
            assertNull(MonthInputPattern.parseOrNull(pattern), pattern)
            assertFailsWith<IllegalArgumentException>(pattern) { MonthInputPattern.parse(pattern) }
        }
    }

    @Test
    fun equalityAndToString() {
        assertEquals(MonthInputPattern.parse("M/y"), MonthInputPattern.MmYyyy)
        assertEquals(MonthInputPattern.parse("M/y").hashCode(), MonthInputPattern.MmYyyy.hashCode())
        assertNotEquals(MonthInputPattern.parse("MM/yy", 1950), MonthInputPattern.MmYy)
        assertEquals("MonthInputPattern(pattern=MM/yy, twoDigitYearBase=2000)", MonthInputPattern.MmYy.toString())
    }
}
