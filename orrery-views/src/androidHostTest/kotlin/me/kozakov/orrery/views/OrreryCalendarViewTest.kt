package me.kozakov.orrery.views

import android.content.Context
import android.os.Bundle
import android.os.Parcel
import android.os.Parcelable
import android.util.SparseArray
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.core.Selection
import me.kozakov.orrery.core.SelectionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** View-level behaviour that needs no composition: XML attributes, validation and saved state. */
@RunWith(AndroidJUnit4::class)
class OrreryCalendarViewTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun view(vararg attrs: Pair<Int, String>): OrreryCalendarView {
        val builder = Robolectric.buildAttributeSet()
        attrs.forEach { (id, value) -> builder.addAttribute(id, value) }
        return OrreryCalendarView(context, builder.build())
    }

    @Test
    fun defaultsWithoutAttributes() {
        val view = OrreryCalendarView(context)
        assertEquals(OrrerySelectionMode.Single, view.selectionMode)
        assertEquals(OrreryFirstDayOfWeek.Locale, view.firstDayOfWeek)
        assertEquals(OrreryStylePreset.MaterialCircle, view.stylePreset)
        assertNull(view.density)
        assertNull(view.minDate)
        assertNull(view.maxDate)
        assertEquals(1, view.minRangeDays)
        assertNull(view.maxRangeDays)
        assertTrue(view.showHeader)
        assertTrue(view.showTodayButton)
        assertFalse(view.showWeekNumbers)
        assertTrue(view.showOutDates)
        assertTrue(view.scrollEnabled)
        assertEquals(Selection.Empty, view.selection)
    }

    @Test
    fun xmlAttributesAreRead() {
        val view =
            view(
                R.attr.orrerySelectionMode to "range",
                R.attr.orreryFirstDayOfWeek to "sunday",
                R.attr.orreryMinDate to "2026-07-01",
                R.attr.orreryMaxDate to "2026-12-31",
                R.attr.orreryMinRangeDays to "2",
                R.attr.orreryMaxRangeDays to "14",
                R.attr.orreryStylePreset to "borderedCard",
                R.attr.orreryDensity to "compact",
                R.attr.orreryShowHeader to "false",
                R.attr.orreryShowTodayButton to "false",
                R.attr.orreryShowWeekNumbers to "true",
                R.attr.orreryShowOutDates to "false",
                R.attr.orreryScrollEnabled to "false",
                R.attr.orreryAllowClear to "true",
            )
        assertEquals(OrrerySelectionMode.Range, view.selectionMode)
        assertEquals(OrreryFirstDayOfWeek.Sunday, view.firstDayOfWeek)
        assertEquals(LocalDate(2026, 7, 1), view.minDate)
        assertEquals(LocalDate(2026, 12, 31), view.maxDate)
        assertEquals(2, view.minRangeDays)
        assertEquals(14, view.maxRangeDays)
        assertEquals(OrreryStylePreset.BorderedCard, view.stylePreset)
        assertEquals(OrreryDensity.Compact, view.density)
        assertFalse(view.showHeader)
        assertFalse(view.showTodayButton)
        assertTrue(view.showWeekNumbers)
        assertFalse(view.showOutDates)
        assertFalse(view.scrollEnabled)
        assertTrue(view.allowClear)
    }

    @Test
    fun todayButtonXmlAttributeAloneTurnsItOff() {
        val view = view(R.attr.orreryShowTodayButton to "false")
        assertFalse(view.showTodayButton)
        assertTrue(view.showHeader)
        assertTrue(view(R.attr.orreryShowTodayButton to "true").showTodayButton)
    }

    @Test
    fun malformedXmlDateNamesTheAttribute() {
        val error =
            assertThrows(IllegalArgumentException::class.java) {
                view(R.attr.orreryMaxDate to "2026-7-1")
            }
        assertTrue(error.message, error.message!!.contains("orreryMaxDate"))
    }

    @Test
    fun isoDateParsingIsStrict() {
        assertEquals(LocalDate(2026, 2, 28), parseIsoDate("2026-02-28", "orreryMinDate"))
        val malformed = listOf("2026-02-30", "2026/02/28", "28.02.2026", "2026-02-28T00:00", " 2026-02-28", "")
        malformed.forEach { bad ->
            assertThrows(bad, IllegalArgumentException::class.java) { parseIsoDate(bad, "orreryMinDate") }
        }
    }

    @Test
    fun minAfterMaxInXmlFails() {
        assertThrows(IllegalArgumentException::class.java) {
            view(R.attr.orreryMinDate to "2026-08-01", R.attr.orreryMaxDate to "2026-07-01")
        }
    }

    @Test
    fun invalidXmlRangeAndCountValuesFailLikeTheSetters() {
        val invalid =
            listOf(
                arrayOf(R.attr.orreryMinRangeDays to "5", R.attr.orreryMaxRangeDays to "3"),
                arrayOf(R.attr.orreryMinRangeDays to "0"),
                arrayOf(R.attr.orreryMinRangeDays to "-2"),
                arrayOf(R.attr.orreryMaxRangeDays to "0"),
                arrayOf(R.attr.orreryMaxRangeDays to "-1"),
                arrayOf(R.attr.orreryMaxSelectedDays to "0"),
                arrayOf(R.attr.orreryMaxSelectedDays to "-3"),
            )
        invalid.forEach { attrs ->
            val label =
                attrs.joinToString { (id, value) ->
                    "${context.resources.getResourceEntryName(id)}=$value"
                }
            val error = assertThrows(label, IllegalArgumentException::class.java) { view(*attrs) }
            assertTrue(error.message, error.message!!.startsWith("OrreryCalendarView XML attributes:"))
        }
    }

    @Test
    fun programmaticSelectionIsValidatedAndReported() {
        val view = OrreryCalendarView(context)
        view.setDateRange(LocalDate(2026, 7, 1), LocalDate(2026, 7, 31))
        val changes = mutableListOf<Selection>()
        val rejections = mutableListOf<SelectionEvent>()
        view.onSelectionChangedListener = OrreryCalendarView.OnSelectionChangedListener { _, s -> changes += s }
        view.onSelectionRejectedListener = OrreryCalendarView.OnSelectionRejectedListener { _, e -> rejections += e }

        view.selection = Selection(single = LocalDate(2026, 7, 8))
        view.selection = Selection(single = LocalDate(2026, 9, 1))

        assertEquals(Selection(single = LocalDate(2026, 7, 8)), view.selection)
        assertEquals(listOf(Selection(single = LocalDate(2026, 7, 8))), changes)
        assertEquals(1, rejections.size)
        assertTrue(rejections.single() is SelectionEvent.OutOfRange)
    }

    @Test
    fun selectDateActsLikeATapInRangeMode() {
        val view = OrreryCalendarView(context)
        view.selectionMode = OrrerySelectionMode.Range
        view.selectDate(2026, 7, 8)
        view.selectDate(2026, 7, 12)
        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 12), view.selection.range)
    }

    @Test
    fun changingModeOrBoundsDropsSelectionsThatNoLongerFit() {
        val view = OrreryCalendarView(context)
        view.selectDate(2026, 7, 8)
        view.setMaxDate(2026, 7, 31)
        assertEquals(LocalDate(2026, 7, 8), view.selection.single)
        view.setMinDate(2026, 7, 10)
        assertEquals(Selection.Empty, view.selection)

        view.selectDate(2026, 7, 20)
        view.selectionMode = OrrerySelectionMode.Range
        assertEquals(Selection.Empty, view.selection)
    }

    @Test
    fun invalidSettersThrowAndKeepTheOldValue() {
        val view = OrreryCalendarView(context)
        assertThrows(IllegalArgumentException::class.java) { view.minRangeDays = 0 }
        view.maxRangeDays = 5
        assertThrows(IllegalArgumentException::class.java) { view.minRangeDays = 6 }
        assertEquals(1, view.minRangeDays)
        view.setMaxDate(2026, 7, 1)
        assertThrows(IllegalArgumentException::class.java) { view.setMinDate(2026, 7, 2) }
        assertNull(view.minDate)
    }

    @Test
    fun selectionAndMonthSurviveSaveAndRestore() {
        val original = OrreryCalendarView(context).apply { id = 42 }
        original.selectionMode = OrrerySelectionMode.Multi
        original.selectDate(2026, 7, 8)
        original.selectDate(2026, 7, 9)
        val saved = SparseArray<Parcelable>()
        original.saveHierarchyState(saved)

        val restored = OrreryCalendarView(context).apply { id = 42 }
        restored.selectionMode = OrrerySelectionMode.Multi
        var notified = false
        restored.onSelectionChangedListener = OrreryCalendarView.OnSelectionChangedListener { _, _ -> notified = true }
        restored.restoreHierarchyState(saved)

        assertEquals(setOf(LocalDate(2026, 7, 8), LocalDate(2026, 7, 9)), restored.selection.multi)
        assertEquals(original.visibleYear, restored.visibleYear)
        assertEquals(original.visibleMonth, restored.visibleMonth)
        assertFalse(notified)
    }

    @Test
    fun savedStateSurvivesParcelMarshalling() {
        val original = OrreryCalendarView(context).apply { id = 5 }
        original.selectionMode = OrrerySelectionMode.Range
        original.selectDate(2026, 7, 8)
        original.selectDate(2026, 7, 12)
        val saved = SparseArray<Parcelable>()
        original.saveHierarchyState(saved)

        val parcel = Parcel.obtain()
        val bytes =
            try {
                parcel.writeBundle(saved.get(5) as Bundle)
                parcel.marshall()
            } finally {
                parcel.recycle()
            }
        val back = Parcel.obtain()
        val unmarshalled = SparseArray<Parcelable>()
        try {
            back.unmarshall(bytes, 0, bytes.size)
            back.setDataPosition(0)
            unmarshalled.put(5, back.readBundle(javaClass.classLoader))
        } finally {
            back.recycle()
        }

        val restored = OrreryCalendarView(context).apply { id = 5 }
        restored.selectionMode = OrrerySelectionMode.Range
        restored.restoreHierarchyState(unmarshalled)
        assertEquals(LocalDate(2026, 7, 8)..LocalDate(2026, 7, 12), restored.selection.range)
    }

    @Test
    fun restoredSelectionIsRevalidatedAgainstCurrentSettings() {
        val original = OrreryCalendarView(context).apply { id = 7 }
        original.selectDate(2026, 7, 8)
        val saved = SparseArray<Parcelable>()
        original.saveHierarchyState(saved)

        val restored = OrreryCalendarView(context).apply { id = 7 }
        restored.setMinDate(2026, 8, 1)
        restored.restoreHierarchyState(saved)
        assertEquals(Selection.Empty, restored.selection)
        assertTrue(restored.visibleYear * 12 + restored.visibleMonth >= 2026 * 12 + 8)
    }

    @Test
    fun corruptOrOversizedStateIsIgnored() {
        val tooMany = LongArray(SavedViewState.MAX_SAVED_DAYS + 1) { it.toLong() }
        val oversized = Bundle()
        oversized.putLongArray("orrery:multi", tooMany)
        assertNull(SavedViewState.readSelection(oversized))

        val outOfRange = Bundle()
        outOfRange.putLong("orrery:single", Long.MAX_VALUE)
        assertNull(SavedViewState.readSelection(outOfRange))

        // A saved range that no longer fits the mode is dropped, not thrown.
        val range = Bundle()
        range.putLong("orrery:rangeStart", LocalDate(2026, 7, 8).toEpochDays())
        range.putLong("orrery:rangeEnd", LocalDate(2026, 7, 9).toEpochDays())
        val saved = SavedViewState.readSelection(range)!!
        assertEquals(Selection.Empty, revalidate(saved, ViewConfig(OrrerySelectionMode.Single)))
        assertEquals(saved, revalidate(saved, ViewConfig(OrrerySelectionMode.Range)))

        val badMonth = Bundle()
        badMonth.putInt("orrery:year", 2026)
        badMonth.putInt("orrery:month", 13)
        assertNull(SavedViewState.readVisibleMonth(badMonth))

        val wrongTypes = Bundle()
        wrongTypes.putString("orrery:single", "2026-07-08")
        wrongTypes.putString("orrery:multi", "garbage")
        wrongTypes.putString("orrery:year", "x")
        SavedViewState.readSelection(wrongTypes)
        SavedViewState.readVisibleMonth(wrongTypes)

        val foreign = Bundle()
        foreign.putString("orrery:super", "not a parcelable")
        assertNull(SavedViewState.superState(foreign))
        assertEquals(Selection.Empty, SavedViewState.readSelection(Bundle()))
    }
}
