package me.kozakov.orrery.core

import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Untrusted input (#198 design 3.3): huge pastes, bidi and control characters, non-ASCII digits. */
@OptIn(ExperimentalOrreryApi::class)
class InputAdversarialTest {
    private val eu = DateInputPattern.European
    private val megabyte = 1 shl 20

    @Test
    fun megabytePastesAreBounded() {
        val digits = "1".repeat(megabyte)
        assertEquals("11111111", eu.extractDigits(digits))
        assertEquals("111111", MonthInputPattern.MmYyyy.extractDigits(digits))
        assertEquals("", eu.extractDigits("x".repeat(megabyte) + "16122026"))
        // Too long to be an exact ISO paste: digits in order.
        assertEquals("20261216", eu.extractDigits("2026-12-16" + " ".repeat(megabyte)))
        assertEquals("11.11.1111", eu.formatDigits(digits))
        assertNull(eu.parse(digits))
        assertEquals(DateInputValidation.InvalidDate, validateDateInput(digits, eu))
        assertEquals(MonthInputValidation.InvalidMonth, validateMonthInput(digits, MonthInputPattern.MmYy))
        assertEquals(8, eu.displayToDigitOffset(megabyte, megabyte))
    }

    @Test
    fun onlyTheFirst64CharactersAreScanned() {
        assertEquals("", eu.extractDigits(" ".repeat(64) + "16122026"))
        assertEquals("1", eu.extractDigits(" ".repeat(63) + "16122026"))
        // An ISO date padded beyond the window is not converted.
        assertEquals("20261216", eu.extractDigits("2026-12-16" + " ".repeat(60)))
        assertEquals("16122026", eu.extractDigits("2026-12-16" + " ".repeat(54)))
    }

    @Test
    fun bidiAndControlCharactersAreDropped() {
        val hostile = "\u202E16\u2066.\u200F12\u061C.\u202A2026\u2069"
        assertEquals("16122026", eu.extractDigits(hostile))
        assertEquals("16122026", eu.extractDigits("\u0000 1\u00076\n12\t2026\u007F"))
        val shown = eu.formatDigits(hostile)
        assertEquals("16.12.2026", shown)
        assertTrue(shown.none { isForbiddenPatternChar(it) })
    }

    @Test
    fun unicodeDigitsBecomeAscii() {
        assertEquals("16122026", eu.extractDigits("１６.１２.２０２６"))
        assertEquals("16122026", eu.extractDigits("١٦/١٢/٢٠٢٦"))
        assertEquals("16122026", eu.extractDigits("۱۶.۱۲.۲۰۲۶"))
        assertEquals("16122026", eu.extractDigits("१६.१२.२०२६"))
        // Not decimal digits: superscripts, circled digits, Roman numerals.
        assertEquals("", eu.extractDigits("²③Ⅻ"))
        // Supplementary-plane digits (mathematical bold) are surrogate pairs and are skipped.
        assertEquals("", eu.extractDigits("\uD835\uDFCF\uD835\uDFD0"))
        for (c in eu.extractDigits("١٢٣٤٥٦٧٨")) assertTrue(c in '0'..'9')
    }

    @Test
    fun parseAndValidationNeverThrow() {
        val samples =
            listOf(
                "",
                "0",
                "99999999",
                "00000000",
                "9999",
                "\u0000".repeat(8),
                "-1-1-1-1",
                "+1234567",
                "١٢٣٤٥٦٧٨",
                "ab",
                "\uD800",
            )
        for (s in samples) {
            eu.parse(s)
            eu.formatDigits(s)
            eu.extractDigits(s)
            validateDateInput(s, eu)
            MonthInputPattern.MmYy.parse(s)
            validateMonthInput(s, MonthInputPattern.MmYyyy)
        }
    }
}
