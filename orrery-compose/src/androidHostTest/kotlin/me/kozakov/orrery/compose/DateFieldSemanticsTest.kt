@file:OptIn(ExperimentalOrreryApi::class, ExperimentalTestApi::class)

package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.MonthInputPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Accessibility contract of the date and month fields (#198, design 6.1). */
@RunWith(AndroidJUnit4::class)
class DateFieldSemanticsTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: OrreryDateFieldState
    private lateinit var strings: DateFieldStrings
    private var pickerClicks = 0

    private fun dateField(
        initial: LocalDate? = null,
        onPickerClick: (() -> Unit)? = null,
    ) {
        rule.setContent {
            MaterialTheme {
                strings = DateFieldDefaults.strings()
                state = rememberOrreryDateFieldState(initialDate = initial, pattern = DateInputPattern.Us)
                Column {
                    OrreryOutlinedDateField(
                        state = state,
                        modifier = Modifier.testTag(FIELD),
                        onPickerClick = onPickerClick,
                        today = LocalDate(2026, 3, 1),
                    )
                    OutlinedTextField(value = "", onValueChange = {}, modifier = Modifier.testTag(OTHER))
                }
            }
        }
    }

    private fun field() = rule.onNodeWithTag(FIELD)

    private fun editableText(): String =
        field()
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text
            .orEmpty()

    @Test
    fun validDateIsAnnounced() {
        dateField(initial = LocalDate(2026, 3, 14))
        field().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
        field().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
    }

    @Test
    fun partialInputHasNoGhostPlaceholders() {
        dateField()
        field().performTextReplacement("0314")
        val shown = editableText()
        assertTrue(shown, shown.startsWith("03/14"))
        assertFalse(shown, shown.any { it.isLetter() })
        field().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun enterValidatesAndReportsTheError() {
        dateField()
        field().performTextReplacement("0314")
        assertFalse(state.isError)
        field().performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertTrue(state.isError)
        field().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
    }

    @Test
    fun blurValidates() {
        dateField()
        field().performClick()
        field().performTextReplacement("0314")
        rule.waitForIdle()
        assertFalse(state.isError)
        field().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        rule.onNodeWithTag(OTHER).performClick()
        rule.waitForIdle()
        assertTrue(state.isError)
        field().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
    }

    @Test
    fun unicodeDigitsKeepCursorAfterInsertedDigits() {
        dateField()
        field().performTextReplacement("\uFF10\uFF13\uFF11\uFF14")
        rule.waitForIdle()
        assertEquals("0314", state.rawDigits)
        val selection =
            field()
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsProperties.TextSelectionRange)
        assertEquals(TextRange(4), selection)
    }

    @Test
    fun pickerButtonIsALabelledTouchTarget() {
        dateField()
        val button = rule.onNodeWithContentDescription(strings.openPickerDescription).assertHasClickAction()
        val bounds = button.fetchSemanticsNode().touchBoundsInRoot
        val (width, height) = with(rule.density) { bounds.width.toDp() to bounds.height.toDp() }
        val slack = with(rule.density) { 0.5f.toDp() }
        assertTrue("touch width $width < 48.dp", width >= 48.dp - slack)
        assertTrue("touch height $height < 48.dp", height >= 48.dp - slack)
    }

    @Test
    fun pickerConfirmKeepsTheDate() {
        dateField(initial = LocalDate(2026, 3, 14))
        rule.onNodeWithContentDescription(strings.openPickerDescription).performClick()
        rule.onNode(isDialog()).assertExists()
        rule.onNodeWithText(strings.pickerConfirm).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(LocalDate(2026, 3, 14), state.value)
    }

    @Test
    fun onPickerClickReplacesTheDialog() {
        dateField(onPickerClick = { pickerClicks++ })
        rule.onNodeWithContentDescription(strings.openPickerDescription).performClick()
        assertEquals(1, pickerClicks)
        rule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun monthFieldAnnouncesAndReportsErrors() {
        lateinit var month: OrreryMonthFieldState
        rule.setContent {
            MaterialTheme {
                month =
                    rememberOrreryMonthFieldState(initialMonth = YearMonth(2026, 3), pattern = MonthInputPattern.MmYyyy)
                OrreryOutlinedMonthField(state = month, modifier = Modifier.testTag(FIELD))
            }
        }
        field().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
        field().performTextReplacement("132026")
        field().performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertTrue(month.isError)
        field().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
    }

    private companion object {
        const val FIELD = "field"
        const val OTHER = "other"
    }
}
