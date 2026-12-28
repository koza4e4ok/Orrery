@file:OptIn(ExperimentalOrreryApi::class, ExperimentalTestApi::class)

package me.kozakov.orrery.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import me.kozakov.orrery.ExperimentalOrreryApi
import me.kozakov.orrery.core.DateInputPattern
import me.kozakov.orrery.core.DisabledDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Typing, picker, focus, restoration and accessibility of the date range field (#214). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp")
class DateRangeFieldTest {
    @get:Rule val rule = createComposeRule()

    private lateinit var state: OrreryDateRangeFieldState
    private lateinit var strings: DateRangeFieldStrings
    private lateinit var colors: TextFieldColors
    private lateinit var focusManager: FocusManager
    private val ranges = mutableListOf<ClosedRange<LocalDate>?>()
    private var width by mutableStateOf(300.dp)

    private val march14 = LocalDate(2026, 3, 14)
    private val march20 = LocalDate(2026, 3, 20)

    @Composable
    private fun Content(
        start: LocalDate? = null,
        end: LocalDate? = null,
        disabledDates: DisabledDates = DisabledDates.None,
        disallowDisabledInRange: Boolean = false,
        minRangeDays: Int = 1,
        maxRangeDays: Int? = null,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        externalError: String? = null,
        enabled: Boolean = true,
        readOnly: Boolean = false,
        fieldColors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
        onPickerClick: (() -> Unit)? = null,
    ) {
        MaterialTheme {
            strings = DateFieldDefaults.rangeStrings()
            colors = fieldColors
            focusManager = LocalFocusManager.current
            state =
                rememberOrreryDateRangeFieldState(
                    initialStartDate = start,
                    initialEndDate = end,
                    disabledDates = disabledDates,
                    disallowDisabledInRange = disallowDisabledInRange,
                    minRangeDays = minRangeDays,
                    maxRangeDays = maxRangeDays,
                    pattern = DateInputPattern.Us,
                )
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                Column {
                    OrreryOutlinedDateRangeField(
                        state = state,
                        modifier = Modifier.width(width).testTag(FIELD),
                        onRangeChange = { ranges += it },
                        enabled = enabled,
                        readOnly = readOnly,
                        externalError = externalError,
                        onPickerClick = onPickerClick,
                        colors = fieldColors,
                        today = LocalDate(2026, 3, 1),
                    )
                    OutlinedTextField(value = "", onValueChange = {}, modifier = Modifier.testTag(OTHER))
                }
            }
        }
    }

    private fun ends() =
        rule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and hasAnyAncestor(hasTestTag(FIELD)),
        )

    private fun start() = ends()[0]

    private fun end() = ends()[1]

    private fun openPicker() = rule.onNodeWithContentDescription(strings.openPickerDescription).performClick()

    private fun SemanticsNodeInteraction.error(): String? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.Error)

    private fun SemanticsNodeInteraction.stateDescription(): String? =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun typingBothEndsReportsTheRange() {
        rule.setContent { Content() }
        start().performTextReplacement("03142026")
        assertEquals(emptyList<Any?>(), ranges)
        end().performTextReplacement("03202026")
        end().performTextReplacement("0320")
        rule.runOnIdle { assertEquals(listOf(march14..march20, null), ranges) }
    }

    @Test
    fun nextMovesToTheEndWithoutFlaggingIt() {
        rule.setContent { Content() }
        start().performClick()
        start().performTextReplacement("03142026")
        start().performImeAction()
        end().assertIsFocused()
        rule.runOnIdle { assertFalse(state.isError) }
        assertNull(end().error())
    }

    @Test
    fun leavingAnUnfinishedStartFlagsOnlyTheStart() {
        rule.setContent { Content() }
        start().performClick()
        start().performTextReplacement("0314")
        end().performClick()
        rule.waitForIdle()
        assertTrue(start().error()!!, "MM/DD/YYYY" in start().error()!!)
        assertNull(end().error())
    }

    @Test
    fun leavingTheWholeFieldFlagsTheMissingEnd() {
        rule.setContent { Content() }
        start().performClick()
        start().performTextReplacement("03142026")
        rule.onNodeWithTag(OTHER).performClick()
        rule.waitForIdle()
        assertEquals(strings.missingEndError, end().error())
        assertNull(start().error())
        rule.onNodeWithText(strings.missingEndError).assertExists()
    }

    @Test
    fun imeActionOnTheEndFlagsTheMissingStart() {
        rule.setContent { Content() }
        end().performClick()
        end().performTextReplacement("03202026")
        end().performImeAction()
        rule.waitForIdle()
        assertEquals(strings.missingStartError, start().error())
        assertNull(end().error())
    }

    @Test
    fun hardwareEnterOnTheEndFlagsTheMissingStart() = submittingTheEndFlagsTheMissingStart(Key.Enter)

    @Test
    fun numPadEnterOnTheEndFlagsTheMissingStart() = submittingTheEndFlagsTheMissingStart(Key.NumPadEnter)

    private fun submittingTheEndFlagsTheMissingStart(key: Key) {
        rule.setContent { Content() }
        end().performClick()
        end().performTextReplacement("03202026")
        end().performKeyInput { pressKey(key) }
        rule.waitForIdle()
        assertEquals(strings.missingStartError, start().error())
        assertNull(end().error())
    }

    @Test
    fun hardwareEnterOnAReadOnlyEndFlagsTheMissingStart() {
        rule.setContent { Content(end = march20, readOnly = true) }
        end().performClick()
        end().performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertEquals(strings.missingStartError, start().error())
    }

    @Test
    fun eachSubmitValidatesOnce() {
        var validations = 0
        rule.setContent {
            MaterialTheme {
                MaskedTextField(
                    outlined = true,
                    rawDigits = "0314",
                    onInput = { it },
                    validate = { validations++ },
                    visualTransformation = VisualTransformation.None,
                    modifier = Modifier.testTag(FIELD),
                    enabled = true,
                    readOnly = false,
                    label = null,
                    placeholder = null,
                    supportingText = null,
                    errorMessage = null,
                    stateDescription = null,
                    trailingIcon = null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {}),
                    colors = null,
                    shape = null,
                    submitOnly = true,
                )
            }
        }
        val field = rule.onNodeWithTag(FIELD)
        field.performClick()
        field.performImeAction()
        rule.runOnIdle { assertEquals(1, validations) }
        field.performKeyInput { pressKey(Key.Enter) }
        rule.runOnIdle { assertEquals(2, validations) }
        field.performKeyInput { pressKey(Key.NumPadEnter) }
        rule.runOnIdle { assertEquals(3, validations) }
    }

    @Test
    fun hardwareEnterOnTheStartDoesNotFlagTheMissingEnd() {
        rule.setContent { Content() }
        start().performClick()
        start().performTextReplacement("03142026")
        start().performKeyInput { pressKey(Key.Enter) }
        rule.waitForIdle()
        assertFalse(state.isError)
        assertNull(end().error())
    }

    @Test
    fun rangeErrorsAreOnBothEndsAndPrintedOnce() {
        rule.setContent { Content(march20, march14) }
        for (layoutWidth in listOf(300.dp, 400.dp)) {
            width = layoutWidth
            rule.waitForIdle()
            assertEquals(strings.endBeforeStartError, start().error())
            assertEquals(strings.endBeforeStartError, end().error())
            rule.onAllNodesWithText(strings.endBeforeStartError, useUnmergedTree = true).assertCountEquals(1)
        }
    }

    @Test
    fun rangeLengthErrorsNameTheLimit() {
        rule.setContent { Content(march14, march20, minRangeDays = 8) }
        assertEquals("Select at least 8 days", end().error())
    }

    @Test
    fun tooLongRangeNamesTheLimit() {
        rule.setContent { Content(march14, march20, maxRangeDays = 6) }
        assertEquals("Select at most 6 days", end().error())
    }

    @Test
    fun disabledDayInsideIsReportedWhenDisallowed() {
        rule.setContent {
            Content(
                march14,
                march20,
                disabledDates = DisabledDates { dates(LocalDate(2026, 3, 16)) },
                disallowDisabledInRange = true,
            )
        }
        assertEquals(strings.containsDisabledError, end().error())
    }

    @Test
    fun ownErrorWinsOverTheExternalOne() {
        rule.setContent { Content(march14, march20, externalError = "Fully booked") }
        assertEquals("Fully booked", end().error())
        end().performTextReplacement("03102026")
        rule.waitForIdle()
        assertEquals(strings.endBeforeStartError, end().error())
    }

    @Test
    fun eachEndHasItsLabelAndDate() {
        rule.setContent { Content(march14, march20) }
        start().assertTextContains(strings.startLabel)
        end().assertTextContains(strings.endLabel)
        assertTrue(start().stateDescription()!!, "March 14, 2026" in start().stateDescription()!!)
        assertTrue(end().stateDescription()!!, "March 20, 2026" in end().stateDescription()!!)
        assertNull(start().error())
        assertNull(end().error())
        start().performTextReplacement("0314")
        rule.waitForIdle()
        assertNull(start().stateDescription())
    }

    @Test
    fun pickerWritesBothEnds() {
        rule.setContent { Content(march14, march20) }
        openPicker()
        pickDay("March 10, 2026")
        pickDay("March 12, 2026")
        rule.onNodeWithText(strings.pickerConfirm).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        rule.runOnIdle {
            assertEquals("03102026", state.startState.rawDigits)
            assertEquals("03122026", state.endState.rawDigits)
            assertEquals(listOf<Any?>(LocalDate(2026, 3, 10)..LocalDate(2026, 3, 12)), ranges)
        }
    }

    private fun pickDay(date: String) =
        rule
            .onNode(
                hasAnyAncestor(isDialog()) and
                    SemanticsMatcher("day $date") { node ->
                        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { date in it } == true
                    },
            ).performClick()

    @Test
    fun dismissedPickerKeepsPartialInput() {
        rule.setContent { Content() }
        start().performClick()
        start().performTextReplacement("0314")
        openPicker()
        rule.onNode(isDialog()).assertExists()
        Espresso.pressBack()
        rule.waitForIdle()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertEquals("0314", state.startState.rawDigits)
        assertEquals(emptyList<Any?>(), ranges)
        assertFalse(state.isError)
    }

    @Test
    fun pickerDoesNotFlagAHalfTypedStart() = pickerDoesNotFlagAHalfTyped(::start) { openPickerLosingFocus() }

    @Test
    fun pickerDoesNotFlagAHalfTypedEnd() = pickerDoesNotFlagAHalfTyped(::end) { openPickerLosingFocus() }

    @Test
    fun pickerOpenedWithTheKeyboardDoesNotFlagAHalfTypedEnd() =
        pickerDoesNotFlagAHalfTyped(::end) {
            end().performKeyInput { pressKey(Key.Tab) }
            val button = rule.onNodeWithContentDescription(strings.openPickerDescription)
            button.assertIsFocused()
            button.performKeyInput { pressKey(Key.Enter) }
        }

    /** The open dialog takes the focus on desktop, but not under Robolectric. */
    private fun openPickerLosingFocus() {
        openPicker()
        rule.runOnIdle { focusManager.clearFocus() }
    }

    private fun pickerDoesNotFlagAHalfTyped(
        field: () -> SemanticsNodeInteraction,
        open: () -> Unit,
    ) {
        rule.setContent { Content() }
        field().performClick()
        field().performTextReplacement("0314")
        open()
        rule.waitForIdle()
        rule.onNode(isDialog()).assertExists()
        assertFalse(state.isError)
        Espresso.pressBack()
        rule.waitForIdle()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertFalse(state.isError)
        assertNull(field().error())
        rule.onNodeWithTag(OTHER).performClick()
        rule.waitForIdle()
        assertTrue(field().error()!!, "MM/DD/YYYY" in field().error()!!)
    }

    @Test
    fun focusReturnsToTheEndThatHadIt() {
        rule.setContent { Content(march14, march20) }
        for (field in listOf(::start, ::end)) {
            field().performClick()
            openPicker()
            rule.onNodeWithText(strings.pickerConfirm).performClick()
            rule.waitForIdle()
            field().assertIsFocused()
        }
    }

    @Test
    fun pickerOpenedWithoutFocusLeavesTheTextUnfocused() {
        rule.setContent { Content(march14, march20) }
        openPicker()
        rule.onNodeWithText(strings.pickerConfirm).performClick()
        rule.waitForIdle()
        start().assertIsNotFocused()
        end().assertIsNotFocused()
    }

    @Test
    fun openingThePickerDoesNotFlagTheMissingEnd() {
        rule.setContent { Content() }
        start().performClick()
        start().performTextReplacement("03142026")
        openPicker()
        rule.waitForIdle()
        assertFalse(state.isError)
    }

    @Test
    fun onPickerClickReplacesTheDialog() {
        var clicks = 0
        rule.setContent { Content(onPickerClick = { clicks++ }) }
        openPicker()
        assertEquals(1, clicks)
        rule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun partialInputAndErrorsSurviveRestoration() {
        val tester = StateRestorationTester(rule)
        tester.setContent { Content() }
        start().performClick()
        start().performTextReplacement("0314")
        rule.onNodeWithTag(OTHER).performClick()
        rule.waitForIdle()
        tester.emulateSavedInstanceStateRestore()
        assertEquals("0314", state.startState.rawDigits)
        assertTrue(start().error() != null)
        assertEquals(strings.missingEndError, end().error())
    }

    @Test
    fun openPickerSurvivesRestoration() {
        val tester = StateRestorationTester(rule)
        tester.setContent { Content(march14, march20) }
        openPicker()
        tester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText(strings.pickerConfirm).performClick()
        rule.onNode(isDialog()).assertDoesNotExist()
        assertEquals(march14..march20, state.value)
    }

    @Test
    fun leavingAnUnfinishedStartAfterARestoredPickerFlagsIt() {
        val tester = StateRestorationTester(rule)
        tester.setContent { Content() }
        start().performClick()
        start().performTextReplacement("0314")
        openPicker()
        tester.emulateSavedInstanceStateRestore()
        Espresso.pressBack()
        rule.waitForIdle()
        rule.onNode(isDialog()).assertDoesNotExist()
        start().assertIsFocused()
        assertNull(start().error())
        end().performClick()
        rule.waitForIdle()
        assertTrue("the unfinished start is flagged", start().error() != null)
    }

    @Test
    fun savedStateHoldsNoEnums() {
        lateinit var registry: SaveableStateRegistry
        rule.setContent {
            registry = remember { SaveableStateRegistry(emptyMap()) { true } }
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { Content() }
        }
        val saved = rule.runOnIdle { registry.performSave() }.values.flatten()
        assertEquals(emptyList<Any?>(), saved.map { (it as? State<*>)?.value ?: it }.filterIsInstance<Enum<*>>())
    }

    @Test
    fun unknownSavedFocusTargetFallsBackToThePickerButton() {
        var registry by mutableStateOf(SaveableStateRegistry(emptyMap()) { true })
        var shown by mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                if (shown) Content(march14, march20)
            }
        }
        start().performClick()
        openPicker()
        rule.runOnIdle {
            val saved =
                registry.performSave().mapValues { (_, values) ->
                    values.map { if (it is MutableIntState) mutableIntStateOf(99) else it }
                }
            assertEquals(1, saved.values.flatten().count { it is MutableIntState })
            shown = false
            registry = SaveableStateRegistry(saved) { true }
        }
        rule.waitForIdle()
        shown = true
        rule.onNodeWithText(strings.pickerConfirm).performClick()
        rule.waitForIdle()
        rule.onNode(isDialog()).assertDoesNotExist()
        start().assertIsNotFocused()
        end().assertIsNotFocused()
    }

    @Test
    fun disabledFieldDimsTheSharedError() {
        width = 400.dp
        rule.setContent { Content(march20, march14, enabled = false) }
        assertEquals(colors.disabledSupportingTextColor, textColor(strings.endBeforeStartError))
    }

    @Test
    fun enabledFieldKeepsTheSharedErrorColor() {
        width = 400.dp
        rule.setContent { Content(march20, march14) }
        assertEquals(colors.errorSupportingTextColor, textColor(strings.endBeforeStartError))
    }

    @Test
    fun disabledStackedFieldDimsTheStartHint() {
        rule.setContent { Content(march20, march14, enabled = false) }
        assertEquals(colors.disabledSupportingTextColor, textColor("Format: MM/DD/YYYY"))
    }

    @Test
    fun stackedStartHintFollowsItsFocus() {
        // The default focused and unfocused colors are the same.
        val focused = Color.Blue
        rule.setContent {
            Content(
                march20,
                march14,
                fieldColors = OutlinedTextFieldDefaults.colors(focusedSupportingTextColor = focused),
            )
        }
        assertEquals(colors.unfocusedSupportingTextColor, textColor("Format: MM/DD/YYYY"))
        start().performClick()
        assertEquals(focused, textColor("Format: MM/DD/YYYY"))
        end().performClick()
        assertEquals(colors.unfocusedSupportingTextColor, textColor("Format: MM/DD/YYYY"))
    }

    private fun textColor(text: String): Color {
        rule.waitForIdle()
        val layouts = mutableListOf<TextLayoutResult>()
        rule
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action!!(layouts)
        return layouts
            .single()
            .layoutInput.style.color
    }

    @Test
    fun pickerButtonIsATouchTarget() {
        rule.setContent { Content() }
        val bounds =
            rule
                .onNodeWithContentDescription(strings.openPickerDescription)
                .fetchSemanticsNode()
                .touchBoundsInRoot
        val slack = 0.5f
        val min = with(rule.density) { 48.dp.toPx() } - slack
        assertTrue("$bounds", bounds.width >= min && bounds.height >= min)
    }

    @Test
    fun layoutFollowsTheWidthAndKeepsFocus() {
        rule.setContent { Content(march14, march20) }
        end().performClick()
        assertTrue(top(end()) > top(start()))
        width = 400.dp
        rule.waitForIdle()
        assertEquals(top(start()), top(end()))
        end().assertIsFocused()
        width = 300.dp
        rule.waitForIdle()
        assertTrue(top(end()) > top(start()))
        end().assertIsFocused()
    }

    @Test
    fun startIsOnTheRightInRtl() {
        width = 400.dp
        rule.setContent { Content(march14, march20, layoutDirection = LayoutDirection.Rtl) }
        assertTrue(left(start()) > left(end()))
        // The digits themselves stay left to right.
        assertTrue(start().editable().text.startsWith("03/14"))
    }

    private fun SemanticsNodeInteraction.editable() = fetchSemanticsNode().config[SemanticsProperties.EditableText]

    private fun top(node: SemanticsNodeInteraction): Dp = with(rule.density) { bounds(node).top.toDp() }

    private fun left(node: SemanticsNodeInteraction): Dp = with(rule.density) { bounds(node).left.toDp() }

    private fun bounds(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot

    private companion object {
        const val FIELD = "field"
        const val OTHER = "other"
    }
}
