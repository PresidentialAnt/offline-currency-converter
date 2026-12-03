package com.offlinecurrencyconverter.app.ui.convert

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.offlinecurrencyconverter.app.R
import com.offlinecurrencyconverter.app.domain.model.Currency
import com.offlinecurrencyconverter.app.ui.components.CalculatorKeypad
import com.offlinecurrencyconverter.app.ui.components.CalculatorTextInput
import com.offlinecurrencyconverter.app.ui.components.ConversionAmountEditor
import com.offlinecurrencyconverter.app.ui.components.ConversionCard
import com.offlinecurrencyconverter.app.ui.components.CurrencyPickerBottomSheet
import com.offlinecurrencyconverter.app.ui.components.CurrencySelectorButton
import com.offlinecurrencyconverter.app.ui.components.FavoriteCurrencyRow
import com.offlinecurrencyconverter.app.ui.components.LastSyncInfo
import com.offlinecurrencyconverter.app.ui.components.RateChart
import com.offlinecurrencyconverter.app.ui.components.RateChartSummary
import com.offlinecurrencyconverter.app.ui.components.RecentConversionItem
import com.offlinecurrencyconverter.app.ui.components.SwipeToRemoveFavorite

private enum class TrendCurrencySide { Source, Target }

@OptIn(ExperimentalMaterialApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ConvertScreen(
    onNavigateToSettings: () -> Unit = {},
    viewModel: ConvertViewModel = hiltViewModel()
) {
    val uiState = viewModel.uiState.collectAsState().value
    val amount = viewModel.amount.collectAsState().value
    val currencies = viewModel.currencies.collectAsState().value
    val recentConversions = viewModel.recentConversions.collectAsState().value

    var showSourceCurrencyPicker by remember { mutableStateOf(false) }
    var showTargetCurrencyPicker by remember { mutableStateOf(false) }
    var showAddFavoritePicker by rememberSaveable { mutableStateOf(false) }
    var trendCurrencyPicker by rememberSaveable { mutableStateOf<TrendCurrencySide?>(null) }
    var pickerCurrency by remember { mutableStateOf<Currency?>(null) }
    var currencyToEdit by remember { mutableStateOf<String?>(null) }
    var trendSelected by rememberSaveable(uiState.historicalRatesChart) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val amountEditor = remember { ConversionAmountEditor() }
    val listState = rememberLazyListState()
    val source = uiState.sourceCurrency
    val showTrend = uiState.historicalRatesChart && trendSelected
    val availableCurrencies = remember(currencies) { currencies.filterNot { it.isFavorite } }

    BackHandler(enabled = showTrend) { trendSelected = false }
    BackHandler(enabled = !showTrend && amountEditor.isFocused) { focusManager.clearFocus() }

    fun promoteCurrency(currency: Currency, editAmount: Boolean) {
        if (currency.code == source?.code) return
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            listState.requestScrollToItem(0)
        }
        currencyToEdit = currency.code.takeIf { editAmount }
        viewModel.promoteCurrency(currency)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLastSyncTime()
    }

    if (uiState.currenciesError != null && currencies.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = uiState.currenciesError!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("currencies_error")
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = viewModel::retryLoadingCurrencies,
                    modifier = Modifier.testTag("retry_button")
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        }
    } else if (currencies.isEmpty() || source == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.testTag("loading_indicator"))
        }
    } else {
        val pullRefreshState = rememberPullRefreshState(
            refreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh
        )
        val colors = MaterialTheme.colorScheme
        val isDark = colors.background.luminance() < 0.5f
        val background = if (uiState.multiCurrencyView && isDark) Color(0xFF0B0B0B) else colors.background
        val rowColor = if (isDark) Color(0xFF181818) else colors.surfaceContainer
        Column(modifier = Modifier.fillMaxSize().background(background)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.currency_converter),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).testTag("currency_converter_header")
                )
                IconButton(
                    onClick = onNavigateToSettings,
                    modifier = Modifier.testTag("open_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.nav_settings)
                    )
                }
            }
            if (uiState.historicalRatesChart) {
                PrimaryTabRow(
                    selectedTabIndex = if (showTrend) 1 else 0,
                    containerColor = background
                ) {
                    Tab(
                        selected = !showTrend,
                        onClick = { trendSelected = false },
                        modifier = Modifier.testTag("convert_tab"),
                        text = { Text(stringResource(R.string.nav_convert)) }
                    )
                    Tab(
                        selected = showTrend,
                        onClick = {
                            focusManager.clearFocus()
                            currencyToEdit = null
                            trendSelected = true
                        },
                        modifier = Modifier.testTag("trend_tab"),
                        text = { Text(stringResource(R.string.nav_trend)) }
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f).pullRefresh(pullRefreshState)) {
                if (showTrend) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)
                    ) {
                        TrendChartCard(
                            source = uiState.trendSourceCurrency,
                            target = uiState.trendTargetCurrency,
                            onSourceClick = { trendCurrencyPicker = TrendCurrencySide.Source },
                            onTargetClick = { trendCurrencyPicker = TrendCurrencySide.Target },
                            selectedDays = uiState.selectedDateRange,
                            onDateRangeChange = viewModel::onDateRangeChange,
                            dataPoints = uiState.filteredHistoricalRates.map { it.date to it.rate }
                        )
                    }
                } else {
                    CalculatorTextInput {
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f).fillMaxWidth().testTag("converter_list"),
                                contentPadding = PaddingValues(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = if (uiState.multiCurrencyView) 0.dp else 8.dp,
                                    bottom = 8.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (uiState.multiCurrencyView) {
                                    val comparisons = uiState.multiCurrencyConversions
                                    val currencyRow: @Composable (MultiCurrencyResult) -> Unit = { row ->
                                        FavoriteCurrencyRow(
                                            row = row,
                                            source = source,
                                            amount = amount,
                                            onAmountChange = viewModel::onAmountChange,
                                                amountEditor = amountEditor,
                                            onPromote = { promoteCurrency(row.currency, editAmount = true) },
                                            onOpenPicker = {
                                                pickerCurrency = row.currency
                                                showSourceCurrencyPicker = true
                                            },
                                            editAmount = currencyToEdit == row.currency.code,
                                            onEditStarted = { currencyToEdit = null },
                                            containerColor = rowColor
                                        )
                                    }
                                    stickyHeader(key = source.code) {
                                        Column(
                                            modifier = Modifier
                                                .zIndex(1f)
                                                .animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(260))
                                                .fillMaxWidth()
                                                .background(background)
                                                .padding(vertical = 8.dp)
                                        ) {
                                            currencyRow(MultiCurrencyResult(source, rate = null, convertedAmount = null))
                                            HorizontalDivider(
                                                modifier = Modifier.padding(top = 8.dp),
                                                color = colors.onSurface.copy(alpha = 0.12f)
                                            )
                                        }
                                    }
                                    items(comparisons, key = { it.currency.code }) { row ->
                                        SwipeToRemoveFavorite(
                                            onRemove = { viewModel.onFavoriteToggle(row.currency.code, false) },
                                            modifier = Modifier.animateItem(placementSpec = tween(260))
                                        ) {
                                            currencyRow(row)
                                        }
                                    }
                                    item {
                                        LastSyncInfo(uiState.lastSyncTime, modifier = Modifier.padding(horizontal = 4.dp))
                                    }
                                } else {
                                    item {
                                        ConversionCard(
                                            amount = amount,
                                            onAmountChange = viewModel::onAmountChange,
                                            amountEditor = amountEditor,
                                            sourceCurrency = source,
                                            targetCurrency = uiState.targetCurrency,
                                            onSourceCurrencyClick = { showSourceCurrencyPicker = true },
                                            onTargetCurrencyClick = { showTargetCurrencyPicker = true },
                                            onSwap = viewModel::swapCurrencies,
                                            conversionResult = uiState.conversionResult,
                                            error = uiState.error,
                                            lastSyncTime = uiState.lastSyncTime
                                        )
                                    }
                                }

                                if (recentConversions.isNotEmpty()) {
                                    item {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = stringResource(R.string.recent_conversions),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.testTag("recent_conversions_header")
                                        )
                                    }

                                    items(recentConversions.take(5)) { conversion ->
                                        RecentConversionItem(conversion = conversion)
                                    }
                                }
                            }
                            if (uiState.multiCurrencyView) {
                                Surface(
                                    onClick = {
                                        focusManager.clearFocus()
                                        showAddFavoritePicker = true
                                    },
                                    enabled = availableCurrencies.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(start = 18.dp, end = 18.dp, bottom = 8.dp)
                                        .testTag("add_favorite_row"),
                                    shape = RoundedCornerShape(22.dp),
                                    color = rowColor
                                ) {
                                    Row(
                                        modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Text(stringResource(R.string.add_favorite), style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                            if (amountEditor.isFocused) {
                                CalculatorKeypad(
                                    onKey = { key ->
                                        if (amountEditor.press(key, amount, viewModel::onAmountChange)) {
                                            focusManager.clearFocus()
                                        }
                                    },
                                    onMinimize = { focusManager.clearFocus() },
                                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 8.dp)
                                )
                            }
                        }
                    }
                }

                PullRefreshIndicator(
                    refreshing = uiState.isRefreshing,
                    state = pullRefreshState,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    val trendSide = trendCurrencyPicker
    val trendSource = uiState.trendSourceCurrency
    val trendTarget = uiState.trendTargetCurrency
    if (showTrend && trendSide != null && trendSource != null && trendTarget != null) {
        val isSource = trendSide == TrendCurrencySide.Source
        val other = if (isSource) trendTarget else trendSource
        CurrencyPickerBottomSheet(
            isVisible = true,
            currencies = currencies.filterNot { it.code == other.code },
            selectedCurrency = if (isSource) trendSource else trendTarget,
            recentCurrencies = uiState.recentCurrencies.filterNot { it.code == other.code },
            onCurrencySelected = { currency ->
                if (isSource) viewModel.onTrendPairChange(currency, trendTarget)
                else viewModel.onTrendPairChange(trendSource, currency)
                trendCurrencyPicker = null
            },
            onDismiss = { trendCurrencyPicker = null }
        )
    }

    if (showAddFavoritePicker && uiState.multiCurrencyView && !showTrend) {
        CurrencyPickerBottomSheet(
            isVisible = true,
            currencies = availableCurrencies,
            selectedCurrency = null,
            recentCurrencies = emptyList(),
            onCurrencySelected = { currency ->
                viewModel.onFavoriteToggle(currency.code, true)
                showAddFavoritePicker = false
            },
            onDismiss = { showAddFavoritePicker = false },
            titleResId = R.string.add_favorite
        )
    }

    CurrencyPickerBottomSheet(
        isVisible = showSourceCurrencyPicker,
        currencies = currencies,
        selectedCurrency = pickerCurrency ?: source,
        recentCurrencies = uiState.recentCurrencies,
        onCurrencySelected = { currency ->
            if (uiState.multiCurrencyView) {
                promoteCurrency(currency, editAmount = false)
            } else {
                viewModel.onSourceCurrencyChange(currency)
            }
            showSourceCurrencyPicker = false
            pickerCurrency = null
        },
        onDismiss = {
            showSourceCurrencyPicker = false
            pickerCurrency = null
        },
        onFavoriteToggle = viewModel::onFavoriteToggle
    )

    CurrencyPickerBottomSheet(
        isVisible = showTargetCurrencyPicker,
        currencies = currencies,
        selectedCurrency = uiState.targetCurrency,
        recentCurrencies = uiState.recentCurrencies,
        onCurrencySelected = { currency ->
            viewModel.onTargetCurrencyChange(currency)
            showTargetCurrencyPicker = false
        },
        onDismiss = { showTargetCurrencyPicker = false },
        onFavoriteToggle = viewModel::onFavoriteToggle
    )
}

