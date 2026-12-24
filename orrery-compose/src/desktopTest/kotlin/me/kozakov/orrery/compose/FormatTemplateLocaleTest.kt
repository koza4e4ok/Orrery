package me.kozakov.orrery.compose

import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Built-in texts keep Latin digits in a locale whose own digits differ, like the day cells. */
class FormatTemplateLocaleTest {
    private val hostLocale = Locale.getDefault()

    @BeforeTest
    fun useArabicDigits() {
        Locale.setDefault(Locale.forLanguageTag("ar-SA"))
        assertEquals("٣", "%d".format(3), "the test locale must have its own digits")
    }

    @AfterTest
    fun restoreLocale() {
        Locale.setDefault(hostLocale)
    }

    @Test
    fun templatesUseLatinDigits() {
        assertEquals("1990s", "%ds".formatTemplate(1990))
        assertEquals("Events: 3", "Events: %d".formatTemplate(3))
        assertEquals("Jul 1, level 2 of 4", "%1\$s, level %2\$d of %3\$d".formatTemplate("Jul 1", 2, 4))
    }
}
