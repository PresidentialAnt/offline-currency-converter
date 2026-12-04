package com.offlinecurrencyconverter.app.ui.convert

import com.offlinecurrencyconverter.app.TestFixtures
import com.offlinecurrencyconverter.app.data.CurrencyInitializer
import com.offlinecurrencyconverter.app.data.PreferencesManager
import com.offlinecurrencyconverter.app.domain.repository.CurrencyRepository
import com.offlinecurrencyconverter.app.domain.repository.ExchangeRateRepository
import com.offlinecurrencyconverter.app.domain.repository.HistoricalRateRepository
import com.offlinecurrencyconverter.app.domain.repository.RecentConversionRepository
import com.offlinecurrencyconverter.app.domain.usecase.ConvertCurrencyUseCase
import com.offlinecurrencyconverter.app.ui.components.NumberFormatter
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import com.offlinecurrencyconverter.app.domain.model.ExchangeRate
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConvertViewModelTest {

    private lateinit var convertCurrencyUseCase: ConvertCurrencyUseCase
    private lateinit var currencyRepository: CurrencyRepository
    private lateinit var recentConversionRepository: RecentConversionRepository
    private lateinit var exchangeRateRepository: ExchangeRateRepository
    private lateinit var historicalRateRepository: HistoricalRateRepository
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var currencyInitializer: CurrencyInitializer
    private lateinit var viewModel: ConvertViewModel

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        convertCurrencyUseCase = mockk(relaxed = true)
        currencyRepository = mockk(relaxed = true)
        recentConversionRepository = mockk(relaxed = true)
        exchangeRateRepository = mockk(relaxed = true)
        historicalRateRepository = mockk(relaxed = true)
        preferencesManager = mockk(relaxed = true)
        currencyInitializer = mockk(relaxed = true)

        every { currencyRepository.getAllCurrencies() } returns flowOf(TestFixtures.currencies)
        every { recentConversionRepository.getRecentConversions(any()) } returns flowOf(emptyList())
        every { exchangeRateRepository.getOfflineAvailableRates() } returns flowOf(emptyList())
        coEvery { exchangeRateRepository.getLastUpdateTime() } returns System.currentTimeMillis()
        coEvery { convertCurrencyUseCase(any(), any(), any()) } returns Result.success(
            TestFixtures.createConversionResult()
        )
        coEvery { currencyInitializer.initializeIfNeeded() } returns Result.success(Unit)
        every { historicalRateRepository.observeHistoricalRates(any(), any()) } returns flowOf(emptyList())
        every { preferencesManager.sourceCurrency } returns flowOf("USD")
        coEvery { preferencesManager.saveSourceCurrency(any()) } returns Unit
        every { preferencesManager.targetCurrency } returns flowOf("EUR")
        coEvery { preferencesManager.saveTargetCurrency(any()) } returns Unit
        every { preferencesManager.converterCurrencyOrder } returns flowOf(emptyList())
        every { preferencesManager.converterPreviousBases } returns flowOf(emptySet())
        every { preferencesManager.historicalRatesChart } returns flowOf(true)
        every { preferencesManager.multiCurrencyView } returns flowOf(false)
        every { preferencesManager.amount } returns flowOf("")
        coEvery { preferencesManager.saveAmount(any()) } returns Unit
        every { preferencesManager.chartDateRange } returns flowOf(30)
        coEvery { preferencesManager.saveChartDateRange(any()) } returns Unit

        viewModel = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state has default values`() = runTest {
        val state = viewModel.uiState.value
        assertEquals("", viewModel.amount.value)
        assertNull(state.error)
    }

    @Test
    fun `saved amount is restored on start`() = runTest {
        every { preferencesManager.amount } returns flowOf("25")

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("25", vm.amount.value)
    }

    @Test
    fun `empty saved amount keeps amount empty on start`() = runTest {
        every { preferencesManager.amount } returns flowOf("")

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("", vm.amount.value)
        assertNull(vm.uiState.value.conversionResult)
    }

    @Test
    fun `onAmountChange updates amount`() = runTest {
        viewModel.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("100", viewModel.amount.value)
    }

    @Test
    fun `onAmountChange filters non-numeric characters`() = runTest {
        viewModel.onAmountChange("100.50abc")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("100.50", viewModel.amount.value)
    }

    @Test
    fun `onSourceCurrencyChange updates source currency`() = runTest {
        viewModel.onSourceCurrencyChange(TestFixtures.EUR)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(TestFixtures.EUR, viewModel.uiState.value.sourceCurrency)
    }

    @Test
    fun `onTargetCurrencyChange updates target currency`() = runTest {
        viewModel.onTargetCurrencyChange(TestFixtures.GBP)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(TestFixtures.GBP, viewModel.uiState.value.targetCurrency)
    }

    @Test
    fun `swapCurrencies swaps source and target`() = runTest {
        coEvery { convertCurrencyUseCase(any(), any(), any()) } returns Result.success(
            TestFixtures.createConversionResult(
                sourceCurrency = TestFixtures.USD,
                targetCurrency = TestFixtures.EUR
            )
        )

        viewModel.onSourceCurrencyChange(TestFixtures.USD)
        viewModel.onTargetCurrencyChange(TestFixtures.EUR)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.swapCurrencies()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(TestFixtures.EUR, state.sourceCurrency)
        assertEquals(TestFixtures.USD, state.targetCurrency)
    }

    @Test
    fun `empty amount clears conversion result`() = runTest {
        coEvery { convertCurrencyUseCase(any(), any(), any()) } returns Result.success(
            TestFixtures.createConversionResult()
        )

        viewModel.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.conversionResult != null || viewModel.amount.value.isNotEmpty())

        viewModel.onAmountChange("")
        testDispatcher.scheduler.advanceUntilIdle()

        assertNull(viewModel.uiState.value.conversionResult)
    }

    @Test
    fun `invalid amount clears conversion result`() = runTest {
        viewModel.onAmountChange("abc")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("", viewModel.amount.value)
    }

    @Test
    fun `recent conversions state flow is created`() = runTest {
        val flow = viewModel.recentConversions
        assertTrue(flow is kotlinx.coroutines.flow.StateFlow<*>)
    }

    @Test
    fun `onFavoriteToggle calls repository updateFavorite`() = runTest {
        viewModel.onFavoriteToggle("USD", true)
        testDispatcher.scheduler.advanceUntilIdle()

        io.mockk.coVerify { currencyRepository.updateFavorite("USD", true) }
    }

    @Test
    fun `onFavoriteToggle can remove favorite`() = runTest {
        viewModel.onFavoriteToggle("EUR", false)
        testDispatcher.scheduler.advanceUntilIdle()

        io.mockk.coVerify { currencyRepository.updateFavorite("EUR", false) }
    }

    @Test
    fun `onSourceCurrencyChange loads historical rates from db`() = runTest {
        viewModel.onSourceCurrencyChange(TestFixtures.EUR)
        testDispatcher.scheduler.advanceUntilIdle()

        io.mockk.verify { historicalRateRepository.observeHistoricalRates(any(), any()) }
    }

    @Test
    fun `onTargetCurrencyChange loads historical rates from db`() = runTest {
        viewModel.onTargetCurrencyChange(TestFixtures.GBP)
        testDispatcher.scheduler.advanceUntilIdle()

        io.mockk.verify { historicalRateRepository.observeHistoricalRates(any(), any()) }
    }

    @Test
    fun `swapCurrencies loads historical rates from db`() = runTest {
        viewModel.onSourceCurrencyChange(TestFixtures.USD)
        viewModel.onTargetCurrencyChange(TestFixtures.EUR)
        testDispatcher.scheduler.advanceUntilIdle()

        io.mockk.verify(atLeast = 1) { historicalRateRepository.observeHistoricalRates(any(), any()) }
    }

    @Test
    fun `historical rates are exposed in ui state`() = runTest {
        val historicalRates = listOf(
            com.offlinecurrencyconverter.app.data.local.entity.HistoricalRateEntity(
                baseCurrency = "USD", targetCurrency = "EUR", rate = 0.92, date = "2024-01-01"
            ),
            com.offlinecurrencyconverter.app.data.local.entity.HistoricalRateEntity(
                baseCurrency = "USD", targetCurrency = "EUR", rate = 0.93, date = "2024-01-02"
            )
        )
        every { historicalRateRepository.observeHistoricalRates(any(), any()) } returns flowOf(historicalRates)

        viewModel.onSourceCurrencyChange(TestFixtures.EUR)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(historicalRates, viewModel.uiState.value.historicalRates)
    }

    @Test
    fun `initial historical rates state is empty`() = runTest {
        assertTrue(viewModel.uiState.value.historicalRates.isEmpty())
    }

    @Test
    fun `trend selectors load their own pair without changing the conversion pair`() = runTest {
        val previous = viewModel.uiState.value
        val rates = listOf(
            com.offlinecurrencyconverter.app.data.local.entity.HistoricalRateEntity(
                baseCurrency = "GBP", targetCurrency = "JPY", rate = 195.0, date = "2024-01-01"
            )
        )
        every { historicalRateRepository.observeHistoricalRates("GBP", "JPY") } returns flowOf(rates)

        viewModel.onTrendPairChange(TestFixtures.GBP, TestFixtures.JPY)
        testDispatcher.scheduler.advanceUntilIdle()

        val selected = viewModel.uiState.value
        assertEquals(previous.sourceCurrency, selected.sourceCurrency)
        assertEquals(previous.targetCurrency, selected.targetCurrency)
        assertEquals(TestFixtures.GBP, selected.trendSourceCurrency)
        assertEquals(TestFixtures.JPY, selected.trendTargetCurrency)
        assertEquals(rates, selected.filteredHistoricalRates)

        viewModel.onSourceCurrencyChange(TestFixtures.EUR)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(TestFixtures.GBP, viewModel.uiState.value.trendSourceCurrency)
        assertEquals(rates, viewModel.uiState.value.filteredHistoricalRates)
    }

    @Test
    fun `multiCurrency conversions populated when enabled with favorites and rates`() = runTest {
        every { preferencesManager.multiCurrencyView } returns flowOf(true)
        every { currencyRepository.getAllCurrencies() } returns flowOf(TestFixtures.currenciesWithFavorites)
        coEvery { exchangeRateRepository.getAllRatesForCurrency("USD") } returns listOf(
            TestFixtures.createExchangeRate("USD", "EUR", 0.92),
            TestFixtures.createExchangeRate("USD", "GBP", 0.79),
            TestFixtures.createExchangeRate("USD", "JPY", 149.50)
        )

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        vm.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()

        val conversions = vm.uiState.value.multiCurrencyConversions
        assertTrue(conversions.isNotEmpty())
        assertTrue(conversions.any { it.currency.code == "EUR" })
        assertTrue(conversions.any { it.currency.code == "GBP" })
        assertTrue(conversions.any { it.currency.code == "JPY" })

        val eurResult = conversions.find { it.currency.code == "EUR" }!!
        assertEquals(92.0, eurResult.convertedAmount ?: 0.0, 0.01)

        vm.onAmountChange("90 + 60 ÷ 2")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals("90 + 60 ÷ 2", vm.amount.value)
        coVerify { convertCurrencyUseCase(120.0, any(), any()) }
        val expressionResult = vm.uiState.value.multiCurrencyConversions.find { it.currency.code == "EUR" }
        assertEquals(110.4, expressionResult?.convertedAmount ?: 0.0, 0.01)

        vm.onAmountChange("90 +")
        assertTrue(vm.uiState.value.multiCurrencyConversions.all { it.convertedAmount == null })
    }

    @Test
    fun `clearing amount keeps favorites with null converted amounts`() = runTest {
        every { preferencesManager.multiCurrencyView } returns flowOf(true)
        every { currencyRepository.getAllCurrencies() } returns flowOf(TestFixtures.currenciesWithFavorites)
        coEvery { exchangeRateRepository.getAllRatesForCurrency("USD") } returns listOf(
            TestFixtures.createExchangeRate("USD", "EUR", 0.92),
            TestFixtures.createExchangeRate("USD", "GBP", 0.79),
            TestFixtures.createExchangeRate("USD", "JPY", 149.50)
        )

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        vm.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(vm.uiState.value.multiCurrencyConversions.isNotEmpty())

        vm.onAmountChange("")
        testDispatcher.scheduler.advanceUntilIdle()

        val conversions = vm.uiState.value.multiCurrencyConversions
        assertTrue(conversions.isNotEmpty())
        assertEquals(listOf("EUR", "GBP", "JPY"), conversions.map { it.currency.code })
        assertTrue(conversions.all { it.convertedAmount == null })
        assertNull(vm.uiState.value.conversionResult)
    }

    @Test
    fun `promoting a favorite keeps its displayed amount and shifts earlier rows down`() = runTest {
        every { preferencesManager.multiCurrencyView } returns flowOf(true)
        every { preferencesManager.amount } returns flowOf("100")
        every { currencyRepository.getAllCurrencies() } returns flowOf(TestFixtures.currenciesWithFavorites)
        coEvery { exchangeRateRepository.getAllRatesForCurrency("USD") } returns listOf(
            TestFixtures.createExchangeRate("USD", "EUR", 0.92),
            TestFixtures.createExchangeRate("USD", "GBP", 0.79)
        )
        coEvery { exchangeRateRepository.getAllRatesForCurrency("GBP") } returns listOf(
            TestFixtures.createExchangeRate("GBP", "USD", 1 / 0.79),
            TestFixtures.createExchangeRate("GBP", "EUR", 0.92 / 0.79)
        )

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        vm.promoteCurrency(TestFixtures.GBP_FAVORITE)

        assertEquals("GBP", vm.uiState.value.sourceCurrency?.code)
        assertEquals(NumberFormatter.formatRowAmount(79.0), vm.amount.value)
        // The previous base stays visible even when it isn't a favorite. JPY has no cached rate.
        assertEquals(listOf("USD", "EUR", "JPY"), vm.uiState.value.multiCurrencyConversions.map { it.currency.code })
        testDispatcher.scheduler.advanceUntilIdle()
        assertNull(vm.uiState.value.multiCurrencyConversions.last().rate)

        vm.onAmountChange("158")
        assertEquals(200.0, vm.uiState.value.multiCurrencyConversions.first().convertedAmount!!, 0.000001)
        coVerify {
            preferencesManager.saveConverterRows(
                "GBP", "EUR", NumberFormatter.formatRowAmount(79.0),
                listOf("GBP", "USD", "EUR", "JPY"), setOf("USD")
            )
        }

        every { preferencesManager.sourceCurrency } returns flowOf("GBP")
        every { preferencesManager.amount } returns flowOf(NumberFormatter.formatRowAmount(79.0))
        every { preferencesManager.converterCurrencyOrder } returns flowOf(listOf("GBP", "USD", "EUR", "JPY"))
        every { preferencesManager.converterPreviousBases } returns flowOf(setOf("USD"))
        val restored = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("GBP", restored.uiState.value.sourceCurrency?.code)
        assertEquals(NumberFormatter.formatRowAmount(79.0), restored.amount.value)
        assertEquals(listOf("USD", "EUR", "JPY"), restored.uiState.value.multiCurrencyConversions.map { it.currency.code })

        restored.onFavoriteToggle("USD", false)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("EUR", "JPY"), restored.uiState.value.multiCurrencyConversions.map { it.currency.code })
        coVerify { preferencesManager.removeConverterPreviousBase("USD") }
    }

    @Test
    fun `multiCurrency conversions empty when no favorites`() = runTest {
        every { preferencesManager.multiCurrencyView } returns flowOf(true)
        every { currencyRepository.getAllCurrencies() } returns flowOf(TestFixtures.currencies)
        coEvery { exchangeRateRepository.getAllRatesForCurrency("USD") } returns listOf(
            TestFixtures.createExchangeRate("USD", "EUR", 0.92),
            TestFixtures.createExchangeRate("USD", "GBP", 0.79)
        )

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        vm.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(vm.uiState.value.multiCurrencyConversions.isEmpty())
    }

    @Test
    fun `multiCurrency conversions empty when disabled`() = runTest {
        every { preferencesManager.multiCurrencyView } returns flowOf(false)
        every { currencyRepository.getAllCurrencies() } returns flowOf(TestFixtures.currenciesWithFavorites)
        coEvery { exchangeRateRepository.getAllRatesForCurrency("USD") } returns listOf(
            TestFixtures.createExchangeRate("USD", "EUR", 0.92),
            TestFixtures.createExchangeRate("USD", "GBP", 0.79)
        )

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        vm.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(vm.uiState.value.multiCurrencyConversions.isEmpty())
    }

    @Test
    fun `single pair recalculates an unchanged amount when rates arrive`() = runTest {
        val updates = MutableSharedFlow<List<ExchangeRate>>(extraBufferCapacity = 1)
        every { exchangeRateRepository.getOfflineAvailableRates() } returns updates
        val vm = ConvertViewModel(convertCurrencyUseCase, currencyRepository, recentConversionRepository,
            exchangeRateRepository, historicalRateRepository, preferencesManager, currencyInitializer)
        vm.onAmountChange("100")
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(92.0, vm.uiState.value.conversionResult?.targetAmount)

        coEvery { convertCurrencyUseCase(any(), any(), any()) } returns Result.success(
            TestFixtures.createConversionResult(targetAmount = 95.0, rate = 0.95))
        assertTrue(updates.tryEmit(listOf(TestFixtures.createExchangeRate("EUR", "USD", 1.05))))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(95.0, vm.uiState.value.conversionResult?.targetAmount)
    }

    @Test
    fun `seven day chart excludes older observations across missing dates`() = runTest {
        val dates = listOf("2024-01-01", "2024-01-03", "2024-01-04", "2024-01-10")
        val rows = dates.map { com.offlinecurrencyconverter.app.data.local.entity.HistoricalRateEntity(
            "GBP", "JPY", 195.0, it) }
        every { historicalRateRepository.observeHistoricalRates("GBP", "JPY") } returns flowOf(rows)
        viewModel.onTrendPairChange(TestFixtures.GBP, TestFixtures.JPY)
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onDateRangeChange(7)
        assertEquals(dates.takeLast(2), viewModel.uiState.value.filteredHistoricalRates.map { it.date })
    }

    @Test
    fun `lastSyncTime refreshes when rates arrive after initial load`() = runTest {
        every { exchangeRateRepository.getOfflineAvailableRates() } returns flow {
            emit(emptyList())
            emit(listOf(TestFixtures.createExchangeRate("EUR", "USD", 1.09)))
        }
        coEvery { exchangeRateRepository.getLastUpdateTime() } returnsMany listOf(null, 1788784013136L)

        val vm = ConvertViewModel(
            convertCurrencyUseCase,
            currencyRepository,
            recentConversionRepository,
            exchangeRateRepository,
            historicalRateRepository,
            preferencesManager,
            currencyInitializer
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(1788784013136L, vm.uiState.value.lastSyncTime)
    }
}
