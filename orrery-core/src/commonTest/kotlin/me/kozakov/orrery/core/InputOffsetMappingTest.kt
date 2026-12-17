package me.kozakov.orrery.core

import me.kozakov.orrery.ExperimentalOrreryApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Cursor mapping must be total, monotonic and consistent with formatDigits for Compose OffsetMapping. */
@OptIn(ExperimentalOrreryApi::class)
class InputOffsetMappingTest {
    private val datePatterns =
        listOf(
            "MM/dd/yyyy",
            "dd.MM.yyyy",
            "dd/MM/yyyy",
            "yyyy/MM/dd",
            "yyyy年MM月dd日",
            "dd.MM.yyyy 'р.'",
            "'Date: 'dd' / 'MM' / 'yyyy",
            "yyyyMMdd",
        ).map { DateInputPattern.parse(it) }

    private val monthPatterns =
        listOf("MM/yyyy", "MM/yy", "yyyy-MM", "yyyy年MM月", "'exp. 'MM' / 'yy")
            .map { MonthInputPattern.parse(it) }

    private class Mapper(
        val name: String,
        val maxDigits: Int,
        val format: (String) -> String,
        val toDisplay: (Int, Int) -> Int,
        val toDigit: (Int, Int) -> Int,
    )

    private val mappers =
        datePatterns.map {
            Mapper(it.pattern, it.maxDigits, it::formatDigits, it::digitToDisplayOffset, it::displayToDigitOffset)
        } +
            monthPatterns.map {
                Mapper(it.pattern, it.maxDigits, it::formatDigits, it::digitToDisplayOffset, it::displayToDigitOffset)
            }

    @Test
    fun digitToDisplayIsMonotonicAndPointsAtTheDigit() {
        for (m in mappers) {
            for (n in 0..m.maxDigits) {
                val digits = "73961548".take(n)
                val display = m.format(digits)
                var previous = -1
                for (k in 0..n) {
                    val offset = m.toDisplay(n, k)
                    val where = "${m.name} n=$n k=$k"
                    assertTrue(offset in 0..display.length, where)
                    assertTrue(offset > previous, where)
                    if (k < n) assertEquals(digits[k], display[offset], where)
                    if (k == n && n > 0) assertEquals(digits[n - 1], display[offset - 1], where)
                    assertEquals(k, m.toDigit(n, offset), where)
                    previous = offset
                }
            }
        }
    }

    @Test
    fun displayToDigitCountsDigitsBeforeTheOffsetAndIsMonotonic() {
        for (m in mappers) {
            for (n in 0..m.maxDigits) {
                val display = m.format("73961548".take(n))
                var previous = 0
                for (offset in 0..display.length) {
                    val where = "${m.name} n=$n offset=$offset"
                    val digitsBefore = display.take(offset).count { it in '0'..'9' }
                    val mapped = m.toDigit(n, offset)
                    assertEquals(digitsBefore, mapped, where)
                    assertTrue(mapped >= previous, where)
                    previous = mapped
                }
            }
        }
    }

    @Test
    fun outOfRangeArgumentsAreClamped() {
        for (m in mappers) {
            for (n in listOf(Int.MIN_VALUE, -1, 0, 3, m.maxDigits, m.maxDigits + 1, Int.MAX_VALUE)) {
                val length = n.coerceIn(0, m.maxDigits)
                val displayLength = m.format("73961548".take(length)).length
                for (offset in listOf(Int.MIN_VALUE, -1, 0, 1, 100, Int.MAX_VALUE)) {
                    val where = "${m.name} n=$n offset=$offset"
                    assertTrue(m.toDisplay(n, offset) in 0..displayLength, where)
                    assertTrue(m.toDigit(n, offset) in 0..length, where)
                }
            }
        }
    }

    @Test
    fun cursorSitsAfterASeparatorBeforeTheNextDigit() {
        val us = DateInputPattern.Us
        // "12/16/2026": digit 2 ('1' of the day) is at display index 3, after the slash.
        assertEquals(3, us.digitToDisplayOffset(8, 2))
        // With only two digits the slash is not shown, so the end is index 2.
        assertEquals(2, us.digitToDisplayOffset(2, 2))
        // Display offsets 2 and 3 both have two digits before them.
        assertEquals(2, us.displayToDigitOffset(8, 2))
        assertEquals(2, us.displayToDigitOffset(8, 3))
        // The end of a complete CJK date is before the trailing literal; after it maps to all digits.
        val cjk = DateInputPattern.parse("yyyy年MM月dd日")
        assertEquals(10, cjk.digitToDisplayOffset(8, 8))
        assertEquals(8, cjk.displayToDigitOffset(8, 11))
    }
}
