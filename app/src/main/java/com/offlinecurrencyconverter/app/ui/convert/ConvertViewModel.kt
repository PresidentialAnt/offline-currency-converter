package com.offlinecurrencyconverter.app.ui.convert

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.offlinecurrencyconverter.app.data.CurrencyInitializer
import com.offlinecurrencyconverter.app.data.PreferencesManager
import com.offlinecurrencyconverter.app.data.local.entity.HistoricalRateEntity
import com.offlinecurrencyconverter.app.domain.model.ConversionResult
import com.offlinecurrencyconverter.app.domain.model.Currency
import com.offlinecurrencyconverter.app.domain.model.isValidExchangeRate
import com.offlinecurrencyconverter.app.domain.repository.CurrencyRepository
import com.offlinecurrencyconverter.app.domain.repository.ExchangeRateRepository
import com.offlinecurrencyconverter.app.domain.repository.HistoricalRateRepository
import com.offlinecurrencyconverter.app.domain.repository.RecentConversionRepository
import com.offlinecurrencyconverter.app.domain.usecase.ConvertCurrencyUseCase
import com.offlinecurrencyconverter.app.ui.components.NumberFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale

data class MultiCurrencyResult(
    val currency: Currency,
    val rate: Double?,
    val convertedAmount: Double?
)

data class ConvertUiState(
    val sourceCurrency: Currency? = null,
    val targetCurrency: Currency? = null,
    val conversionResult: ConversionResult? = null,
    val error: String? = null,
    val isCurrenciesLoading: Boolean = true,
    val currenciesError: String? = null,
    val isRefreshing: Boolean = false,
    val lastSyncTime: Long? = null,
    val recentCurrencies: List<Currency> = emptyList(),
    val historicalRates: List<HistoricalRateEntity> = emptyList(),
    val filteredHistoricalRates: List<HistoricalRateEntity> = emptyList(),
    val selectedDateRange: Int = 30,
    val multiCurrencyConversions: List<MultiCurrencyResult> = emptyList(),
    val multiCurrencyView: Boolean = true,
    val historicalRatesChart: Boolean = true,
    val trendPair: Pair<Currency, Currency>? = null
) {
    val trendSourceCurrency: Currency? get() = trendPair?.first ?: sourceCurrency
    val trendTargetCurrency: Currency? get() = trendPair?.second ?: targetCurrency
}