@Composable
private fun TrendChartCard(
    source: Currency?,
    target: Currency?,
    onSourceClick: () -> Unit,
    onTargetClick: () -> Unit,
    selectedDays: Int,
    onDateRangeChange: (Int) -> Unit,
    dataPoints: List<Pair<String, Double>>
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("rate_chart"),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TrendCurrencySelector(
                    currency = source,
                    label = stringResource(R.string.from),
                    onClick = onSourceClick,
                    modifier = Modifier.weight(1f),
                    buttonTag = "trend_source_currency"
                )
                TrendCurrencySelector(
                    currency = target,
                    label = stringResource(R.string.to),
                    onClick = onTargetClick,
                    modifier = Modifier.weight(1f),
                    buttonTag = "trend_target_currency"
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30, 90).forEach { days ->
                    FilterChip(
                        selected = selectedDays == days,
                        onClick = { onDateRangeChange(days) },
                        label = { Text(stringResource(R.string.chart_range_days, days)) }
                    )
                }
            }
            if (dataPoints.size >= 2) {
                RateChart(dataPoints = dataPoints)
                RateChartSummary(dataPoints = dataPoints)
            } else {
                Text(
                    text = stringResource(R.string.historical_rates_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TrendCurrencySelector(
    currency: Currency?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    buttonTag: String
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        CurrencySelectorButton(
            currency = currency,
            label = label,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().testTag(buttonTag)
        )
    }
}
