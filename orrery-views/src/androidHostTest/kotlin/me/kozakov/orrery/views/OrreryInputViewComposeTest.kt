@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import android.os.Parcelable
import android.util.SparseArray
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The input views inside an activity: typing, the built-in picker and the listeners (#198).
 * Pinned to en-US: the typed digits, the month names and the button labels are English.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rUS")
class OrreryInputViewComposeTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun showDate(configure: OrreryDateInputView.() -> Unit = {}): OrreryDateInputView {
        lateinit var view: OrreryDateInputView
        rule.runOnUiThread {
            view = OrreryDateInputView(rule.activity).apply { id = 1 }
            view.configure()
            rule.activity.setContentView(view)
        }
        rule.waitForIdle()
        return view
    }

    private fun showMonth(configure: OrreryMonthInputView.() -> Unit = {}): OrreryMonthInputView {
        lateinit var view: OrreryMonthInputView
        rule.runOnUiThread {
            view = OrreryMonthInputView(rule.activity).apply { id = 2 }
            view.configure()
            rule.activity.setContentView(view)
        }
        rule.waitForIdle()
        return view
    }

    @Test
    fun typedDigitsBecomeTheDateAndAreReported() {
        val reported = mutableListOf<LocalDate?>()
        val view =
            showDate {
                onDateChangedListener = OrreryDateInputView.OnDateChangedListener { _, d -> reported += d }
            }
        // en-US (the class's @Config): MM/dd/yyyy.
        rule.onNode(hasSetTextAction()).performTextInput("07082026")
        rule.waitForIdle()
        assertEquals(LocalDate(2026, 7, 8), view.date)
        assertEquals(listOf<LocalDate?>(LocalDate(2026, 7, 8)), reported)
        rule.onNodeWithText("07/08/2026").assertExists()
    }

    @Test
    fun pickerConfirmSetsTheDateAndNotifies() {
        val reported = mutableListOf<LocalDate?>()
        val view =
            showDate {
                setDate(2026, 7, 8)
                onDateChangedListener = OrreryDateInputView.OnDateChangedListener { _, d -> reported += d }
            }
        rule.onNodeWithContentDescription(OPEN_DATE_PICKER).performClick()
        rule.onNode(isDialog()).assertExists()
        assertTrue(view.isPickerOpen)
        rule.onNodeWithText("10").performClick()
        rule.onNodeWithText(CONFIRM).performClick()
        rule.waitForIdle()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertFalse(view.isPickerOpen)
        assertEquals(LocalDate(2026, 7, 10), view.date)
        assertEquals(listOf<LocalDate?>(LocalDate(2026, 7, 10)), reported)
    }

    @Test
    fun pickerDismissKeepsTheDate() {
        val view = showDate { setDate(2026, 7, 8) }
        rule.runOnUiThread { view.openPicker() }
        rule.onNode(isDialog()).assertExists()
        rule.onNodeWithText("10").performClick()
        rule.onNodeWithText(DISMISS).performClick()
        rule.waitForIdle()
        assertFalse(view.isPickerOpen)
        assertEquals(LocalDate(2026, 7, 8), view.date)
    }

    @Test
    fun monthPickerConfirmSetsTheMonth() {
        val reported = mutableListOf<YearMonth?>()
        val view =
            showMonth {
                setMonth(2026, 7)
                onMonthChangedListener = OrreryMonthInputView.OnMonthChangedListener { _, m -> reported += m }
            }
        rule.onNodeWithContentDescription(OPEN_MONTH_PICKER).performClick()
        rule.onNode(isDialog()).assertExists()
        rule.onNodeWithText("March").performClick()
        rule.onNodeWithText(CONFIRM).performClick()
        rule.waitForIdle()
        assertEquals(YearMonth(2026, 3), view.month)
        assertEquals(listOf<YearMonth?>(YearMonth(2026, 3)), reported)
    }

    @Test
    fun onPickerClickListenerReplacesTheDialog() {
        var clicks = 0
        val view = showDate { onPickerClickListener = OrreryDateInputView.OnPickerClickListener { clicks++ } }
        rule.onNodeWithContentDescription(OPEN_DATE_PICKER).performClick()
        rule.waitForIdle()
        assertEquals(1, clicks)
        assertFalse(view.isPickerOpen)
        rule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun hiddenPickerButtonAndLabel() {
        showDate {
            showPickerButton = false
            label = "Birthday"
        }
        rule.onNodeWithContentDescription(OPEN_DATE_PICKER).assertDoesNotExist()
        rule.onNodeWithText("Birthday").assertExists()
    }

    @Test
    fun imeActionGoesToTheListener() {
        var actions = 0
        showDate { onImeActionListener = OrreryDateInputView.OnImeActionListener { actions++ } }
        rule.onNode(hasSetTextAction()).performTextInput("0708")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()
        assertEquals(1, actions)
    }

    @Test
    fun partialInputSurvivesSaveAndRestore() {
        val view = showDate()
        rule.onNode(hasSetTextAction()).performTextInput("0708")
        rule.waitForIdle()
        val saved = SparseArray<Parcelable>()
        rule.runOnUiThread {
            assertFalse(view.validate())
            view.saveHierarchyState(saved)
        }
        rule.onNode(hasSetTextAction()).assert(SHOWS_ERROR)

        // The restored view replaces the first one, so its field is the only one on screen.
        val restored = showDate { restoreHierarchyState(saved) }
        assertEquals(DateInputValidation.Incomplete(digitsEntered = 4, expectedDigits = 8), restored.validation)
        // The incomplete error shown by validate() survives too, not only the digits.
        rule.onNode(hasSetTextAction()).assert(SHOWS_ERROR)
    }

    private companion object {
        const val OPEN_DATE_PICKER = "Open date picker"
        const val OPEN_MONTH_PICKER = "Open month picker"
        const val CONFIRM = "OK"
        const val DISMISS = "Cancel"
        val SHOWS_ERROR = SemanticsMatcher.keyIsDefined(SemanticsProperties.Error)
    }
}
