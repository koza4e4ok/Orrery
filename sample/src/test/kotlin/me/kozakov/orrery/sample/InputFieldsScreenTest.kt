package me.kozakov.orrery.sample

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Compose input fields screen: typed digits are masked and validated (en-US: MM/dd/yyyy). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rUS")
class InputFieldsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun typedBirthDateIsValidated() {
        rule.setContent { MaterialTheme { InputFieldsScreen() } }
        rule.onNodeWithTag("input-birth-date").performTextInput("12162000")
        rule.onNodeWithText("Valid: 2000-12-16").assertExists()
    }

    @Test
    fun impossibleDateIsReported() {
        rule.setContent { MaterialTheme { InputFieldsScreen() } }
        rule.onNodeWithTag("input-birth-date").performTextInput("02312000")
        rule.onNodeWithText("Not a real date").assertExists()
    }

    @Test
    fun checkOutBeforeCheckInShowsTheExternalError() {
        rule.setContent { MaterialTheme { InputFieldsScreen() } }
        rule.onNodeWithTag("input-check-in").performScrollTo().performTextInput("12102099")
        rule.onNodeWithTag("input-check-out").performScrollTo().performTextInput("12052099")
        rule.onNodeWithText("Check-out must be after check-in").assertExists()
    }

    @Test
    fun tripOfAllowedLengthIsValid() {
        rule.setContent { MaterialTheme { InputFieldsScreen() } }
        typeTrip("12102099", "12162099")
        rule.onNodeWithText("Trip: 2099-12-10 to 2099-12-16").assertExists()
    }

    @Test
    fun tripShorterThanTheMinimumShowsTheFieldsOwnError() {
        rule.setContent { MaterialTheme { InputFieldsScreen() } }
        typeTrip("12102099", "12102099")
        rule.onNodeWithText("Select at least 2 days").assertExists()
        rule.onNodeWithText("1 of 2 days").assertExists()
    }

    private fun typeTrip(
        start: String,
        end: String,
    ) {
        val ends = rule.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag("input-trip")))
        ends[0].performScrollTo().performTextInput(start)
        ends[1].performScrollTo().performTextInput(end)
    }
}
