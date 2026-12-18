@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.sample

import android.widget.TextView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputValidation
import me.kozakov.orrery.views.OrreryDateInputView
import me.kozakov.orrery.views.OrreryFieldStyle
import me.kozakov.orrery.views.OrreryImeAction
import me.kozakov.orrery.views.OrreryMonthInputView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The input fields Views (XML) screen: XML attributes apply, listeners and the form check update the screen. */
@RunWith(AndroidJUnit4::class)
class InputViewsDemoActivityTest {
    @get:Rule
    val rule = createAndroidComposeRule<InputViewsDemoActivity>()

    private val departure get() = rule.activity.findViewById<OrreryDateInputView>(R.id.departure)
    private val returnDate get() = rule.activity.findViewById<OrreryDateInputView>(R.id.return_date)
    private val expiry get() = rule.activity.findViewById<OrreryMonthInputView>(R.id.card_expiry)
    private val billing get() = rule.activity.findViewById<OrreryMonthInputView>(R.id.billing_month)

    private val status get() =
        rule.activity
            .findViewById<TextView>(R.id.input_status)
            .text
            .toString()

    @Test
    fun xmlAttributesAreApplied() {
        assertEquals(LocalDate(2026, 1, 1), departure.minDate)
        assertEquals(LocalDate(2027, 12, 31), departure.maxDate)
        assertEquals(OrreryImeAction.Next, departure.imeAction)
        assertNull(departure.pattern)
        assertEquals("yyyy-MM-dd", returnDate.pattern)
        assertEquals(OrreryFieldStyle.Filled, returnDate.fieldStyle)
        assertEquals("MM/yy", expiry.pattern)
        assertEquals(YearMonth(2026, 1), expiry.minMonth)
        assertEquals(YearMonth(2036, 12), expiry.maxMonth)
        assertFalse(expiry.showPickerButton)
        assertFalse(billing.inputEnabled)
    }

    @Test
    fun dateChangeUpdatesTheStatus() {
        rule.runOnUiThread { departure.date = LocalDate(2026, 7, 8) }
        rule.waitForIdle()
        assertEquals("Departure 2026-07-08", status)
    }

    @Test
    fun sundaysAreDisabledFromCode() {
        rule.runOnUiThread { departure.date = LocalDate(2026, 7, 12) }
        rule.waitForIdle()
        assertNull(departure.date)
        assertTrue(departure.validation is DateInputValidation.Disabled)
    }

    @Test
    fun returnBeforeDepartureGetsAnExternalError() {
        rule.runOnUiThread {
            departure.date = LocalDate(2026, 7, 8)
            returnDate.date = LocalDate(2026, 7, 5)
        }
        rule.waitForIdle()
        assertEquals("Return must be after departure", returnDate.externalError)
        rule.runOnUiThread { returnDate.date = LocalDate(2026, 7, 10) }
        rule.waitForIdle()
        assertNull(returnDate.externalError)
    }

    @Test
    fun validateButtonChecksEveryField() {
        rule.runOnUiThread { rule.activity.findViewById<android.widget.Button>(R.id.inputs_validate).performClick() }
        rule.waitForIdle()
        assertEquals("Fix the fields marked in red", status)
        rule.runOnUiThread {
            departure.date = LocalDate(2026, 7, 8)
            returnDate.date = LocalDate(2026, 7, 10)
            expiry.setMonth(2030, 4)
            rule.activity.findViewById<android.widget.Button>(R.id.inputs_validate).performClick()
        }
        rule.waitForIdle()
        assertEquals("All fields are valid", status)
    }
}
