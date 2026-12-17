package me.kozakov.orrery.core

import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalOrreryApi::class)
class DateInputPatternTest {
    private val dec16 = LocalDate(2026, 12, 16)

    /** Raw pattern as a platform may report it for each shipped language, and its normalized form. */
    private val localePatterns =
        listOf(
            // en-US: java.time SHORT
            Triple("M/d/yy", "MM/dd/yyyy", "12/16/2026"),
            // uk: dotted, with the year abbreviation suffix of the long form
            Triple("dd.MM.yy 'р.'", "dd.MM.yyyy р.", "16.12.2026 р."),
            // de
            Triple("dd.MM.yy", "dd.MM.yyyy", "16.12.2026"),
            // es
            Triple("d/M/yy", "dd/MM/yyyy", "16/12/2026"),
            // zh-CN: yyyyMMdd skeleton
            Triple("y/M/d", "yyyy/MM/dd", "2026/12/16"),
            // ja: yyyyMMdd skeleton
            Triple("y/MM/dd", "yyyy/MM/dd", "2026/12/16"),
            // zh / ja with CJK literals, unquoted and quoted
            Triple("y年M月d日", "yyyy年MM月dd日", "2026年12月16日"),
            Triple("yyyy'年'MM'月'dd'日'", "yyyy年MM月dd日", "2026年12月16日"),
        )

    @Test
    fun localePatternsNormalizeFormatAndRoundTrip() {
        for ((raw, normalized, formatted) in localePatterns) {
            val pattern = DateInputPattern.parse(raw)
            assertEquals(normalized, pattern.pattern, raw)
            assertEquals(8, pattern.maxDigits, raw)
            assertEquals(formatted, pattern.format(dec16), raw)
            val digits = pattern.extractDigits(formatted)
            assertEquals(8, digits.length, raw)
            assertEquals(formatted, pattern.formatDigits(digits), raw)
            assertEquals(dec16, pattern.parse(digits), raw)
            assertEquals(pattern, DateInputPattern.parse(pattern.pattern), raw)
        }
    }

    @Test
    fun presets() {
        assertEquals("yyyy-MM-dd", DateInputPattern.Iso.pattern)
        assertEquals("MM/dd/yyyy", DateInputPattern.Us.pattern)
        assertEquals("dd.MM.yyyy", DateInputPattern.European.pattern)
        assertEquals("dd/MM/yyyy", DateInputPattern.SlashDmy.pattern)
        assertEquals("yyyy/MM/dd", DateInputPattern.Japanese.pattern)
        assertEquals("2026-12-16", DateInputPattern.Iso.format(dec16))
        assertEquals(DateInputPattern.Us, DateInputPattern.parse("M/d/y"))
    }

    @Test
    fun partialInputNeverEndsInASeparator() {
        val us = DateInputPattern.Us
        assertEquals("", us.formatDigits(""))
        assertEquals("1", us.formatDigits("1"))
        assertEquals("12", us.formatDigits("12"))
        assertEquals("12/1", us.formatDigits("121"))
        assertEquals("12/16", us.formatDigits("1216"))
        assertEquals("12/16/2", us.formatDigits("12162"))
        assertEquals("12/16/2026", us.formatDigits("12162026"))

        val cjk = DateInputPattern.parse("yyyy年MM月dd日")
        assertEquals("2026", cjk.formatDigits("2026"))
        assertEquals("2026年1", cjk.formatDigits("20261"))
        assertEquals("2026年12月1", cjk.formatDigits("2026121"))
        assertEquals("2026年12月16日", cjk.formatDigits("20261216"))
    }

    @Test
    fun leadingAndMultiCharacterLiterals() {
        val pattern = DateInputPattern.parse("'Date: 'dd' / 'MM' / 'yyyy")
        assertEquals("'Date: 'dd / MM / yyyy", pattern.pattern)
        assertEquals("", pattern.formatDigits(""))
        assertEquals("Date: 1", pattern.formatDigits("1"))
        assertEquals("Date: 16 / 1", pattern.formatDigits("161"))
        assertEquals("Date: 16 / 12 / 2026", pattern.format(dec16))
        assertEquals("o'clock 16.12.2026", DateInputPattern.parse("'o''clock' dd.MM.yyyy").format(dec16))
        assertEquals("'o''clock 'dd.MM.yyyy", DateInputPattern.parse("'o''clock' dd.MM.yyyy").pattern)
    }

