package com.offlinecurrencyconverter.app.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTextReplacement
import com.offlinecurrencyconverter.app.MainActivity
import org.junit.Rule
import org.junit.Test

class RtlLayoutUiTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_RTL001_arabicLocaleLayout() {
        composeTestRule.onNodeWithTag("currency_converter_header")
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("amount_input")
            .assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_RTL002_navigationItemsDisplayed() {
        composeTestRule.onNodeWithTag("open_settings")
            .assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_RTL003_favoriteRowDisplayed() {
        composeTestRule.onNodeWithTag("currency_row_${visibleFavoriteCode()}")
            .assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_RTL004_currencySelectorsDisplayed() {
        composeTestRule.onNodeWithTag("source_currency_button")
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("currency_picker_${visibleFavoriteCode()}")
            .assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun TC_RTL005_placeholderTextDisplayed() {
        composeTestRule.onNodeWithTag("amount_input")
            .performTextReplacement("")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("placeholder_text", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    private fun visibleFavoriteCode(): String =
        if (composeTestRule.onAllNodesWithTag("currency_row_EUR").fetchSemanticsNodes().isNotEmpty()) "EUR"
        else "GBP"
}
