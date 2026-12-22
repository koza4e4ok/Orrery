@file:OptIn(ExperimentalTestApi::class)

package me.kozakov.orrery.compose

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatePickerDialogTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: OrreryDatePickerState
    private lateinit var strings: DatePickerStrings
    private lateinit var inputModeManager: InputModeManager

    private fun content() {
        rule.setContent {
            MaterialTheme {
                strings = DatePickerDefaults.strings()
                state =
                    rememberOrreryDatePickerState(
                        initialDisplayedMonth = YearMonth(2026, 7),
                        yearRange = 2026..2026,
                    )
                OrreryDatePickerDialog(
                    onDismissRequest = {},
                    confirmButton = {
                        inputModeManager = LocalInputModeManager.current
                        TextButton(onClick = {}) { Text("OK") }
                    },
                    dismissButton = { TextButton(onClick = {}) { Text("Cancel") } },
                    state = state,
                    today = LocalDate(2026, 7, 15),
                )
            }
        }
    }

    @Test
    fun clickingADayUpdatesSelectedDate() {
        content()
        rule.onNodeWithText("10").performClick()
        rule.runOnIdle { assertEquals(LocalDate(2026, 7, 10), state.selectedDate) }
    }

    @Test
    fun buttonSlotsRender() {
        content()
        rule.onNodeWithText("OK").assertExists()
        rule.onNodeWithText("Cancel").assertExists()
    }

    @Test
    fun typedDateSurvivesToggleBackToPicker() {
        content()
        rule.onNodeWithContentDescription(strings.switchToInputDescription).performClick()
        rule.onNodeWithText(strings.inputLabel).performTextReplacement("03/10/2026")
        rule.runOnIdle { assertEquals(LocalDate(2026, 3, 10), state.selectedDate) }
        rule.onNodeWithContentDescription(strings.switchToPickerDescription).performClick()
        rule.runOnIdle { assertEquals(YearMonth(2026, 3), state.displayedMonth) }
    }

    @Test
    fun titleClickOpensMonthYearPicker() {
        content()
        // NavHeaderTitle renders the month as plain text ("July 2026").
        rule.onNodeWithText("July 2026").performClick()
        rule.onNodeWithText("2026 – 2026").assertExists()
    }

    @Test
    fun monthPickerFadesInOverTheCalendar() {
        content()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("July 2026").performClick()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(100)
        rule.waitForIdle()
        rule.onNodeWithText("2026 – 2026").assertExists()
        // Still drawn while it fades out, but hidden from screen readers.
        rule.onAllNodesWithText("10", useUnmergedTree = true).onFirst().assertExists()
        rule.onNodeWithText("10").assertDoesNotExist()

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("2026 – 2026").assertExists()
        rule.onNodeWithText("10").assertDoesNotExist()
    }

    @Test
    fun enterDoesNotPickADayInTheCalendarFadingOut() {
        content()
        rule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        rule.onNodeWithText("10").requestFocus()
        rule.onNodeWithText("10").assertIsFocused()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("July 2026").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(50)
        rule.waitForIdle()
        // The day still has focus while its pane fades out.
        rule.onNode(isDialog()).performKeyInput { pressKey(Key.Enter) }
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { assertNull(state.selectedDate) }
    }
}
