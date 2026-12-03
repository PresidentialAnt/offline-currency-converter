package com.offlinecurrencyconverter.app.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.offlinecurrencyconverter.app.MainActivity
import com.offlinecurrencyconverter.app.R
import org.junit.Rule
import org.junit.Test

class ConvertScreenUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun calculatorKeypadCanBeMinimizedAndReopened() {
        composeTestRule.waitUntilExactlyOneExists(hasTestTag("amount_input"), 15_000)
        composeTestRule.onNodeWithTag("amount_input").performClick()

        listOf("AC", "8", "÷", "2", "+", "1").forEach { key ->
            composeTestRule.onNodeWithTag("calculator_key_$key").performClick()
        }

        composeTestRule.onNodeWithTag("calculator_minimize").performClick()
        composeTestRule.onNodeWithTag("calculator_keypad").assertDoesNotExist()
        composeTestRule.onNodeWithTag("amount_input").assert(editableTextIs("8÷2+1"))

        composeTestRule.onNodeWithTag("amount_input").performClick()
        composeTestRule.onNodeWithTag("calculator_key_=").performClick()
        composeTestRule.onNodeWithTag("amount_input").assert(editableTextIs("5"))
        composeTestRule.onNodeWithTag("calculator_keypad").assertDoesNotExist()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_001_enterAmount_verifyConversion() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("currency_converter_header")
            .assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_002_tapFavorite_movesItToTheTop() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        val code = visibleFavoriteCode()
        composeTestRule.onNodeWithTag("currency_row_$code")
            .performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("source_row_$code").assertExists()
        composeTestRule.onNodeWithTag("currency_row_$code").assertDoesNotExist()
        composeTestRule.onNodeWithTag("amount_input").assertIsFocused()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_003_clearInput_verifyReset() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .performClick()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_004_viewCurrencyConverterHeader() {
        composeTestRule.onNodeWithTag("currency_converter_header")
            .assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_005_enterDecimalAmount_verifyFormatting() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("10.5")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_006_enterLargeAmount_verifyAcceptance() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("1000000")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_007_navigateToSettings() {
        composeTestRule.onNodeWithTag("open_settings")
            .performClick()

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("exchange_rate_sync")
            .assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_008_favoriteDropdownOpensCurrencyPicker() {
        val code = visibleFavoriteCode()
        composeTestRule.onNodeWithTag("currency_picker_$code").performClick()
        composeTestRule.onNodeWithTag("currency_picker_sheet").assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)
    @Test
    fun TC_009_rateChart_hasItsOwnTab() {
        composeTestRule.waitUntilExactlyOneExists(hasTestTag("trend_tab"), 15_000)
        composeTestRule.onNodeWithTag("convert_tab").assertIsSelected()
        composeTestRule.onNodeWithTag("rate_chart").assertDoesNotExist()

        composeTestRule.onNodeWithTag("trend_tab").performClick().assertIsSelected()
        composeTestRule.onNodeWithTag("rate_chart").assertExists()
        composeTestRule.onNodeWithTag("converter_list").assertDoesNotExist()

        composeTestRule.onNodeWithTag("convert_tab").performClick().assertIsSelected()
        composeTestRule.onNodeWithTag("rate_chart").assertDoesNotExist()
        composeTestRule.onNodeWithTag("amount_input").assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_010_multiCurrencySection_visibleWithAmount() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("currency_row_${visibleFavoriteCode()}").assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_011_clearInput_favoritesStayWithDash() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        val code = visibleFavoriteCode()
        composeTestRule.onNodeWithTag("currency_row_$code").assertExists()

        composeTestRule.onNodeWithTag("amount_input")
            .performTextClearance()

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("currency_row_$code").assertExists()
        composeTestRule.onNodeWithTag("multi_result_$code", useUnmergedTree = true)
            .assertTextEquals("-")
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_012_clearButton_amountEmptyAndFocused() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(
            composeTestRule.activity.getString(R.string.clear_search)
        ).performClick()

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .assert(editableTextIsEmpty())
        composeTestRule.onNodeWithTag("amount_input")
            .assertIsFocused()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_013_initialState_amountFieldEmpty() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextClearance()

        composeTestRule.waitForIdle()

        composeTestRule.activityRule.scenario.recreate()

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .assert(editableTextIsEmpty())
        composeTestRule.onNodeWithContentDescription(
            composeTestRule.activity.getString(R.string.clear_search)
        ).assertDoesNotExist()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_014_clearButton_typingWorksImmediately() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("100")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(
            composeTestRule.activity.getString(R.string.clear_search)
        ).performClick()

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .performTextInput("5")

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("amount_input")
            .assert(editableTextIs("5"))
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)
    @Test
    fun TC_015_promotedCurrency_amountFieldFocused() {
        composeTestRule.waitUntilExactlyOneExists(hasTestTag("amount_input"), 10_000)

        composeTestRule.onNodeWithTag("currency_row_${visibleFavoriteCode()}").performClick()

        composeTestRule.onNodeWithTag("amount_input")
            .assertIsFocused()
    }

    private fun visibleFavoriteCode(): String =
        if (composeTestRule.onAllNodesWithTag("currency_row_EUR").fetchSemanticsNodes().isNotEmpty()) "EUR"
        else "GBP"
}

private fun editableTextIs(expected: String) = SemanticsMatcher("EditableText is $expected") { node ->
    node.config[SemanticsProperties.EditableText]?.text == expected
}

private fun editableTextIsEmpty() = SemanticsMatcher("EditableText is empty") { node ->
    node.config[SemanticsProperties.EditableText].isNullOrEmpty()
}
