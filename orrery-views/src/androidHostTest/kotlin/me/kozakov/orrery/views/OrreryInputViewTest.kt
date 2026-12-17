@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import android.content.Context
import android.os.Bundle
import android.os.Parcel
import android.os.Parcelable
import android.util.AttributeSet
import android.util.SparseArray
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.core.DisabledDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.lang.reflect.Modifier

/**
 * View-level behaviour of OrreryDateInputView and OrreryMonthInputView that needs no
 * composition: XML attributes, the Kotlin/Java API and saved state (#198, design 5.2-5.4).
 */
@RunWith(AndroidJUnit4::class)
class OrreryInputViewTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun attrs(vararg attrs: Pair<Int, String>): AttributeSet {
        val builder = Robolectric.buildAttributeSet()
        attrs.forEach { (id, value) -> builder.addAttribute(id, value) }
        return builder.build()
    }

    private fun dateView(vararg attrs: Pair<Int, String>) = OrreryDateInputView(context, attrs(*attrs))

    private fun monthView(vararg attrs: Pair<Int, String>) = OrreryMonthInputView(context, attrs(*attrs))

    @Test
    fun defaultsWithoutAttributes() {
        val view = OrreryDateInputView(context)
        assertNull(view.date)
        assertNull(view.minDate)
        assertNull(view.maxDate)
        assertNull(view.pattern)
        assertNull(view.label)
        assertNull(view.externalError)
        assertTrue(view.showPickerButton)
        assertTrue(view.inputEnabled)
        assertEquals(OrreryFieldStyle.Outlined, view.fieldStyle)
        assertEquals(OrreryImeAction.Done, view.imeAction)
        assertFalse(view.isPickerOpen)
        assertEquals(DateInputValidation.Empty, view.validation)

        val month = OrreryMonthInputView(context)
        assertNull(month.month)
        assertNull(month.minMonth)
        assertTrue(month.showPickerButton)
        assertEquals(OrreryFieldStyle.Outlined, month.fieldStyle)
    }

    @Test
    fun dateXmlAttributesAreRead() {
        val view =
            dateView(
                R.attr.orreryLabel to "Birthday",
                R.attr.orreryPattern to "dd.MM.yyyy",
                R.attr.orreryMinDate to "2026-01-01",
                R.attr.orreryMaxDate to "2026-12-31",
                R.attr.orreryShowPickerButton to "false",
                R.attr.orreryFieldStyle to "filled",
                R.attr.orreryInputEnabled to "false",
                R.attr.orreryImeAction to "next",
            )
        assertEquals("Birthday", view.label)
        assertEquals("dd.MM.yyyy", view.pattern)
        assertEquals(LocalDate(2026, 1, 1), view.minDate)
        assertEquals(LocalDate(2026, 12, 31), view.maxDate)
        assertFalse(view.showPickerButton)
        assertEquals(OrreryFieldStyle.Filled, view.fieldStyle)
        assertFalse(view.inputEnabled)
        assertEquals(OrreryImeAction.Next, view.imeAction)
    }

    @Test
    fun monthXmlAttributesAreRead() {
        val view =
            monthView(
                R.attr.orreryPattern to "MM/yy",
                R.attr.orreryMinMonth to "2026-01",
                R.attr.orreryMaxMonth to "2030-12",
                R.attr.orreryImeAction to "unspecified",
            )
        assertEquals("MM/yy", view.pattern)
        assertEquals(YearMonth(2026, 1), view.minMonth)
        assertEquals(YearMonth(2030, 12), view.maxMonth)
        assertEquals(OrreryImeAction.Unspecified, view.imeAction)
    }

    @Test
    fun malformedXmlNamesTheAttribute() {
        val cases =
            listOf(
                "orreryMinDate" to { dateView(R.attr.orreryMinDate to "2026-7-8") },
                "orreryMaxDate" to { dateView(R.attr.orreryMaxDate to "08/07/2026") },
                "orreryPattern" to { dateView(R.attr.orreryPattern to "dd/MM") },
                "orreryMinMonth" to { monthView(R.attr.orreryMinMonth to "2026-13") },
                "orreryMaxMonth" to { monthView(R.attr.orreryMaxMonth to "2026/07") },
                "orreryPattern" to { monthView(R.attr.orreryPattern to "dd.MM.yyyy") },
            )
        for ((attribute, inflate) in cases) {
            val error = assertThrows(attribute, IllegalArgumentException::class.java) { inflate() }
            assertTrue("${error.message} names $attribute", error.message.orEmpty().contains(attribute))
        }
    }

    @Test
    fun minAfterMaxFails() {
        assertThrows(IllegalArgumentException::class.java) {
            dateView(R.attr.orreryMinDate to "2026-08-01", R.attr.orreryMaxDate to "2026-07-01")
        }
        assertThrows(IllegalArgumentException::class.java) {
            monthView(R.attr.orreryMinMonth to "2026-08", R.attr.orreryMaxMonth to "2026-07")
        }
        val view = OrreryDateInputView(context)
        view.setMaxDate(2026, 7, 1)
        assertThrows(IllegalArgumentException::class.java) { view.setMinDate(2026, 7, 2) }
        assertNull(view.minDate)
        assertThrows(IllegalArgumentException::class.java) { view.pattern = "yy" }
        assertNull(view.pattern)
    }

    @Test
    fun isoMonthParsingIsStrict() {
        assertEquals(YearMonth(2026, 7), parseIsoMonth("2026-07", "orreryMinMonth"))
        for (bad in listOf("2026-7", "26-07", "2026-00", "2026-07-01", " 2026-07", "")) {
            assertThrows(bad, IllegalArgumentException::class.java) { parseIsoMonth(bad, "orreryMinMonth") }
        }
    }

    @Test
    fun programmaticDateIsValidatedAndReported() {
        val view = OrreryDateInputView(context)
        val reported = mutableListOf<LocalDate?>()
        view.onDateChangedListener = OrreryDateInputView.OnDateChangedListener { _, date -> reported += date }
        view.setDate(2026, 7, 8)
        assertEquals(LocalDate(2026, 7, 8), view.date)
        view.setDate(2026, 7, 8)
        view.disabledDates = DisabledDates { dates(LocalDate(2026, 7, 8)) }
        assertNull(view.date)
        assertTrue(view.validation is DateInputValidation.Disabled)
        view.clear()
        assertEquals(listOf(LocalDate(2026, 7, 8), null), reported)
    }

    @Test
    fun outOfRangeMonthIsShownButReadsBackNull() {
        val view = OrreryMonthInputView(context)
        val reported = mutableListOf<YearMonth?>()
        view.onMonthChangedListener = OrreryMonthInputView.OnMonthChangedListener { _, month -> reported += month }
        view.setMonthRange(YearMonth(2026, 1), YearMonth(2026, 12))
        view.setMonth(2027, 3)
        assertNull(view.month)
        view.setMaxMonth(2027, 12)
        assertEquals(YearMonth(2027, 3), view.month)
        assertEquals(listOf<YearMonth?>(YearMonth(2027, 3)), reported)
    }

    @Test
    fun patternChangeKeepsACompleteDate() {
        val view = OrreryDateInputView(context)
        view.pattern = "dd.MM.yyyy"
        view.setDate(2026, 7, 8)
        view.pattern = "yyyy-MM-dd"
        assertEquals(LocalDate(2026, 7, 8), view.date)
        assertEquals("yyyy-MM-dd", view.pattern)
    }

    @Test
    fun pickerOpenFlagIsExposed() {
        val view = OrreryDateInputView(context)
        view.openPicker()
        assertTrue(view.isPickerOpen)
        view.dismissPicker()
        assertFalse(view.isPickerOpen)
    }

    /** What Java callers see: overloaded constructors, int overloads and SAM listener setters. */
    @Test
    fun javaInteropSignatures() {
        for (type in listOf(OrreryDateInputView::class.java, OrreryMonthInputView::class.java)) {
            type.getConstructor(Context::class.java)
            type.getConstructor(Context::class.java, AttributeSet::class.java)
            type.getConstructor(Context::class.java, AttributeSet::class.java, Int::class.javaPrimitiveType)
        }
        val date = OrreryDateInputView::class.java
        val int = Int::class.javaPrimitiveType
        date.getMethod("setDate", int, int, int)
        date.getMethod("setMinDate", int, int, int)
        date.getMethod("setMaxDate", int, int, int)
        date.getMethod("setDate", LocalDate::class.java)
        date.getMethod("getDate")
        date.getMethod("isPickerOpen")
        date.getMethod("setOnDateChangedListener", OrreryDateInputView.OnDateChangedListener::class.java)
        date.getMethod("setOnPickerClickListener", OrreryDateInputView.OnPickerClickListener::class.java)
        date.getMethod("setOnImeActionListener", OrreryDateInputView.OnImeActionListener::class.java)
        val month = OrreryMonthInputView::class.java
        month.getMethod("setMonth", int, int)
        month.getMethod("setMinMonth", int, int)
        month.getMethod("setMaxMonth", int, int)
        month.getMethod("setOnMonthChangedListener", OrreryMonthInputView.OnMonthChangedListener::class.java)
        for (listener in listOf(
            OrreryDateInputView.OnDateChangedListener::class.java,
            OrreryDateInputView.OnPickerClickListener::class.java,
            OrreryDateInputView.OnImeActionListener::class.java,
            OrreryMonthInputView.OnMonthChangedListener::class.java,
        )) {
            assertTrue(listener.isInterface)
            assertEquals(listener.name, 1, listener.methods.count { Modifier.isAbstract(it.modifiers) })
        }
        // The anonymous-class form a Java caller writes.
        val view = OrreryDateInputView(context)
        var seen: LocalDate? = null
        view.onDateChangedListener =
            object : OrreryDateInputView.OnDateChangedListener {
                override fun onDateChanged(
                    view: OrreryDateInputView,
                    date: LocalDate?,
                ) {
                    seen = date
                }
            }
        view.setDate(2026, 2, 28)
        assertEquals(LocalDate(2026, 2, 28), seen)
    }

    @Test
    fun inputSurvivesSaveAndRestoreWithoutNotifying() {
        val original = OrreryDateInputView(context).apply { id = 42 }
        original.setDate(2026, 7, 8)
        original.openPicker()
        val saved = SparseArray<Parcelable>()
        original.saveHierarchyState(saved)

        val restored = OrreryDateInputView(context).apply { id = 42 }
        var notified = false
        restored.onDateChangedListener = OrreryDateInputView.OnDateChangedListener { _, _ -> notified = true }
        restored.restoreHierarchyState(saved)
        assertEquals(LocalDate(2026, 7, 8), restored.date)
        assertTrue(restored.isPickerOpen)
        assertFalse(notified)
    }

    @Test
    fun partialMonthInputSurvivesParcelMarshalling() {
        val original = OrreryMonthInputView(context).apply { id = 5 }
        original.pattern = "MM/yyyy"
        original.setMonth(2026, 7)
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

        val restored = OrreryMonthInputView(context).apply { id = 5 }
        restored.pattern = "MM/yyyy"
        restored.restoreHierarchyState(unmarshalled)
        assertEquals(YearMonth(2026, 7), restored.month)
    }

    @Test
    fun restoredDateIsRevalidatedAgainstCurrentSettings() {
        val original = OrreryDateInputView(context).apply { id = 7 }
        original.setDate(2026, 7, 8)
        val saved = SparseArray<Parcelable>()
        original.saveHierarchyState(saved)

        val restored = OrreryDateInputView(context).apply { id = 7 }
        restored.setMinDate(2026, 8, 1)
        restored.restoreHierarchyState(saved)
        assertNull(restored.date)
        assertTrue(restored.validation is DateInputValidation.OutOfRange)
    }

    private fun View.savedState(): SparseArray<Parcelable> =
        SparseArray<Parcelable>().also { saveHierarchyState(it) }

    /** A locale change between save and restore (design 4.1): digits are never transposed. */
    @Test
    fun restoreUnderAnotherPatternKeepsTheDateAndClearsAPartialInput() {
        val original = OrreryDateInputView(context).apply { id = 11 }
        original.pattern = "MM/dd/yyyy"
        original.setDate(2026, 7, 8)
        val saved = original.savedState()

        val restored = OrreryDateInputView(context).apply { id = 11 }
        restored.pattern = "dd.MM.yyyy"
        restored.restoreHierarchyState(saved)
        assertEquals(LocalDate(2026, 7, 8), restored.date)

        val partial = OrreryDateInputView(context).apply { id = 12 }
        partial.pattern = "MM/dd/yyyy"
        val partialBundle = partial.savedState()
        (partialBundle.get(12) as Bundle).putString("orrery:digits", "0708")
        val partialRestored = OrreryDateInputView(context).apply { id = 12 }
        partialRestored.pattern = "dd.MM.yyyy"
        partialRestored.restoreHierarchyState(partialBundle)
        assertEquals(DateInputValidation.Empty, partialRestored.validation)
    }

    @Test
    fun monthRestoreUnderAnotherPatternKeepsTheMonth() {
        val original = OrreryMonthInputView(context).apply { id = 13 }
        original.pattern = "MM/yyyy"
        original.setMonth(2027, 3)
        val saved = original.savedState()

        val restored = OrreryMonthInputView(context).apply { id = 13 }
        restored.pattern = "yyyy-MM"
        restored.restoreHierarchyState(saved)
        assertEquals(YearMonth(2027, 3), restored.month)
    }

    @Test
    fun missingCorruptOrOversizedPatternRestoresAnEmptyField() {
        for (pattern in listOf(null, "not a pattern", "MM/dd/yyyy" + " ".repeat(100))) {
            val original = OrreryDateInputView(context).apply { id = 14 }
            original.setDate(2026, 7, 8)
            val saved = original.savedState()
            val bundle = saved.get(14) as Bundle
            if (pattern == null) bundle.remove("orrery:pattern") else bundle.putString("orrery:pattern", pattern)

            val restored = OrreryDateInputView(context).apply { id = 14 }
            restored.restoreHierarchyState(saved)
            assertEquals("pattern $pattern", DateInputValidation.Empty, restored.validation)
        }

        val month = OrreryMonthInputView(context).apply { id = 15 }
        month.setMonth(2027, 3)
        val saved = month.savedState()
        (saved.get(15) as Bundle).putString("orrery:twoDigitYearBase", "2000")
        val restored = OrreryMonthInputView(context).apply { id = 15 }
        restored.restoreHierarchyState(saved)
        assertNull("a two-digit year base of the wrong type", restored.month)
    }

    @Test
    fun corruptOrOversizedStateRestoresAnEmptyField() {
        val oversized = Bundle()
        oversized.putString("orrery:digits", "1".repeat(10_000))
        oversized.putBoolean("orrery:showIncompleteError", true)
        val big = InputSavedState.read(oversized)
        assertEquals("", big.digits)
        assertFalse(big.showIncompleteError)

        val dirty = Bundle()
        dirty.putString("orrery:digits", "07/08/2026 and more 123456")
        assertEquals("07082026", InputSavedState.read(dirty).digits)

        val wrongTypes = Bundle()
        wrongTypes.putInt("orrery:digits", 7)
        wrongTypes.putString("orrery:pickerOpen", "yes")
        wrongTypes.putString("orrery:showIncompleteError", "yes")
        val typed = InputSavedState.read(wrongTypes)
        assertEquals("", typed.digits)
        assertFalse(typed.pickerOpen)

        val foreign = Bundle()
        foreign.putString("orrery:super", "not a parcelable")
        assertNull(InputSavedState.superState(foreign))

        // Through the view: a foreign bundle under the view's id restores an empty field.
        val view = OrreryDateInputView(context).apply { id = 9 }
        val states = SparseArray<Parcelable>()
        states.put(9, foreign.apply { putInt("orrery:digits", 3) })
        view.restoreHierarchyState(states)
        assertNull(view.date)
        assertEquals(DateInputValidation.Empty, view.validation)
        assertFalse(view.isPickerOpen)
    }
}