    @Test
    fun placeholder() {
        assertEquals("DD.MM.YYYY", DateInputPattern.European.displayPlaceholder())
        assertEquals("MM/DD/YYYY", DateInputPattern.Us.displayPlaceholder())
        assertEquals("YYYY年MM月DD日", DateInputPattern.parse("y年M月d日").displayPlaceholder())
        val ukrainian = mapOf("dd" to "ДД", "MM" to "ММ", "yyyy" to "РРРР")
        assertEquals("ДД.ММ.РРРР", DateInputPattern.European.displayPlaceholder { ukrainian.getValue(it) })
    }

    @Test
    fun formatPadsYearsAndRejectsUnrepresentableYears() {
        assertEquals("05.07.0987", DateInputPattern.European.format(LocalDate(987, 7, 5)))
        assertEquals("01.01.0001", DateInputPattern.European.format(LocalDate(1, 1, 1)))
        assertEquals("31.12.9999", DateInputPattern.European.format(LocalDate(9999, 12, 31)))
        assertFailsWith<IllegalArgumentException> { DateInputPattern.European.format(LocalDate(0, 1, 1)) }
        assertFailsWith<IllegalArgumentException> { DateInputPattern.European.format(LocalDate(10000, 1, 1)) }
    }

    @Test
    fun parseIsStrict() {
        val eu = DateInputPattern.European
        assertEquals(LocalDate(2024, 2, 29), eu.parse("29022024"))
        assertEquals(LocalDate(2000, 2, 29), eu.parse("29022000"))
        assertNull(eu.parse("29022025"))
        assertNull(eu.parse("29021900"))
        assertNull(eu.parse("30022024"))
        assertNull(eu.parse("31042026"))
        assertNull(eu.parse("01002026"))
        assertNull(eu.parse("01132026"))
        assertNull(eu.parse("00122026"))
        assertNull(eu.parse("32122026"))
        assertNull(eu.parse("01010000"))
        assertNull(eu.parse("1612202"))
        assertNull(eu.parse("161220261"))
        assertNull(eu.parse("16.12.2026"))
        assertNull(eu.parse("１６１２２０２６"))
        assertNull(eu.parse(""))
    }

    @Test
    fun parseAgreesWithKotlinxDatetimeIncludingLeapYears() {
        val eu = DateInputPattern.European
        for (year in listOf(1, 4, 100, 1900, 2000, 2023, 2024, 2100, 2400, 9999)) {
            for (month in 0..13) {
                for (day in 0..32) {
                    val expected = runCatching { LocalDate(year, month, day) }.getOrNull()
                    val digits =
                        day.toString().padStart(2, '0') + month.toString().padStart(2, '0') +
                            year.toString().padStart(4, '0')
                    assertEquals(expected, eu.parse(digits), digits)
                }
            }
        }
    }

    @Test
    fun invalidPatternsAreRejected() {
        val invalid =
            listOf(
                "",
                "dd.MM",
                "dd.MM.yyyy.dd",
                "dd.MM.yyyy.MM",
                "dd.MMM.yyyy",
                "ddd.MM.yyyy",
                "dd.MM.yyyyy",
                "dd.MM.yyyy'",
                "EEE dd.MM.yyyy",
                "dd.MM.yyyy G",
                "dd.MM.yyyy1",
                "dd.MM.yyyy '١'",
                "dd\u202E.MM.yyyy",
                "dd.\u2066MM.yyyy",
                "dd.MM.yyyy\u200F",
                "dd.MM.yyyy\u061C",
                "dd\u0000.MM.yyyy",
                "dd\n.MM.yyyy",
                "dd.MM.yyyy\u007F",
                "dd.MM.yyyy\u0085",
                "dd.MM.yyyy" + " ".repeat(55),
            )
        for (pattern in invalid) {
            assertNull(DateInputPattern.parseOrNull(pattern), pattern)
            assertFailsWith<IllegalArgumentException>(pattern) { DateInputPattern.parse(pattern) }
        }
        // The length cap is 64: exactly 64 characters is still fine.
        assertTrue(DateInputPattern.parseOrNull("dd.MM.yyyy" + " ".repeat(54)) != null)
    }

    @Test
    fun equalityAndToString() {
        assertEquals(DateInputPattern.parse("d.M.y"), DateInputPattern.European)
        assertEquals(DateInputPattern.parse("d.M.y").hashCode(), DateInputPattern.European.hashCode())
        assertNotEquals(DateInputPattern.SlashDmy, DateInputPattern.European)
        assertEquals("DateInputPattern(pattern=dd.MM.yyyy)", DateInputPattern.European.toString())
    }