@OptIn(FlowPreview::class)
@HiltViewModel
class ConvertViewModel @Inject constructor(
    private val convertCurrencyUseCase: ConvertCurrencyUseCase,
    private val currencyRepository: CurrencyRepository,
    private val recentConversionRepository: RecentConversionRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val historicalRateRepository: HistoricalRateRepository,
    private val preferencesManager: PreferencesManager,
    private val currencyInitializer: CurrencyInitializer
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConvertUiState())
    val uiState: StateFlow<ConvertUiState> = _uiState.asStateFlow()

    private val _amount = MutableStateFlow("")
    val amount: StateFlow<String> = _amount.asStateFlow()

    val currencies: StateFlow<List<Currency>> = currencyRepository.getAllCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentConversions: StateFlow<List<ConversionResult>> = recentConversionRepository.getRecentConversions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _recentCurrencies = MutableStateFlow<List<Currency>>(emptyList())
    val recentCurrencies: StateFlow<List<Currency>> = _recentCurrencies.asStateFlow()

    private var historicalRatesJob: Job? = null
    private var observedHistoricalPair: Pair<String, String>? = null
    private var conversionJob: Job? = null
    private var multiCurrencyRatesJob: Job? = null
    private var currencyOrder = emptyList<String>()
    private var previousBases = emptySet<String>()

    init {
        loadSavedCurrencies()
        loadLastSyncTime()
        observeRatesForLastSyncTime()
        loadRecentCurrencies()
        retryLoadingCurrencies()
        loadInitialHistoricalRates()
        loadMultiCurrencyViewPreference()
        loadHistoricalRatesChartPreference()
        loadSavedAmount()
        loadSavedChartDateRange()
        observeAmountForConversion()
    }

    private fun observeAmountForConversion() {
        viewModelScope.launch {
            _amount.debounce(300).collect { amount ->
                val source = _uiState.value.sourceCurrency ?: return@collect
                val target = _uiState.value.targetCurrency ?: return@collect
                val parsedAmount = NumberFormatter.parseConversionAmount(amount)
                if (parsedAmount != null) {
                    performConversion(parsedAmount, source, target)
                }
            }
        }
    }

    private fun loadSavedCurrencies() {
        viewModelScope.launch {
            val list = currencies.first { it.isNotEmpty() }
            val savedSource = preferencesManager.sourceCurrency.first()
            val savedTarget = preferencesManager.targetCurrency.first()
            currencyOrder = preferencesManager.converterCurrencyOrder.first()
            previousBases = preferencesManager.converterPreviousBases.first()

            val source = list.find { it.code == savedSource }
                ?: list.find { it.code == "USD" }
                ?: list.first()
            val target = list.find { it.code == savedTarget }
                ?: list.find { it.code == "EUR" }
                ?: list.getOrNull(1)
                ?: list.first()

            _uiState.value = _uiState.value.copy(sourceCurrency = source, targetCurrency = target)
            NumberFormatter.parseConversionAmount(_amount.value)?.let { performConversion(it, source, target) }
            // Keep collecting so favorite changes made in the picker update the converter.
            currencies.collect {
                reloadMultiCurrencyRates()
            }
        }
    }

    private fun loadInitialHistoricalRates() {
        viewModelScope.launch {
            uiState.first { it.sourceCurrency != null && it.targetCurrency != null }
            loadHistoricalRates()
        }
    }

    fun retryLoadingCurrencies() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isCurrenciesLoading = true,
                currenciesError = null
            )
            val result = currencyInitializer.initializeIfNeeded()
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isCurrenciesLoading = false)
                },
                onFailure = { _ ->
                    _uiState.value = _uiState.value.copy(
                        isCurrenciesLoading = false,
                        currenciesError = "Internet connection is required on first launch to download currency data"
                    )
                }
            )
        }
    }

    private fun loadLastSyncTime() {
        viewModelScope.launch {
            val lastSync = exchangeRateRepository.getLastUpdateTime()
            _uiState.value = _uiState.value.copy(lastSyncTime = lastSync)
        }
    }

    private fun observeRatesForLastSyncTime() {
        viewModelScope.launch {
            exchangeRateRepository.getOfflineAvailableRates().collect { rates ->
                if (rates.isNotEmpty()) {
                    val lastSync = exchangeRateRepository.getLastUpdateTime()
                    _uiState.value = _uiState.value.copy(lastSyncTime = lastSync)
                    val state = _uiState.value
                    val source = state.sourceCurrency
                    val target = state.targetCurrency
                    val amount = NumberFormatter.parseConversionAmount(_amount.value)
                    if (source != null && target != null && amount != null) {
                        performConversion(amount, source, target)
                    }
                    reloadMultiCurrencyRates()
                }
            }
        }
    }

    private fun loadSavedAmount() {
        viewModelScope.launch {
            val saved = preferencesManager.amount.first()
            if (saved.isNotEmpty()) {
                _amount.value = NumberFormatter.formatConversionInput(saved)
                updateMultiCurrencyAmounts()
            }
        }
    }

    private fun loadSavedChartDateRange() {
        viewModelScope.launch {
            val saved = preferencesManager.chartDateRange.first()
            _uiState.value = _uiState.value.copy(selectedDateRange = saved)
            applyDateRangeFilter()
        }
    }

    private fun loadMultiCurrencyViewPreference() {
        viewModelScope.launch {
            preferencesManager.multiCurrencyView.distinctUntilChanged().collect { enabled ->
                _uiState.value = _uiState.value.copy(multiCurrencyView = enabled)
                if (!enabled) {
                    multiCurrencyRatesJob?.cancel()
                    _uiState.value = _uiState.value.copy(multiCurrencyConversions = emptyList())
                } else {
                    reloadMultiCurrencyRates()
                }
            }
        }
    }

    private fun loadHistoricalRatesChartPreference() {
        viewModelScope.launch {
            preferencesManager.historicalRatesChart.distinctUntilChanged().collect { enabled ->
                _uiState.value = _uiState.value.copy(historicalRatesChart = enabled)
                if (enabled) {
                    loadHistoricalRates()
                } else {
                    historicalRatesJob?.cancel()
                    observedHistoricalPair = null
                    _uiState.value = _uiState.value.copy(
                        historicalRates = emptyList(),
                        filteredHistoricalRates = emptyList()
                    )
                }
            }
        }
    }

    private fun loadRecentCurrencies() {
        viewModelScope.launch {
            preferencesManager.recentCurrencies.collect { recentCodes ->
                val allCurrencies = currencies.value
                val recent = recentCodes.mapNotNull { code ->
                    allCurrencies.find { it.code == code }
                }
                _recentCurrencies.value = recent
                _uiState.value = _uiState.value.copy(recentCurrencies = recent)
            }
        }
    }

    fun refreshLastSyncTime() {
        loadLastSyncTime()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true)
            val result = exchangeRateRepository.fetchLatestRates(
                baseCurrency = "EUR",
                targetCurrencies = emptyList()
            )
            if (result.isSuccess) {
                exchangeRateRepository.fetchAndStoreHistoricalRates().onFailure {
                    Log.w(TAG, "Historical sync failed after refresh: ${it.message}")
                }
            }
            result.fold(
                onSuccess = {
                    val lastSync = exchangeRateRepository.getLastUpdateTime()
                    _uiState.value = _uiState.value.copy(
                        isRefreshing = false,
                        lastSyncTime = lastSync
                    )
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(isRefreshing = false)
                }
            )
        }
    }

    fun onAmountChange(newAmount: String) {
        val locale = Locale.getDefault()
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val decimalSep = symbols.decimalSeparator
        val groupingSep = symbols.groupingSeparator
        val filtered = newAmount.filter {
            it.isDigit() || it.isWhitespace() || it == decimalSep || it == groupingSep ||
                it in NumberFormatter.AMOUNT_OPERATORS
        }
        val formatted = NumberFormatter.formatConversionInput(filtered, locale)
        if (_amount.value == formatted) return

        conversionJob?.cancel()
        _amount.value = formatted
        updateMultiCurrencyAmounts()
        if (NumberFormatter.parseConversionAmount(formatted, locale) == null) {
            _uiState.value = _uiState.value.copy(conversionResult = null, error = null)
        }
        viewModelScope.launch { preferencesManager.saveAmount(formatted) }
    }

    fun promoteCurrency(currency: Currency) {
        val current = _uiState.value
        val previousSource = current.sourceCurrency ?: return
        if (currency.code == previousSource.code) return

        val selectedRow = current.multiCurrencyConversions.find { it.currency.code == currency.code }
        val newAmount = if (selectedRow == null) {
            _amount.value
        } else {
            selectedRow.convertedAmount?.let(NumberFormatter::formatRowAmount).orEmpty()
        }
        val newTarget = current.targetCurrency?.takeUnless { it.code == currency.code } ?: previousSource
        val newOrder = (listOf(currency.code, previousSource.code) +
            current.multiCurrencyConversions.map { it.currency.code }).distinct()
        val newPreviousBases = when {
            selectedRow == null -> emptySet()
            currencies.value.any { it.code == previousSource.code && it.isFavorite } -> previousBases
            else -> previousBases + previousSource.code
        }
        val rebasedRows = selectedRow?.rate?.let { selectedRate ->
            val amount = NumberFormatter.parseConversionAmount(newAmount)
            val previousRates = listOf(MultiCurrencyResult(previousSource, 1.0, null)) +
                current.multiCurrencyConversions
            previousRates.filter { it.currency.code != currency.code }.map { row ->
                val rate = row.rate?.div(selectedRate)?.takeIf { it.isValidExchangeRate() }
                row.copy(rate = rate, convertedAmount = convertedAmount(amount, rate))
            }
        }.orEmpty()

        conversionJob?.cancel()
        currencyOrder = newOrder
        previousBases = newPreviousBases
        _amount.value = newAmount
        _uiState.value = current.copy(
            sourceCurrency = currency,
            targetCurrency = newTarget,
            conversionResult = null,
            error = null,
            multiCurrencyConversions = rebasedRows
        )
        reloadMultiCurrencyRates()
        NumberFormatter.parseConversionAmount(newAmount)?.let { performConversion(it, currency, newTarget) }
        loadHistoricalRates()
        viewModelScope.launch {
            preferencesManager.saveConverterRows(currency.code, newTarget.code, newAmount, newOrder, newPreviousBases)
            preferencesManager.addRecentCurrency(currency.code)
        }
    }

    fun onSourceCurrencyChange(currency: Currency) {
        _uiState.value = _uiState.value.copy(
            sourceCurrency = currency, error = null, multiCurrencyConversions = emptyList()
        )
        viewModelScope.launch {
            preferencesManager.saveSourceCurrency(currency.code)
            preferencesManager.addRecentCurrency(currency.code)
        }
        val amount = NumberFormatter.parseConversionAmount(_amount.value, Locale.getDefault())
        if (amount != null) {
            performConversion(amount, currency, _uiState.value.targetCurrency ?: return)
        }
        reloadMultiCurrencyRates()
        loadHistoricalRates()
    }

    fun onTargetCurrencyChange(currency: Currency) {
        _uiState.value = _uiState.value.copy(targetCurrency = currency, error = null)
        viewModelScope.launch {
            preferencesManager.saveTargetCurrency(currency.code)
            preferencesManager.addRecentCurrency(currency.code)
        }
        val amount = NumberFormatter.parseConversionAmount(_amount.value, Locale.getDefault())
        if (amount != null) {
            performConversion(amount, _uiState.value.sourceCurrency ?: return, currency)
        }
        loadHistoricalRates()
    }

    fun onFavoriteToggle(currencyCode: String, isFavorite: Boolean) {
        viewModelScope.launch {
            currencyRepository.updateFavorite(currencyCode, isFavorite)
            if (!isFavorite && currencyCode in previousBases) {
                previousBases = previousBases - currencyCode
                reloadMultiCurrencyRates()
                preferencesManager.removeConverterPreviousBase(currencyCode)
            }
        }
    }

    fun swapCurrencies() {
        val current = _uiState.value
        val newSource = current.targetCurrency
        val newTarget = current.sourceCurrency

        _uiState.value = current.copy(
            sourceCurrency = newSource,
            targetCurrency = newTarget,
            error = null,
            multiCurrencyConversions = emptyList()
        )

        viewModelScope.launch {
            newSource?.let { preferencesManager.saveSourceCurrency(it.code) }
            newTarget?.let { preferencesManager.saveTargetCurrency(it.code) }
        }

        val amount = NumberFormatter.parseConversionAmount(_amount.value, Locale.getDefault())
        if (amount != null && newSource != null && newTarget != null) {
            performConversion(amount, newSource, newTarget)
        }
        reloadMultiCurrencyRates()
        loadHistoricalRates()
    }

    fun onTrendPairChange(source: Currency, target: Currency) {
        if (source.code == target.code) return
        _uiState.value = _uiState.value.copy(trendPair = source to target)
        loadHistoricalRates()
    }

    private fun loadHistoricalRates() {
        val current = _uiState.value
        if (!current.historicalRatesChart) return
        val source = current.trendSourceCurrency ?: return
        val target = current.trendTargetCurrency ?: return
        val codes = source.code to target.code
        if (observedHistoricalPair == codes && historicalRatesJob?.isActive == true) return

        if (observedHistoricalPair != codes) {
            _uiState.value = current.copy(historicalRates = emptyList(), filteredHistoricalRates = emptyList())
            observedHistoricalPair = codes
        }
        historicalRatesJob?.cancel()
        historicalRatesJob = viewModelScope.launch {
            historicalRateRepository.observeHistoricalRates(source.code, target.code)
                .collect { rates ->
                    _uiState.value = _uiState.value.copy(historicalRates = rates)
                    applyDateRangeFilter()
                }
        }
    }

    fun onDateRangeChange(days: Int) {
        _uiState.value = _uiState.value.copy(selectedDateRange = days)
        applyDateRangeFilter()
        viewModelScope.launch {
            preferencesManager.saveChartDateRange(days)
        }
    }

    private fun applyDateRangeFilter() {
        val allRates = _uiState.value.historicalRates
        val days = _uiState.value.selectedDateRange
        val latest = allRates.lastOrNull()?.let { LocalDate.parse(it.date) }
        val cutoff = latest?.minusDays(days.toLong() - 1)?.toString().orEmpty()
        val filtered = allRates.filter { it.date >= cutoff }
        _uiState.value = _uiState.value.copy(filteredHistoricalRates = filtered)
    }

    private fun performConversion(amount: Double, source: Currency, target: Currency) {
        conversionJob?.cancel()
        conversionJob = viewModelScope.launch {
            val result = convertCurrencyUseCase(amount, source, target)
            result.fold(
                onSuccess = { conversion ->
                    _uiState.value = _uiState.value.copy(
                        conversionResult = conversion,
                        error = null
                    )
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        conversionResult = null,
                        error = error.message
                    )
                }
            )
        }
    }

    private fun reloadMultiCurrencyRates() {
        val current = _uiState.value
        val source = current.sourceCurrency ?: return
        if (!current.multiCurrencyView) return

        multiCurrencyRatesJob?.cancel()
        val positions = currencyOrder.withIndex().associate { it.value to it.index }
        val comparisons = currencies.value
            .filter { it.code != source.code && (it.isFavorite || it.code in previousBases) }
            .sortedBy { positions[it.code] ?: Int.MAX_VALUE }
        val currentRows = current.multiCurrencyConversions.associateBy { it.currency.code }
        _uiState.value = current.copy(multiCurrencyConversions = comparisons.map { currency ->
            currentRows[currency.code]?.copy(currency = currency)
                ?: MultiCurrencyResult(currency, rate = null, convertedAmount = null)
        })
        if (comparisons.isEmpty()) return

        multiCurrencyRatesJob = viewModelScope.launch {
            val rates = exchangeRateRepository.getAllRatesForCurrency(source.code)
                .filter { it.rate.isValidExchangeRate() }
                .associate { it.targetCurrency to it.rate }
            val amount = NumberFormatter.parseConversionAmount(_amount.value)
            val conversions = comparisons.map { currency ->
                val rate = rates[currency.code]
                MultiCurrencyResult(currency, rate, convertedAmount(amount, rate))
            }

            _uiState.value = _uiState.value.copy(multiCurrencyConversions = conversions)
        }
    }

    private fun updateMultiCurrencyAmounts() {
        val current = _uiState.value
        val amount = NumberFormatter.parseConversionAmount(_amount.value)
        _uiState.value = current.copy(multiCurrencyConversions = current.multiCurrencyConversions.map { row ->
            row.copy(convertedAmount = convertedAmount(amount, row.rate))
        })
    }

    private fun convertedAmount(amount: Double?, rate: Double?): Double? {
        if (amount == null || rate == null) return null
        return (amount * rate).takeIf { it.isFinite() && it >= 0.0 }
    }

    fun saveConversion() {
        val result = _uiState.value.conversionResult ?: return
        viewModelScope.launch {
            recentConversionRepository.saveConversion(result)
        }
    }

    companion object {
        private const val TAG = "ConvertViewModel"
    }
}
