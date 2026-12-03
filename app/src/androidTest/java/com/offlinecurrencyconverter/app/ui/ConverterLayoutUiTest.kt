package com.offlinecurrencyconverter.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.offlinecurrencyconverter.app.domain.model.Currency
import com.offlinecurrencyconverter.app.ui.components.ConversionAmountEditor
import com.offlinecurrencyconverter.app.ui.components.FavoriteCurrencyRow
import com.offlinecurrencyconverter.app.ui.components.NumberFormatter
import com.offlinecurrencyconverter.app.ui.convert.ConvertScreen
import com.offlinecurrencyconverter.app.ui.convert.ConvertUiState
import com.offlinecurrencyconverter.app.ui.convert.ConvertViewModel
import com.offlinecurrencyconverter.app.ui.convert.MultiCurrencyResult
import com.offlinecurrencyconverter.app.ui.theme.OfflineCurrencyConverterTheme
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ConverterLayoutUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun holdingAConvertedRowCopiesItsDisplayedAmount() {
        val source = Currency(code = "USD", name = "US Dollar", symbol = "$")
        val target = Currency(code = "EUR", name = "Euro", symbol = "€")
        val clipboard = mockk<Clipboard>()
        val copied = slot<ClipEntry>()
        coEvery { clipboard.setClipEntry(capture(copied)) } returns Unit
        var promotions = 0
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                OfflineCurrencyConverterTheme {
                    FavoriteCurrencyRow(
                        row = MultiCurrencyResult(target, rate = 0.925, convertedAmount = 92.5),
                        source = source,
                        amount = "100",
                        onAmountChange = {},
                        amountEditor = ConversionAmountEditor(),
                        onPromote = { promotions++ },
                        onOpenPicker = {},
                        editAmount = false,
                        onEditStarted = {},
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("currency_row_EUR").performTouchInput { longClick() }
        composeTestRule.runOnIdle {
            assertEquals(NumberFormatter.formatRowAmount(92.5), copied.captured.clipData.getItemAt(0).text.toString())
            assertEquals(0, promotions)
        }
    }

    @Test
    fun scrollingFavoritesKeepsTheBaseCurrencyPinned() {
        val source = Currency(code = "USD", name = "US Dollar", symbol = "$")
        val favorites = listOf("EUR", "GBP", "JPY", "CNY", "CAD", "AUD", "CHF").map { code ->
            Currency(code = code, name = code, symbol = code, isFavorite = true)
        }
        val state = ConvertUiState(
            sourceCurrency = source,
            targetCurrency = favorites.first(),
            isCurrenciesLoading = false,
            multiCurrencyConversions = favorites.map { MultiCurrencyResult(it, 1.0, 100.0) }
        )
        val viewModel = mockk<ConvertViewModel>(relaxUnitFun = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.currencies } returns MutableStateFlow(listOf(source) + favorites)
        every { viewModel.amount } returns MutableStateFlow("100")
        every { viewModel.recentConversions } returns MutableStateFlow(emptyList())

        renderConverter(viewModel)

        val sourceRow = composeTestRule.onNodeWithTag("source_row_USD")
        val addRow = composeTestRule.onNodeWithTag("add_favorite_row")
        val initialTop = sourceRow.fetchSemanticsNode().boundsInRoot.top
        val initialAddTop = addRow.fetchSemanticsNode().boundsInRoot.top
        composeTestRule.onNodeWithTag("converter_list").performScrollToIndex(favorites.size)

        composeTestRule.onNodeWithTag("currency_row_CHF").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trend_tab").assertIsDisplayed()
        sourceRow.assertIsDisplayed()
        addRow.assertIsDisplayed()
        assertEquals(initialTop, sourceRow.fetchSemanticsNode().boundsInRoot.top, 1f)
        assertEquals(initialAddTop, addRow.fetchSemanticsNode().boundsInRoot.top, 1f)
    }

    @Test
    fun addFavoriteRowAddsACurrencyWhileKeepingThePinnedBase() {
        val source = Currency(code = "USD", name = "US Dollar", symbol = "$", isFavorite = true)
        val favorite = Currency(code = "EUR", name = "Euro", symbol = "€", isFavorite = true)
        val candidate = Currency(code = "JPY", name = "Japanese Yen", symbol = "¥")
        val currencies = MutableStateFlow(listOf(source, favorite, candidate))
        val state = MutableStateFlow(ConvertUiState(
            sourceCurrency = source,
            targetCurrency = favorite,
            multiCurrencyConversions = listOf(MultiCurrencyResult(favorite, 1.0, 100.0))
        ))
        val viewModel = mockk<ConvertViewModel>(relaxUnitFun = true)
        every { viewModel.uiState } returns state
        every { viewModel.currencies } returns currencies
        every { viewModel.amount } returns MutableStateFlow("100")
        every { viewModel.recentConversions } returns MutableStateFlow(emptyList())
        every { viewModel.onFavoriteToggle("JPY", true) } answers {
            val added = candidate.copy(isFavorite = true)
            currencies.value = currencies.value.map { if (it.code == added.code) added else it }
            state.value = state.value.copy(
                multiCurrencyConversions = state.value.multiCurrencyConversions +
                    MultiCurrencyResult(added, 150.0, 15_000.0)
            )
        }
        every { viewModel.onFavoriteToggle(any(), false) } answers {
            val code = firstArg<String>()
            currencies.value = currencies.value.map { if (it.code == code) it.copy(isFavorite = false) else it }
            state.value = state.value.copy(
                multiCurrencyConversions = state.value.multiCurrencyConversions.filterNot { it.currency.code == code }
            )
        }

        renderConverter(viewModel)

        val addRow = composeTestRule.onNodeWithTag("add_favorite_row")
        composeTestRule.onNodeWithTag("currency_row_EUR").assertIsDisplayed()
        addRow.performClick()
        composeTestRule.onNodeWithText("JPY").performClick()

        composeTestRule.onNodeWithTag("currency_picker_sheet").assertDoesNotExist()
        composeTestRule.onNodeWithTag("currency_row_JPY").assertIsDisplayed()
        composeTestRule.onNodeWithTag("source_row_USD").assertIsDisplayed()
        composeTestRule.onNodeWithTag("currency_row_JPY").performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("currency_row_JPY").assertDoesNotExist()
        composeTestRule.onNodeWithTag("currency_row_EUR").performTouchInput { swipeRight() }
        composeTestRule.onNodeWithTag("currency_row_EUR").assertDoesNotExist()
        addRow.assertIsDisplayed()
        addRow.performClick()
        composeTestRule.onNodeWithText("JPY").performClick()
        composeTestRule.onNodeWithTag("currency_row_JPY").assertIsDisplayed()
        verify(exactly = 2) { viewModel.onFavoriteToggle("JPY", true) }
        verify(exactly = 1) { viewModel.onFavoriteToggle("JPY", false) }
        verify(exactly = 1) { viewModel.onFavoriteToggle("EUR", false) }
    }

    private fun renderConverter(viewModel: ConvertViewModel) {
        composeTestRule.setContent {
            OfflineCurrencyConverterTheme {
                Box(Modifier.height(500.dp)) {
                    ConvertScreen(viewModel = viewModel)
                }
            }
        }
    }
}
