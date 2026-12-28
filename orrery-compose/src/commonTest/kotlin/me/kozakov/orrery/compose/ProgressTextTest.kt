package me.kozakov.orrery.compose

import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressTextTest {
    @Test
    fun percentageAndPercentSignAreReplaced() {
        assertEquals("Progress: 40%", progressText("Progress: %1\$d%%", 40))
        assertEquals("40 % erledigt", progressText("%1\$d %% erledigt", 40))
        assertEquals("40%", progressText("%d%%", 40))
        assertEquals("%40", progressText("%%%1\$d", 40))
    }

    @Test
    fun strayPercentSignsStay() {
        assertEquals("40% done", progressText("%1\$d% done", 40))
        assertEquals("40%done", progressText("%1\$d%done", 40))
        assertEquals("40%", progressText("%1\$d%", 40))
        assertEquals("% 40", progressText("% %1\$d", 40))
    }

    @Test
    fun unknownSpecifiersStay() {
        assertEquals("40 of %2\$d", progressText("%1\$d of %2\$d", 40))
        assertEquals("%s %x %1\$s", progressText("%s %x %1\$s", 40))
        assertEquals("Done", progressText("Done", 40))
        assertEquals("", progressText("", 40))
    }
}