    @Test
    fun extractDigitsKeepsOrderAndStopsAtEightDigits() {
        val eu = DateInputPattern.European
        assertEquals("", eu.extractDigits(""))
        assertEquals("1612", eu.extractDigits("16.12"))
        assertEquals("16122026", eu.extractDigits("16.12.2026"))
        assertEquals("16122026", eu.extractDigits("16 12 2026 99"))
        assertEquals("16122026", eu.extractDigits("abc16x12y2026"))
    }

    @Test
    fun isoPasteConvertsToTheTargetOrder() {
        assertEquals("16122026", DateInputPattern.European.extractDigits("2026-12-16"))
        assertEquals("12162026", DateInputPattern.Us.extractDigits("2026-12-16"))
        assertEquals("16122026", DateInputPattern.SlashDmy.extractDigits("  2026-12-16\n"))
        assertEquals("20261216", DateInputPattern.Iso.extractDigits("2026-12-16"))
        assertEquals("20261216", DateInputPattern.Japanese.extractDigits("2026-12-16"))
        assertEquals("20261216", DateInputPattern.parse("y年M月d日").extractDigits("2026-12-16"))
        assertEquals("16122026", DateInputPattern.European.extractDigits("２０２６-１２-１６"))
        assertEquals("29022024", DateInputPattern.European.extractDigits("2024-02-29"))
    }

    @Test
    fun nonExactIsoFallsBackToInOrderDigits() {
        val eu = DateInputPattern.European
        // Not a real date: no conversion, the digits are kept in order.
        assertEquals("20250229", eu.extractDigits("2025-02-29"))
        assertEquals("20261316", eu.extractDigits("2026-13-16"))
        // Not exactly a date.
        assertEquals("20261216", eu.extractDigits("2026-12-16T10:00"))
        assertEquals("20261216", eu.extractDigits("2026/12/16"))
        assertEquals("20261216", eu.extractDigits("x2026-12-16"))
        assertEquals("2026121", eu.extractDigits("2026-12-1"))
        // Fallback switched off.
        assertEquals("20261216", eu.extractDigits("2026-12-16", allowIsoFallback = false))
    }

    @Test
    fun formatDigitsSanitizesForeignInput() {
        val eu = DateInputPattern.European
        assertEquals("12", eu.formatDigits("a1b2"))
        assertEquals("12.3", eu.formatDigits("a1b2c3"))
        assertEquals("16.12.2026", eu.formatDigits("161220269999"))
        assertEquals("16.12.2026", eu.formatDigits("１６１２２０２６"))
    }

    @Test
    fun apostropheOnlyLiteralsRoundTrip() {
        val cases =
            listOf(
                Triple("dd''MM''yyyy", "dd''MM''yyyy", "16'12'2026"),
                Triple("yyyy''''MM''dd", "yyyy''''MM''dd", "2026''12'16"),
                Triple("''dd.MM.yyyy''", "''dd.MM.yyyy''", "'16.12.2026'"),
                Triple("dd'''x'MM.yyyy", "dd'''x'MM.yyyy", "16'x12.2026"),
            )
        for ((raw, normalized, formatted) in cases) {
            val pattern = DateInputPattern.parse(raw)
            assertEquals(normalized, pattern.pattern, raw)
            assertEquals(pattern, DateInputPattern.parse(pattern.pattern), raw)
            assertEquals(formatted, pattern.format(dec16), raw)
            assertEquals(formatted, DateInputPattern.parse(pattern.pattern).format(dec16), raw)
            assertEquals(dec16, pattern.parse(pattern.extractDigits(formatted)), raw)
        }
    }

    @Test
    fun isoPasteIgnoresInvisibleFormatCharactersAround() {
        val eu = DateInputPattern.European
        assertEquals("16122026", eu.extractDigits("\u200E2026-12-16"))
        assertEquals("16122026", eu.extractDigits("\u200F2026-12-16\u200F"))
        assertEquals("16122026", eu.extractDigits("\uFEFF2026-12-16"))
        assertEquals("16122026", eu.extractDigits("\u2068 2026-12-16 \u2069"))
        assertEquals("16122026", eu.extractDigits("\u202B\u061C2026-12-16\u202C"))
        assertEquals("12162026", DateInputPattern.Us.extractDigits("\u200B2026-12-16\u2060"))
        // Only the edges are stripped: a mark inside the value is not an exact ISO date.
        assertEquals("20261216", eu.extractDigits("2026-\u200E12-16"))
    }
}
