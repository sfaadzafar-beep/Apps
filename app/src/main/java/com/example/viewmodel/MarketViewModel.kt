package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiPricePredictorService
import com.example.ai.StockAiInsightService
import com.example.data.MarketRepository
import com.example.data.WatchlistStorage
import com.example.domain.TechnicalSignalEngine
import com.example.model.ChartOverlays
import com.example.model.AltcoinSeasonState
import com.example.model.BtcDominanceState
import com.example.model.BullMarketPeakState
import com.example.model.ChartRange
import com.example.model.ChartStyle
import com.example.model.DailyVolumeState
import com.example.model.FearGreedState
import com.example.model.IvRankState
import com.example.model.LiquidationState
import com.example.model.NewsEarningsState
import com.example.model.NewsViewMode
import com.example.model.OptionChartRange
import com.example.model.OptionContract
import com.example.model.OptionContractChartState
import com.example.model.OptionSide
import com.example.model.OptionsChainState
import com.example.model.PeakSignalItem
import com.example.model.PollInterval
import com.example.model.PricePredictionState
import com.example.model.SignalAction
import com.example.model.SignalConfig
import com.example.model.SignalFilter
import com.example.model.StockAiScanState
import com.example.model.StockDividendsState
import com.example.model.StockLongShortState
import com.example.model.StocksSubTab
import com.example.model.SymbolSearchResult
import com.example.model.TickerSnapshot
import com.example.model.TradeSignal
import com.example.model.WatchedSymbol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TerminalTab {
  CHART,
  CRYPTO,
  OPTIONS,
  NEWS,
  SIGNALS,
  OVERVIEW,
}

data class ChartFocusRequest(
  val requestId: Long,
  val symbol: WatchedSymbol,
  val candleIndex: Int,
)

data class MarketUiState(
  val watchlist: List<WatchedSymbol> = WatchedSymbol.DEFAULTS,
  val selectedSymbol: WatchedSymbol = WatchedSymbol.SPY,
  val selectedRange: ChartRange = ChartRange.DAY_5M,
  val chartStyle: ChartStyle = ChartStyle.CANDLES,
  val pollInterval: PollInterval = PollInterval.FIVE_SEC,
  val includePrePost: Boolean = true,
  val isDarkTheme: Boolean = true,
  val isChartDarkTheme: Boolean = true,
  val overlays: ChartOverlays = ChartOverlays(),
  val signalConfig: SignalConfig = SignalConfig(),
  val signalFilter: SignalFilter = SignalFilter.ALL,
  val dismissedSignalIds: Set<String> = emptySet(),
  val signalsClearedAtSec: Long = 0L,
  val dismissedChartSignalIds: Set<String> = emptySet(),
  val chartSignalsClearedAtByTicker: Map<String, Long> = emptyMap(),
  val selectedOptionSide: OptionSide = OptionSide.CALL,
  val showAllStrikes: Boolean = false,
  val showAllTickersInChartFeed: Boolean = false,
  val isInspectMode: Boolean = false,
  val isRefreshing: Boolean = false,
  val lastSyncMs: Long = 0L,
  val currentTab: TerminalTab = TerminalTab.CHART,
  val showSettingsSheet: Boolean = false,
  val showFeedInfoSheet: Boolean = false,
  val showAddStockSheet: Boolean = false,
  val searchQuery: String = "",
  val searchResults: List<SymbolSearchResult> = emptyList(),
  val isSearching: Boolean = false,
  val isAddingTicker: Boolean = false,
  val addStockError: String? = null,
  val focusRequest: ChartFocusRequest? = null,
  val snapshots: Map<String, TickerSnapshot> = WatchedSymbol.DEFAULTS.associate {
    it.ticker to TickerSnapshot(watched = it, isLoading = true)
  },
  val optionsChains: Map<String, OptionsChainState> = WatchedSymbol.DEFAULTS.associate {
    it.ticker to OptionsChainState(symbol = it)
  },
  val newsEarnings: NewsEarningsState = NewsEarningsState(),
  // Crypto Desk state (shares chartStyle, selectedRange, overlays, signalConfig, pollInterval)
  val cryptoWatchlist: List<WatchedSymbol> = WatchedSymbol.CRYPTO_DEFAULTS,
  val selectedCryptoSymbol: WatchedSymbol = WatchedSymbol.BTC,
  val cryptoSnapshots: Map<String, TickerSnapshot> = WatchedSymbol.CRYPTO_DEFAULTS.associate {
    it.ticker to TickerSnapshot(watched = it, isLoading = true)
  },
  val dismissedCryptoSignalIds: Set<String> = emptySet(),
  val cryptoSignalsClearedAtByTicker: Map<String, Long> = emptyMap(),
  val showAllCryptoInChartFeed: Boolean = false,
  val showAddCryptoSheet: Boolean = false,
  val cryptoSearchQuery: String = "",
  val cryptoSearchResults: List<SymbolSearchResult> = emptyList(),
  val isSearchingCrypto: Boolean = false,
  val isAddingCrypto: Boolean = false,
  val addCryptoError: String? = null,
  val stockFearGreed: FearGreedState = FearGreedState(),
  val stocksSubTab: StocksSubTab = StocksSubTab.CHART,
  val dailyVolumeByTicker: Map<String, DailyVolumeState> = emptyMap(),
  val dividendsByTicker: Map<String, StockDividendsState> = emptyMap(),
  val longShortByTicker: Map<String, StockLongShortState> = emptyMap(),
  val aiInsightsByTicker: Map<String, StockAiScanState> = emptyMap(),
  val pricePredictionsByTicker: Map<String, PricePredictionState> = emptyMap(),
  val ivRankByTicker: Map<String, IvRankState> = emptyMap(),
  val selectedOptionContract: OptionContract? = null,
  val optionContractChart: OptionContractChartState = OptionContractChartState(),
  val cryptoFearGreed: FearGreedState = FearGreedState(),
  val altcoinSeason: AltcoinSeasonState = AltcoinSeasonState(),
  val btcDominance: BtcDominanceState = BtcDominanceState(),
  val bullMarketPeak: BullMarketPeakState = BullMarketPeakState(),
  val cryptoLiquidations: LiquidationState = LiquidationState(),
) {
  val selectedDailyVolume: DailyVolumeState
    get() = dailyVolumeByTicker[selectedSymbol.ticker] ?: DailyVolumeState(symbol = selectedSymbol.ticker)

  val selectedDividends: StockDividendsState
    get() = dividendsByTicker[selectedSymbol.ticker] ?: StockDividendsState(symbol = selectedSymbol.ticker)

  val selectedLongShort: StockLongShortState
    get() = longShortByTicker[selectedSymbol.ticker] ?: StockLongShortState(symbol = selectedSymbol.ticker)

  val selectedAiInsight: StockAiScanState
    get() = aiInsightsByTicker[selectedSymbol.ticker] ?: StockAiScanState(symbol = selectedSymbol.ticker)

  val selectedCryptoAiInsight: StockAiScanState
    get() = aiInsightsByTicker[selectedCryptoSymbol.ticker] ?: StockAiScanState(symbol = selectedCryptoSymbol.ticker)

  val selectedPricePrediction: PricePredictionState
    get() = pricePredictionsByTicker[selectedSymbol.ticker] ?: PricePredictionState(symbol = selectedSymbol.ticker)

  val selectedCryptoPricePrediction: PricePredictionState
    get() = pricePredictionsByTicker[selectedCryptoSymbol.ticker] ?: PricePredictionState(symbol = selectedCryptoSymbol.ticker)

  val selectedIvRank: IvRankState
    get() = ivRankByTicker[selectedSymbol.ticker] ?: IvRankState(symbol = selectedSymbol.ticker)
  val selectedSnapshot: TickerSnapshot
    get() = snapshots[selectedSymbol.ticker] ?: TickerSnapshot(watched = selectedSymbol, isLoading = true)

  val selectedCryptoSnapshot: TickerSnapshot
    get() = cryptoSnapshots[selectedCryptoSymbol.ticker] ?: TickerSnapshot(watched = selectedCryptoSymbol, isLoading = true)

  val selectedOptionsChain: OptionsChainState
    get() = optionsChains[selectedSymbol.ticker] ?: OptionsChainState(symbol = selectedSymbol)

  val allSignalsSorted: List<TradeSignal>
    get() = watchlist
      .mapNotNull { snapshots[it.ticker] }
      .flatMap { it.signals }
      .filter { !signalConfig.filterSignalsByTrend || it.trendAligned }
      .sortedByDescending { it.timestampSec }

  val allCryptoSignalsSorted: List<TradeSignal>
    get() = cryptoWatchlist
      .mapNotNull { cryptoSnapshots[it.ticker] }
      .flatMap { it.signals }
      .filter { !signalConfig.filterSignalsByTrend || it.trendAligned }
      .sortedByDescending { it.timestampSec }

  val anyOfflineError: Boolean
    get() = watchlist.isNotEmpty() && watchlist.all {
      val s = snapshots[it.ticker]
      s != null && !s.hasData && s.errorMessage != null
    }

  val anyCryptoOfflineError: Boolean
    get() = cryptoWatchlist.isNotEmpty() && cryptoWatchlist.all {
      val s = cryptoSnapshots[it.ticker]
      s != null && !s.hasData && s.errorMessage != null
    }

  private fun isScannerSignalCleared(signal: TradeSignal): Boolean =
    signal.id in dismissedSignalIds ||
      (signalsClearedAtSec > 0L && signal.timestampSec <= signalsClearedAtSec)

  val scannerSignalsSorted: List<TradeSignal>
    get() = allSignalsSorted.filterNot(::isScannerSignalCleared)

  val clearedSignalsCount: Int
    get() = allSignalsSorted.count(::isScannerSignalCleared)

  val filteredGlobalSignals: List<TradeSignal>
    get() = scannerSignalsSorted.filter {
      when (signalFilter) {
        SignalFilter.ALL -> true
        SignalFilter.BUY -> it.action == SignalAction.BUY
        SignalFilter.SELL -> it.action == SignalAction.SELL
      }
    }

  private fun isSignalClearedForTicker(
    signal: TradeSignal,
    dismissedIds: Set<String>,
    clearedAtByTicker: Map<String, Long>,
  ): Boolean {
    if (signal.id in dismissedIds) return true
    val cutoff = clearedAtByTicker[signal.symbol.uppercase()] ?: 0L
    return cutoff > 0L && signal.timestampSec <= cutoff
  }

  val chartFeedRawSignals: List<TradeSignal>
    get() = if (showAllTickersInChartFeed) {
      allSignalsSorted
    } else {
      selectedSnapshot.signals.filter { !signalConfig.filterSignalsByTrend || it.trendAligned }
    }

  val chartFeedSignals: List<TradeSignal>
    get() = chartFeedRawSignals.filterNot {
      isSignalClearedForTicker(it, dismissedChartSignalIds, chartSignalsClearedAtByTicker)
    }

  val clearedChartSignalsCount: Int
    get() = chartFeedRawSignals.count {
      isSignalClearedForTicker(it, dismissedChartSignalIds, chartSignalsClearedAtByTicker)
    }

  val cryptoFeedRawSignals: List<TradeSignal>
    get() = if (showAllCryptoInChartFeed) {
      allCryptoSignalsSorted
    } else {
      selectedCryptoSnapshot.signals.filter { !signalConfig.filterSignalsByTrend || it.trendAligned }
    }

  val cryptoFeedSignals: List<TradeSignal>
    get() = cryptoFeedRawSignals.filterNot {
      isSignalClearedForTicker(it, dismissedCryptoSignalIds, cryptoSignalsClearedAtByTicker)
    }

  val clearedCryptoSignalsCount: Int
    get() = cryptoFeedRawSignals.count {
      isSignalClearedForTicker(it, dismissedCryptoSignalIds, cryptoSignalsClearedAtByTicker)
    }

  val effectiveBullMarketPeak: BullMarketPeakState
    get() {
      val extra = mutableListOf<PeakSignalItem>()
      val fgVal = cryptoFearGreed.current?.value
      extra.add(
        if (fgVal != null) {
          PeakSignalItem(
            id = "crypto_fng",
            name = "Crypto Fear & Greed",
            formulaHint = "Alternative.me sentiment index",
            currentDisplay = "$fgVal/100",
            targetDisplay = "≥80",
            progress = ((fgVal - 20.0) / (80.0 - 20.0)).toFloat().coerceIn(0f, 1f),
            isTriggered = fgVal >= 80,
          )
        } else {
          PeakSignalItem(
            id = "crypto_fng",
            name = "Crypto Fear & Greed",
            formulaHint = "Alternative.me sentiment index",
            currentDisplay = "--",
            targetDisplay = "≥80",
            progress = 0f,
            isTriggered = false,
            isAvailable = false,
          )
        }
      )

      val altVal = altcoinSeason.index
      extra.add(
        if (altVal != null) {
          PeakSignalItem(
            id = "altcoin_season_peak",
            name = "Altcoin Season Index",
            formulaHint = "90d alts outperforming BTC",
            currentDisplay = "$altVal/100",
            targetDisplay = "≥75",
            progress = (altVal / 75.0).toFloat().coerceIn(0f, 1f),
            isTriggered = altVal >= 75,
          )
        } else {
          PeakSignalItem(
            id = "altcoin_season_peak",
            name = "Altcoin Season Index",
            formulaHint = "90d alts outperforming BTC",
            currentDisplay = "--",
            targetDisplay = "≥75",
            progress = 0f,
            isTriggered = false,
            isAvailable = false,
          )
        }
      )

      val domVal = btcDominance.btcDominancePct
      extra.add(
        if (domVal != null) {
          PeakSignalItem(
            id = "btc_dominance_peak",
            name = "Bitcoin Dominance (Low)",
            formulaHint = "Late-cycle rotation into altcoins",
            currentDisplay = "${String.format(java.util.Locale.US, "%.1f", domVal)}%",
            targetDisplay = "≤42.0%",
            progress = ((65.0 - domVal) / (65.0 - 42.0)).toFloat().coerceIn(0f, 1f),
            isTriggered = domVal <= 42.0,
          )
        } else {
          PeakSignalItem(
            id = "btc_dominance_peak",
            name = "Bitcoin Dominance (Low)",
            formulaHint = "Late-cycle rotation into altcoins",
            currentDisplay = "--",
            targetDisplay = "≤42.0%",
            progress = 0f,
            isTriggered = false,
            isAvailable = false,
          )
        }
      )

      val combined = bullMarketPeak.signals + extra
      return bullMarketPeak.copy(
        signals = combined,
        isLoading = bullMarketPeak.isLoading || (!bullMarketPeak.hasData && (cryptoFearGreed.isLoading || cryptoMacroLoadingHint)),
      )
    }

  private val cryptoMacroLoadingHint: Boolean
    get() = altcoinSeason.isLoading || btcDominance.isLoading
}

class MarketViewModel(
  private val repository: MarketRepository = MarketRepository(),
  private val watchlistStorage: WatchlistStorage? = null,
) : ViewModel() {

  private val initialWatchlist: List<WatchedSymbol> =
    watchlistStorage?.loadWatchlist()?.takeIf { it.isNotEmpty() } ?: WatchedSymbol.DEFAULTS

  private val initialCryptoWatchlist: List<WatchedSymbol> =
    watchlistStorage?.loadCryptoWatchlist()?.takeIf { it.isNotEmpty() } ?: WatchedSymbol.CRYPTO_DEFAULTS

  private val initialDismissedSignalIds: Set<String> =
    watchlistStorage?.loadDismissedSignalIds().orEmpty()

  private val initialSignalsClearedAtSec: Long =
    watchlistStorage?.loadSignalsClearedAtSec() ?: 0L

  private val initialDismissedChartSignalIds: Set<String> =
    watchlistStorage?.loadDismissedChartSignalIds().orEmpty()

  private val initialChartClearedAtByTicker: Map<String, Long> =
    watchlistStorage?.loadChartClearedAtByTicker().orEmpty()

  private val initialDismissedCryptoSignalIds: Set<String> =
    watchlistStorage?.loadDismissedCryptoSignalIds().orEmpty()

  private val initialCryptoClearedAtByTicker: Map<String, Long> =
    watchlistStorage?.loadCryptoClearedAtByTicker().orEmpty()

  private val initialOverlays: ChartOverlays =
    watchlistStorage?.loadChartOverlays() ?: ChartOverlays()

  private val initialSignalConfig: SignalConfig =
    watchlistStorage?.loadSignalConfig() ?: SignalConfig()

  private val initialChartDarkTheme: Boolean =
    watchlistStorage?.loadChartDarkTheme() ?: true

  private val _uiState = MutableStateFlow(
    MarketUiState(
      watchlist = initialWatchlist,
      selectedSymbol = initialWatchlist.first(),
      isChartDarkTheme = initialChartDarkTheme,
      overlays = initialOverlays,
      signalConfig = initialSignalConfig,
      dismissedSignalIds = initialDismissedSignalIds,
      signalsClearedAtSec = initialSignalsClearedAtSec,
      dismissedChartSignalIds = initialDismissedChartSignalIds,
      chartSignalsClearedAtByTicker = initialChartClearedAtByTicker,
      snapshots = initialWatchlist.associate { it.ticker to TickerSnapshot(watched = it, isLoading = true) },
      optionsChains = initialWatchlist.associate { it.ticker to OptionsChainState(symbol = it) },
      cryptoWatchlist = initialCryptoWatchlist,
      selectedCryptoSymbol = initialCryptoWatchlist.first(),
      dismissedCryptoSignalIds = initialDismissedCryptoSignalIds,
      cryptoSignalsClearedAtByTicker = initialCryptoClearedAtByTicker,
      cryptoSnapshots = initialCryptoWatchlist.associate { it.ticker to TickerSnapshot(watched = it, isLoading = true) },
    )
  )
  val uiState: StateFlow<MarketUiState> = _uiState.asStateFlow()

  private var pollJob: Job? = null
  private var optionsJob: Job? = null
  private var newsJob: Job? = null
  private var earningsJob: Job? = null
  private var fearGreedJob: Job? = null
  private var stockFearGreedJob: Job? = null
  private var cryptoMacroJob: Job? = null
  private var bullPeakJob: Job? = null
  private var liquidationsJob: Job? = null
  private var dailyVolumeJob: Job? = null
  private var dividendsJob: Job? = null
  private var longShortJob: Job? = null
  private val aiScanJobs = mutableMapOf<String, Job>()
  private val aiInsightService = StockAiInsightService()
  private val pricePredictJobs = mutableMapOf<String, Job>()
  private val pricePredictorService = GeminiPricePredictorService()
  private var ivRankJob: Job? = null
  private var optionChartJob: Job? = null
  private var searchJob: Job? = null
  private var cryptoSearchJob: Job? = null
  private var hasInitialCryptoFetch = false
  private var needsStockRangeRefresh = false
  private var isAppActive = true
  private var focusCounter = 0L

  init {
    restartPolling()
    refreshStockFearGreed()
    refreshQuarterlyDividends(_uiState.value.selectedSymbol)
    refreshDailyVolume(_uiState.value.selectedSymbol)
    refreshLongShort(_uiState.value.selectedSymbol)
  }

  fun setAppActive(active: Boolean) {
    if (isAppActive == active) return
    isAppActive = active
    if (active) {
      restartPolling()
    } else {
      pollJob?.cancel()
      pollJob = null
    }
  }

  fun resetRangeToDefaultOnClose() {
    if (_uiState.value.selectedRange == ChartRange.DAY_5M &&
      !_uiState.value.isInspectMode &&
      _uiState.value.focusRequest == null
    ) return
    _uiState.update { state ->
      state.copy(
        selectedRange = ChartRange.DAY_5M,
        isInspectMode = false,
        focusRequest = null,
      )
    }
    hasInitialCryptoFetch = false
    needsStockRangeRefresh = true
  }

  fun selectTab(tab: TerminalTab) {
    _uiState.update { it.copy(currentTab = tab) }
    if (tab == TerminalTab.CHART) {
      if (needsStockRangeRefresh) {
        viewModelScope.launch { fetchAllSymbols() }
      }
      val sfg = _uiState.value.stockFearGreed
      if (sfg.current == null && !sfg.isLoading) {
        refreshStockFearGreed()
      }
      val sym = _uiState.value.selectedSymbol
      val div = _uiState.value.dividendsByTicker[sym.ticker]
      if (div == null || (!div.hasLoaded && !div.isLoading)) {
        refreshQuarterlyDividends(sym)
      }
      val vol = _uiState.value.dailyVolumeByTicker[sym.ticker]
      if (vol == null || (!vol.hasData && !vol.isLoading)) {
        refreshDailyVolume(sym)
      }
      val ls = _uiState.value.longShortByTicker[sym.ticker]
      if (ls == null || (!ls.hasLoaded && !ls.isLoading)) {
        refreshLongShort(sym)
      }
    } else if (tab == TerminalTab.CRYPTO) {
      viewModelScope.launch { fetchCryptoSymbols() }
      val fg = _uiState.value.cryptoFearGreed
      if (fg.current == null && !fg.isLoading) {
        refreshCryptoFearGreed()
      }
      val alt = _uiState.value.altcoinSeason
      val dom = _uiState.value.btcDominance
      if ((alt.index == null && !alt.isLoading) || (dom.btcDominancePct == null && !dom.isLoading)) {
        refreshCryptoMacroMetrics()
      }
      val peak = _uiState.value.bullMarketPeak
      if (!peak.hasData && !peak.isLoading) {
        refreshBullMarketPeakSignals()
      }
      val liq = _uiState.value.cryptoLiquidations
      if (!liq.hasData && !liq.isLoading) {
        refreshCryptoLiquidations()
      }
    } else if (tab == TerminalTab.OPTIONS) {
      val sym = _uiState.value.selectedSymbol
      val chain = _uiState.value.optionsChains[sym.ticker]
      if (chain == null || (!chain.hasData && !chain.isLoading)) {
        refreshOptionsChain(sym, chain?.selectedExpiration)
      }
      val iv = _uiState.value.ivRankByTicker[sym.ticker]
      if (iv == null || (!iv.hasData && !iv.isLoading)) {
        refreshIvRank(sym)
      }
    } else if (tab == TerminalTab.NEWS) {
      val ne = _uiState.value.newsEarnings
      if (ne.articles.isEmpty() && !ne.isLoadingNews) {
        refreshNewsAndEarnings()
      }
    }
  }

  // --- News & Earnings Flows ---

  fun setNewsViewMode(mode: NewsViewMode) {
    _uiState.update { state ->
      val switchingCrypto = (state.newsEarnings.selectedViewMode == NewsViewMode.CRYPTO) != (mode == NewsViewMode.CRYPTO)
      state.copy(
        newsEarnings = state.newsEarnings.copy(
          selectedViewMode = mode,
          selectedTickerFilter = if (switchingCrypto) null else state.newsEarnings.selectedTickerFilter,
        )
      )
    }
  }

  fun setNewsTickerFilter(ticker: String?) {
    _uiState.update { it.copy(newsEarnings = it.newsEarnings.copy(selectedTickerFilter = ticker)) }
  }

  fun toggleHighImpactNewsOnly() {
    _uiState.update { it.copy(newsEarnings = it.newsEarnings.copy(highImpactOnly = !it.newsEarnings.highImpactOnly)) }
  }

  fun refreshNewsAndEarnings() {
    val symbols = _uiState.value.watchlist
    if (symbols.isEmpty()) return

    newsJob?.cancel()
    earningsJob?.cancel()

    _uiState.update {
      it.copy(
        newsEarnings = it.newsEarnings.copy(
          isLoadingNews = true,
          isLoadingEarnings = true,
          newsError = null,
          earningsError = null,
        )
      )
    }

    val cryptoSymbols = _uiState.value.cryptoWatchlist
    newsJob = viewModelScope.launch {
      val result = repository.fetchMarketNews(symbols, cryptoSymbols)
      _uiState.update { state ->
        state.copy(
          newsEarnings = result.fold(
            onSuccess = { list ->
              state.newsEarnings.copy(
                articles = list,
                isLoadingNews = false,
                newsError = null,
                lastUpdatedMs = System.currentTimeMillis(),
              )
            },
            onFailure = { err ->
              state.newsEarnings.copy(
                isLoadingNews = false,
                newsError = err.message ?: "Unable to fetch market news.",
              )
            },
          )
        )
      }
    }

    earningsJob = viewModelScope.launch {
      val result = repository.fetchEarningsCalendar(symbols)
      _uiState.update { state ->
        state.copy(
          newsEarnings = result.fold(
            onSuccess = { list ->
              state.newsEarnings.copy(
                earnings = list,
                isLoadingEarnings = false,
                earningsError = null,
              )
            },
            onFailure = { err ->
              state.newsEarnings.copy(
                isLoadingEarnings = false,
                earningsError = err.message ?: "Unable to fetch earnings schedule.",
              )
            },
          )
        )
      }
    }
  }

  fun selectSymbol(symbol: WatchedSymbol) {
    _uiState.update { it.copy(selectedSymbol = symbol, isInspectMode = false) }
    val stateNow = _uiState.value
    if (stateNow.currentTab == TerminalTab.OPTIONS) {
      val chain = stateNow.optionsChains[symbol.ticker]
      if (chain == null || (!chain.hasData && !chain.isLoading)) {
        refreshOptionsChain(symbol, chain?.selectedExpiration)
      }
      val iv = stateNow.ivRankByTicker[symbol.ticker]
      if (iv == null || (!iv.hasData && !iv.isLoading)) {
        refreshIvRank(symbol)
      }
    }
    if (stateNow.currentTab == TerminalTab.CHART) {
      val div = stateNow.dividendsByTicker[symbol.ticker]
      if (div == null || (!div.hasLoaded && !div.isLoading)) {
        refreshQuarterlyDividends(symbol)
      }
      val vol = stateNow.dailyVolumeByTicker[symbol.ticker]
      if (vol == null || (!vol.hasData && !vol.isLoading)) {
        refreshDailyVolume(symbol)
      }
      val ls = stateNow.longShortByTicker[symbol.ticker]
      if (ls == null || (!ls.hasLoaded && !ls.isLoading)) {
        refreshLongShort(symbol)
      }
    }
  }

  fun refreshQuarterlyDividends(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    dividendsJob?.cancel()
    val ticker = symbol.ticker
    _uiState.update { state ->
      val current = state.dividendsByTicker[ticker] ?: StockDividendsState(symbol = ticker)
      state.copy(
        dividendsByTicker = state.dividendsByTicker + (ticker to current.copy(isLoading = true, errorMessage = null)),
      )
    }
    dividendsJob = viewModelScope.launch {
      val result = repository.fetchQuarterlyDividends(ticker)
      _uiState.update { state ->
        val updated = result.fold(
          onSuccess = { it },
          onFailure = { err ->
            val prev = state.dividendsByTicker[ticker] ?: StockDividendsState(symbol = ticker)
            prev.copy(
              isLoading = false,
              errorMessage = err.message ?: "Unable to load dividend history for $ticker.",
            )
          },
        )
        state.copy(dividendsByTicker = state.dividendsByTicker + (ticker to updated))
      }
    }
  }

  fun refreshLongShort(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    longShortJob?.cancel()
    val ticker = symbol.ticker
    _uiState.update { state ->
      val current = state.longShortByTicker[ticker] ?: StockLongShortState(symbol = ticker)
      state.copy(
        longShortByTicker = state.longShortByTicker + (ticker to current.copy(isLoading = true, errorMessage = null)),
      )
    }
    longShortJob = viewModelScope.launch {
      val result = repository.fetchStockLongShort(ticker)
      _uiState.update { state ->
        val updated = result.fold(
          onSuccess = { it },
          onFailure = { err ->
            val prev = state.longShortByTicker[ticker] ?: StockLongShortState(symbol = ticker)
            prev.copy(
              isLoading = false,
              errorMessage = err.message ?: "Unable to load long vs short positioning for $ticker.",
            )
          },
        )
        state.copy(longShortByTicker = state.longShortByTicker + (ticker to updated))
      }
    }
  }

  fun cancelStockAiScan(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    val ticker = symbol.ticker
    aiScanJobs.remove(ticker)?.cancel()
    _uiState.update { state ->
      val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
      state.copy(
        aiInsightsByTicker = state.aiInsightsByTicker + (ticker to prev.copy(isLoading = false)),
      )
    }
  }

  fun scanStockWithAi(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    val ticker = symbol.ticker
    aiScanJobs.remove(ticker)?.cancel()
    val stateNow = _uiState.value
    val snapshot = stateNow.snapshots[ticker] ?: TickerSnapshot(watched = symbol)
    if (!snapshot.hasData) {
      _uiState.update { state ->
        val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
        state.copy(
          aiInsightsByTicker = state.aiInsightsByTicker + (
            ticker to prev.copy(
              isLoading = false,
              errorMessage = "Live market data is still loading for ${symbol.displayTicker}. Please wait a moment and try again.",
            )
          ),
        )
      }
      return
    }

    _uiState.update { state ->
      val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
      state.copy(
        aiInsightsByTicker = state.aiInsightsByTicker + (
          ticker to prev.copy(isLoading = true, errorMessage = null)
        ),
      )
    }

    val dailyVolume = stateNow.dailyVolumeByTicker[ticker] ?: DailyVolumeState(symbol = ticker)
    val longShort = stateNow.longShortByTicker[ticker] ?: StockLongShortState(symbol = ticker)
    val dividends = stateNow.dividendsByTicker[ticker] ?: StockDividendsState(symbol = ticker)
    val optionsChain = stateNow.optionsChains[ticker] ?: OptionsChainState(symbol = symbol)
    val ivRank = stateNow.ivRankByTicker[ticker] ?: IvRankState(symbol = ticker)
    val relatedArticles = stateNow.newsEarnings.articles.filter { article ->
      article.relatedTickers.any { it.equals(ticker, ignoreCase = true) }
    }

    val job = viewModelScope.launch {
      try {
        val result = aiInsightService.analyzeStock(
          snapshot = snapshot,
          selectedRange = stateNow.selectedRange,
          signalConfig = stateNow.signalConfig,
          dailyVolume = dailyVolume,
          longShort = longShort,
          dividends = dividends,
          stockFearGreed = stateNow.stockFearGreed,
          optionsChain = optionsChain,
          ivRank = ivRank,
          relatedArticles = relatedArticles,
        )
        _uiState.update { state ->
          state.copy(
            aiInsightsByTicker = state.aiInsightsByTicker + (
              ticker to StockAiScanState(
                symbol = ticker,
                insight = result.insight,
                isLoading = false,
                errorMessage = null,
                modelUsed = result.modelUsed,
                generatedAtMs = System.currentTimeMillis(),
              )
            ),
          )
        }
      } catch (e: TimeoutCancellationException) {
        Log.e("MarketViewModel", "AI stock scan timed out for $ticker", e)
        _uiState.update { state ->
          val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
          state.copy(
            aiInsightsByTicker = state.aiInsightsByTicker + (
              ticker to prev.copy(
                isLoading = false,
                errorMessage = "Gemini analysis timed out. Please try again.",
              )
            ),
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("MarketViewModel", "AI stock scan failed for $ticker", e)
        _uiState.update { state ->
          val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
          state.copy(
            aiInsightsByTicker = state.aiInsightsByTicker + (
              ticker to prev.copy(
                isLoading = false,
                errorMessage = e.localizedMessage ?: "Failed to generate Gemini insights.",
              )
            ),
          )
        }
      } finally {
        aiScanJobs.remove(ticker)
      }
    }
    aiScanJobs[ticker] = job
  }

  fun scanCryptoWithAi(symbol: WatchedSymbol = _uiState.value.selectedCryptoSymbol) {
    val ticker = symbol.ticker
    aiScanJobs.remove(ticker)?.cancel()
    val stateNow = _uiState.value
    val snapshot = stateNow.cryptoSnapshots[ticker] ?: TickerSnapshot(watched = symbol)
    if (!snapshot.hasData) {
      _uiState.update { state ->
        val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
        state.copy(
          aiInsightsByTicker = state.aiInsightsByTicker + (
            ticker to prev.copy(
              isLoading = false,
              errorMessage = "Live market data is still loading for ${symbol.displayTicker}. Please wait a moment and try again.",
            )
          ),
        )
      }
      return
    }

    _uiState.update { state ->
      val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
      state.copy(
        aiInsightsByTicker = state.aiInsightsByTicker + (
          ticker to prev.copy(isLoading = true, errorMessage = null)
        ),
      )
    }

    val coinShort = symbol.displayTicker.uppercase()
    val relatedArticles = stateNow.newsEarnings.articles.filter { article ->
      article.relatedTickers.any {
        it.equals(ticker, ignoreCase = true) || it.equals(coinShort, ignoreCase = true)
      } || (article.isCryptoRelated && article.title.contains(coinShort, ignoreCase = true))
    }.ifEmpty {
      stateNow.newsEarnings.articles.filter { it.isCryptoRelated }.take(4)
    }

    val job = viewModelScope.launch {
      try {
        val result = aiInsightService.analyzeCrypto(
          snapshot = snapshot,
          selectedRange = stateNow.selectedRange,
          signalConfig = stateNow.signalConfig,
          cryptoFearGreed = stateNow.cryptoFearGreed,
          altcoinSeason = stateNow.altcoinSeason,
          btcDominance = stateNow.btcDominance,
          bullMarketPeak = stateNow.effectiveBullMarketPeak,
          liquidations = stateNow.cryptoLiquidations,
          relatedArticles = relatedArticles,
        )
        _uiState.update { state ->
          state.copy(
            aiInsightsByTicker = state.aiInsightsByTicker + (
              ticker to StockAiScanState(
                symbol = ticker,
                insight = result.insight,
                isLoading = false,
                errorMessage = null,
                modelUsed = result.modelUsed,
                generatedAtMs = System.currentTimeMillis(),
              )
            ),
          )
        }
      } catch (e: TimeoutCancellationException) {
        Log.e("MarketViewModel", "AI crypto scan timed out for $ticker", e)
        _uiState.update { state ->
          val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
          state.copy(
            aiInsightsByTicker = state.aiInsightsByTicker + (
              ticker to prev.copy(
                isLoading = false,
                errorMessage = "Gemini analysis timed out. Please try again.",
              )
            ),
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("MarketViewModel", "AI crypto scan failed for $ticker", e)
        _uiState.update { state ->
          val prev = state.aiInsightsByTicker[ticker] ?: StockAiScanState(symbol = ticker)
          state.copy(
            aiInsightsByTicker = state.aiInsightsByTicker + (
              ticker to prev.copy(
                isLoading = false,
                errorMessage = e.localizedMessage ?: "Failed to generate Gemini insights.",
              )
            ),
          )
        }
      } finally {
        aiScanJobs.remove(ticker)
      }
    }
    aiScanJobs[ticker] = job
  }

  fun cancelPricePrediction(symbol: WatchedSymbol) {
    val ticker = symbol.ticker
    pricePredictJobs.remove(ticker)?.cancel()
    _uiState.update { state ->
      val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
      state.copy(
        pricePredictionsByTicker = state.pricePredictionsByTicker + (ticker to prev.copy(isLoading = false)),
      )
    }
  }

  fun predictStockPrice(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    val ticker = symbol.ticker
    pricePredictJobs.remove(ticker)?.cancel()
    val stateNow = _uiState.value
    val snapshot = stateNow.snapshots[ticker] ?: TickerSnapshot(watched = symbol)
    if (!snapshot.hasData) {
      _uiState.update { state ->
        val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
        state.copy(
          pricePredictionsByTicker = state.pricePredictionsByTicker + (
            ticker to prev.copy(
              isLoading = false,
              errorMessage = "Live market data is still loading for ${symbol.displayTicker}. Please wait a moment and try again.",
            )
          ),
        )
      }
      return
    }

    _uiState.update { state ->
      val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
      state.copy(
        pricePredictionsByTicker = state.pricePredictionsByTicker + (ticker to prev.copy(isLoading = true, errorMessage = null)),
      )
    }

    val relatedArticles = stateNow.newsEarnings.articles.filter { article ->
      article.relatedTickers.any { it.equals(ticker, ignoreCase = true) }
    }

    val job = viewModelScope.launch {
      try {
        val result = pricePredictorService.predictStockPrice(
          snapshot = snapshot,
          selectedRange = stateNow.selectedRange,
          signalConfig = stateNow.signalConfig,
          dailyVolume = stateNow.dailyVolumeByTicker[ticker] ?: DailyVolumeState(symbol = ticker),
          longShort = stateNow.longShortByTicker[ticker] ?: StockLongShortState(symbol = ticker),
          stockFearGreed = stateNow.stockFearGreed,
          ivRank = stateNow.ivRankByTicker[ticker] ?: IvRankState(symbol = ticker),
          relatedArticles = relatedArticles,
        )
        _uiState.update { state ->
          state.copy(
            pricePredictionsByTicker = state.pricePredictionsByTicker + (
              ticker to PricePredictionState(
                symbol = ticker,
                prediction = result.prediction,
                isLoading = false,
                errorMessage = null,
                modelUsed = result.modelUsed,
                generatedAtMs = System.currentTimeMillis(),
              )
            ),
          )
        }
      } catch (e: TimeoutCancellationException) {
        Log.e("MarketViewModel", "Price prediction timed out for $ticker", e)
        _uiState.update { state ->
          val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
          state.copy(
            pricePredictionsByTicker = state.pricePredictionsByTicker + (
              ticker to prev.copy(isLoading = false, errorMessage = "Gemini prediction timed out. Please try again.")
            ),
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("MarketViewModel", "Price prediction failed for $ticker", e)
        _uiState.update { state ->
          val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
          state.copy(
            pricePredictionsByTicker = state.pricePredictionsByTicker + (
              ticker to prev.copy(
                isLoading = false,
                errorMessage = e.localizedMessage ?: "Failed to generate Gemini price prediction.",
              )
            ),
          )
        }
      } finally {
        pricePredictJobs.remove(ticker)
      }
    }
    pricePredictJobs[ticker] = job
  }

  fun predictCryptoPrice(symbol: WatchedSymbol = _uiState.value.selectedCryptoSymbol) {
    val ticker = symbol.ticker
    pricePredictJobs.remove(ticker)?.cancel()
    val stateNow = _uiState.value
    val snapshot = stateNow.cryptoSnapshots[ticker] ?: TickerSnapshot(watched = symbol)
    if (!snapshot.hasData) {
      _uiState.update { state ->
        val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
        state.copy(
          pricePredictionsByTicker = state.pricePredictionsByTicker + (
            ticker to prev.copy(
              isLoading = false,
              errorMessage = "Live market data is still loading for ${symbol.displayTicker}. Please wait a moment and try again.",
            )
          ),
        )
      }
      return
    }

    _uiState.update { state ->
      val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
      state.copy(
        pricePredictionsByTicker = state.pricePredictionsByTicker + (ticker to prev.copy(isLoading = true, errorMessage = null)),
      )
    }

    val coinShort = symbol.displayTicker.uppercase()
    val relatedArticles = stateNow.newsEarnings.articles.filter { article ->
      article.relatedTickers.any {
        it.equals(ticker, ignoreCase = true) || it.equals(coinShort, ignoreCase = true)
      } || (article.isCryptoRelated && article.title.contains(coinShort, ignoreCase = true))
    }.ifEmpty {
      stateNow.newsEarnings.articles.filter { it.isCryptoRelated }.take(4)
    }

    val job = viewModelScope.launch {
      try {
        val result = pricePredictorService.predictCryptoPrice(
          snapshot = snapshot,
          selectedRange = stateNow.selectedRange,
          signalConfig = stateNow.signalConfig,
          cryptoFearGreed = stateNow.cryptoFearGreed,
          altcoinSeason = stateNow.altcoinSeason,
          btcDominance = stateNow.btcDominance,
          bullMarketPeak = stateNow.effectiveBullMarketPeak,
          liquidations = stateNow.cryptoLiquidations,
          relatedArticles = relatedArticles,
        )
        _uiState.update { state ->
          state.copy(
            pricePredictionsByTicker = state.pricePredictionsByTicker + (
              ticker to PricePredictionState(
                symbol = ticker,
                prediction = result.prediction,
                isLoading = false,
                errorMessage = null,
                modelUsed = result.modelUsed,
                generatedAtMs = System.currentTimeMillis(),
              )
            ),
          )
        }
      } catch (e: TimeoutCancellationException) {
        Log.e("MarketViewModel", "Crypto price prediction timed out for $ticker", e)
        _uiState.update { state ->
          val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
          state.copy(
            pricePredictionsByTicker = state.pricePredictionsByTicker + (
              ticker to prev.copy(isLoading = false, errorMessage = "Gemini prediction timed out. Please try again.")
            ),
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e("MarketViewModel", "Crypto price prediction failed for $ticker", e)
        _uiState.update { state ->
          val prev = state.pricePredictionsByTicker[ticker] ?: PricePredictionState(symbol = ticker)
          state.copy(
            pricePredictionsByTicker = state.pricePredictionsByTicker + (
              ticker to prev.copy(
                isLoading = false,
                errorMessage = e.localizedMessage ?: "Failed to generate Gemini price prediction.",
              )
            ),
          )
        }
      } finally {
        pricePredictJobs.remove(ticker)
      }
    }
    pricePredictJobs[ticker] = job
  }

  fun setStocksSubTab(subTab: StocksSubTab) {
    _uiState.update { it.copy(stocksSubTab = subTab, isInspectMode = false) }
    if (subTab == StocksSubTab.DAILY_VOLUME) {
      val sym = _uiState.value.selectedSymbol
      val vol = _uiState.value.dailyVolumeByTicker[sym.ticker]
      if (vol == null || (!vol.hasData && !vol.isLoading)) {
        refreshDailyVolume(sym)
      }
    }
  }

  fun refreshDailyVolume(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    dailyVolumeJob?.cancel()
    val ticker = symbol.ticker
    _uiState.update { state ->
      val current = state.dailyVolumeByTicker[ticker] ?: DailyVolumeState(symbol = ticker)
      state.copy(
        dailyVolumeByTicker = state.dailyVolumeByTicker + (ticker to current.copy(isLoading = true, errorMessage = null)),
      )
    }
    dailyVolumeJob = viewModelScope.launch {
      val result = repository.fetchDailyVolumeHistory(ticker)
      _uiState.update { state ->
        val updated = result.fold(
          onSuccess = { it },
          onFailure = { err ->
            val prev = state.dailyVolumeByTicker[ticker] ?: DailyVolumeState(symbol = ticker)
            prev.copy(
              isLoading = false,
              errorMessage = err.message ?: "Unable to load daily volume data for $ticker.",
            )
          },
        )
        state.copy(dailyVolumeByTicker = state.dailyVolumeByTicker + (ticker to updated))
      }
    }
  }

  // --- Watchlist & Add Stock Flows ---

  fun setShowAddStockSheet(show: Boolean) {
    _uiState.update {
      if (show) it.copy(showAddStockSheet = true, addStockError = null)
      else it.copy(showAddStockSheet = false, searchQuery = "", searchResults = emptyList(), isSearching = false, addStockError = null)
    }
  }

  fun onSearchQueryChange(query: String) {
    _uiState.update { it.copy(searchQuery = query, addStockError = null) }
    searchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
      _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
      return
    }
    searchJob = viewModelScope.launch {
      delay(280L)
      _uiState.update { it.copy(isSearching = true) }
      val result = repository.searchSymbols(trimmed)
      _uiState.update { state ->
        if (state.searchQuery.trim() != trimmed) state
        else result.fold(
          onSuccess = { list -> state.copy(searchResults = list, isSearching = false) },
          onFailure = { state.copy(searchResults = emptyList(), isSearching = false) },
        )
      }
    }
  }

  fun addTickerByInput(rawTicker: String) {
    val ticker = rawTicker.trim().uppercase().replace(" ", "")
    if (ticker.isEmpty()) {
      _uiState.update { it.copy(addStockError = "Enter a valid stock symbol (e.g., AAPL).") }
      return
    }
    if (ticker.length > 10 || !ticker.matches(Regex("^[A-Z0-9.\\-^=]+$"))) {
      _uiState.update { it.copy(addStockError = "Invalid ticker format.") }
      return
    }
    val candidate = WatchedSymbol(
      ticker = ticker,
      companyName = ticker,
      shortTag = "Custom",
      defaultExchange = "US Market",
      isCustom = true,
    )
    addSymbol(candidate, validateLive = true)
  }

  fun addSymbol(symbol: WatchedSymbol, validateLive: Boolean = false) {
    val normalized = symbol.ticker.trim().uppercase()
    val existingList = _uiState.value.watchlist
    if (existingList.any { it.ticker.equals(normalized, ignoreCase = true) }) {
      val existing = existingList.first { it.ticker.equals(normalized, ignoreCase = true) }
      _uiState.update {
        it.copy(
          selectedSymbol = existing,
          showAddStockSheet = false,
          searchQuery = "",
          searchResults = emptyList(),
          addStockError = null,
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isAddingTicker = true, addStockError = null) }
      val stateNow = _uiState.value
      val liveCheck = repository.fetchTickerSnapshot(
        watched = symbol.copy(ticker = normalized),
        range = stateNow.selectedRange,
        includePrePost = stateNow.includePrePost,
        signalConfig = stateNow.signalConfig,
      )

      if (liveCheck.isFailure && validateLive) {
        _uiState.update {
          it.copy(
            isAddingTicker = false,
            addStockError = "Could not load live data for '$normalized'. Check the symbol and try again.",
          )
        }
        return@launch
      }

      val fetchedSnap = liveCheck.getOrNull()
      val finalSymbol = symbol.copy(
        ticker = normalized,
        companyName = fetchedSnap?.displayName?.takeIf { it.isNotBlank() } ?: symbol.companyName,
        defaultExchange = fetchedSnap?.exchangeName?.takeIf { it.isNotBlank() } ?: symbol.defaultExchange,
      )

      _uiState.update { state ->
        if (state.watchlist.any { it.ticker.equals(normalized, ignoreCase = true) }) {
          return@update state.copy(isAddingTicker = false, showAddStockSheet = false)
        }
        val newList = state.watchlist + finalSymbol
        watchlistStorage?.saveWatchlist(newList)
        val snapToStore = fetchedSnap?.copy(watched = finalSymbol)
          ?: TickerSnapshot(watched = finalSymbol, isLoading = true)
        state.copy(
          watchlist = newList,
          selectedSymbol = finalSymbol,
          snapshots = state.snapshots + (finalSymbol.ticker to snapToStore),
          optionsChains = state.optionsChains + (finalSymbol.ticker to OptionsChainState(symbol = finalSymbol)),
          isAddingTicker = false,
          showAddStockSheet = false,
          searchQuery = "",
          searchResults = emptyList(),
          addStockError = null,
        )
      }

      if (_uiState.value.currentTab == TerminalTab.OPTIONS) {
        refreshOptionsChain(finalSymbol, null)
        refreshIvRank(finalSymbol)
      }
      if (fetchedSnap == null) {
        refreshNow()
      }
    }
  }

  fun removeSymbol(symbol: WatchedSymbol) {
    _uiState.update { state ->
      if (state.watchlist.size <= 1) return@update state
      val newList = state.watchlist.filterNot { it.ticker.equals(symbol.ticker, ignoreCase = true) }
      watchlistStorage?.saveWatchlist(newList)
      val newSelected = if (state.selectedSymbol.ticker.equals(symbol.ticker, ignoreCase = true)) {
        newList.first()
      } else {
        state.selectedSymbol
      }
      state.copy(
        watchlist = newList,
        selectedSymbol = newSelected,
        snapshots = state.snapshots - symbol.ticker,
        optionsChains = state.optionsChains - symbol.ticker,
      )
    }
  }

  fun resetWatchlistToDefaults() {
    val defaults = WatchedSymbol.DEFAULTS
    watchlistStorage?.saveWatchlist(defaults)
    _uiState.update { state ->
      val keepSelected = defaults.firstOrNull { it.ticker == state.selectedSymbol.ticker } ?: defaults.first()
      state.copy(
        watchlist = defaults,
        selectedSymbol = keepSelected,
        snapshots = defaults.associate { sym ->
          sym.ticker to (state.snapshots[sym.ticker] ?: TickerSnapshot(watched = sym, isLoading = true))
        },
        optionsChains = defaults.associate { sym ->
          sym.ticker to (state.optionsChains[sym.ticker] ?: OptionsChainState(symbol = sym))
        },
      )
    }
    refreshNow()
  }

  // --- Crypto Desk Flows ---

  fun selectCryptoSymbol(symbol: WatchedSymbol) {
    _uiState.update { it.copy(selectedCryptoSymbol = symbol, isInspectMode = false) }
  }

  fun setShowAddCryptoSheet(show: Boolean) {
    _uiState.update {
      if (show) it.copy(showAddCryptoSheet = true, addCryptoError = null)
      else it.copy(
        showAddCryptoSheet = false,
        cryptoSearchQuery = "",
        cryptoSearchResults = emptyList(),
        isSearchingCrypto = false,
        addCryptoError = null,
      )
    }
  }

  fun onCryptoSearchQueryChange(query: String) {
    _uiState.update { it.copy(cryptoSearchQuery = query, addCryptoError = null) }
    cryptoSearchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
      _uiState.update { it.copy(cryptoSearchResults = emptyList(), isSearchingCrypto = false) }
      return
    }
    cryptoSearchJob = viewModelScope.launch {
      delay(280L)
      _uiState.update { it.copy(isSearchingCrypto = true) }
      val result = repository.searchSymbols(trimmed)
      _uiState.update { state ->
        if (state.cryptoSearchQuery.trim() != trimmed) state
        else result.fold(
          onSuccess = { list ->
            val cryptoFirst = list.sortedByDescending { it.quoteType.equals("CRYPTOCURRENCY", ignoreCase = true) }
            state.copy(cryptoSearchResults = cryptoFirst, isSearchingCrypto = false)
          },
          onFailure = { state.copy(cryptoSearchResults = emptyList(), isSearchingCrypto = false) },
        )
      }
    }
  }

  fun addCryptoByInput(rawTicker: String) {
    var ticker = rawTicker.trim().uppercase().replace(" ", "")
    if (ticker.isEmpty()) {
      _uiState.update { it.copy(addCryptoError = "Enter a valid crypto symbol (e.g., SOL or SOL-USD).") }
      return
    }
    if (!ticker.contains("-")) {
      ticker = "$ticker-USD"
    }
    if (ticker.length > 16 || !ticker.matches(Regex("^[A-Z0-9.\\-]+$"))) {
      _uiState.update { it.copy(addCryptoError = "Invalid crypto symbol format.") }
      return
    }
    val candidate = WatchedSymbol(
      ticker = ticker,
      companyName = "${ticker.removeSuffix("-USD")} USD",
      shortTag = "Crypto",
      defaultExchange = "Crypto 24/7",
      isCustom = true,
      isCrypto = true,
    )
    addCryptoSymbol(candidate, validateLive = true)
  }

  fun addCryptoSymbol(symbol: WatchedSymbol, validateLive: Boolean = false) {
    val normalized = symbol.ticker.trim().uppercase().let { if (it.contains("-")) it else "$it-USD" }
    val existingList = _uiState.value.cryptoWatchlist
    if (existingList.any { it.ticker.equals(normalized, ignoreCase = true) }) {
      val existing = existingList.first { it.ticker.equals(normalized, ignoreCase = true) }
      _uiState.update {
        it.copy(
          selectedCryptoSymbol = existing,
          showAddCryptoSheet = false,
          cryptoSearchQuery = "",
          cryptoSearchResults = emptyList(),
          addCryptoError = null,
        )
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isAddingCrypto = true, addCryptoError = null) }
      val stateNow = _uiState.value
      val liveCheck = repository.fetchTickerSnapshot(
        watched = symbol.copy(ticker = normalized, isCrypto = true),
        range = stateNow.selectedRange,
        includePrePost = true,
        signalConfig = stateNow.signalConfig,
      )

      if (liveCheck.isFailure && validateLive) {
        _uiState.update {
          it.copy(
            isAddingCrypto = false,
            addCryptoError = "Could not load live data for '$normalized'. Try a pair like ADA-USD.",
          )
        }
        return@launch
      }

      val fetchedSnap = liveCheck.getOrNull()
      val finalSymbol = symbol.copy(
        ticker = normalized,
        companyName = fetchedSnap?.displayName?.takeIf { it.isNotBlank() } ?: symbol.companyName,
        defaultExchange = "Crypto 24/7",
        isCrypto = true,
      )

      _uiState.update { state ->
        if (state.cryptoWatchlist.any { it.ticker.equals(normalized, ignoreCase = true) }) {
          return@update state.copy(isAddingCrypto = false, showAddCryptoSheet = false)
        }
        val newList = state.cryptoWatchlist + finalSymbol
        watchlistStorage?.saveCryptoWatchlist(newList)
        val snapToStore = fetchedSnap?.copy(watched = finalSymbol)
          ?: TickerSnapshot(watched = finalSymbol, isLoading = true)
        state.copy(
          cryptoWatchlist = newList,
          selectedCryptoSymbol = finalSymbol,
          cryptoSnapshots = state.cryptoSnapshots + (finalSymbol.ticker to snapToStore),
          isAddingCrypto = false,
          showAddCryptoSheet = false,
          cryptoSearchQuery = "",
          cryptoSearchResults = emptyList(),
          addCryptoError = null,
        )
      }

      if (fetchedSnap == null) {
        fetchCryptoSymbols()
      }
    }
  }

  fun removeCryptoSymbol(symbol: WatchedSymbol) {
    _uiState.update { state ->
      if (state.cryptoWatchlist.size <= 1) return@update state
      val newList = state.cryptoWatchlist.filterNot { it.ticker.equals(symbol.ticker, ignoreCase = true) }
      watchlistStorage?.saveCryptoWatchlist(newList)
      val newSelected = if (state.selectedCryptoSymbol.ticker.equals(symbol.ticker, ignoreCase = true)) {
        newList.first()
      } else {
        state.selectedCryptoSymbol
      }
      state.copy(
        cryptoWatchlist = newList,
        selectedCryptoSymbol = newSelected,
        cryptoSnapshots = state.cryptoSnapshots - symbol.ticker,
      )
    }
  }

  fun resetCryptoWatchlistToDefaults() {
    val defaults = WatchedSymbol.CRYPTO_DEFAULTS
    watchlistStorage?.saveCryptoWatchlist(defaults)
    _uiState.update { state ->
      val keepSelected = defaults.firstOrNull { it.ticker == state.selectedCryptoSymbol.ticker } ?: defaults.first()
      state.copy(
        cryptoWatchlist = defaults,
        selectedCryptoSymbol = keepSelected,
        cryptoSnapshots = defaults.associate { sym ->
          sym.ticker to (state.cryptoSnapshots[sym.ticker] ?: TickerSnapshot(watched = sym, isLoading = true))
        },
      )
    }
    viewModelScope.launch { fetchCryptoSymbols() }
  }

  fun toggleAllCryptoInChartFeed() {
    _uiState.update { it.copy(showAllCryptoInChartFeed = !it.showAllCryptoInChartFeed) }
  }

  fun clearCryptoSignals() {
    var persisted: Pair<Map<String, Long>, Set<String>>? = null
    _uiState.update { state ->
      val currentSignals = state.cryptoFeedRawSignals
      if (currentSignals.isEmpty()) return@update state
      val nextMap = state.cryptoSignalsClearedAtByTicker.toMutableMap()
      val fallbackNowSec = System.currentTimeMillis() / 1000L
      currentSignals.groupBy { it.symbol.uppercase() }.forEach { (ticker, sigs) ->
        val maxTs = sigs.maxOfOrNull { it.timestampSec } ?: fallbackNowSec
        nextMap[ticker] = maxOf(nextMap[ticker] ?: 0L, maxTs)
      }
      val nextDismissed = (state.dismissedCryptoSignalIds + currentSignals.map { it.id })
        .toList()
        .takeLast(500)
        .toSet()
      persisted = nextMap.toMap() to nextDismissed
      state.copy(
        dismissedCryptoSignalIds = nextDismissed,
        cryptoSignalsClearedAtByTicker = nextMap.toMap(),
      )
    }
    persisted?.let { (clearedMap, dismissedIds) ->
      watchlistStorage?.saveCryptoClearedSignalsState(clearedMap, dismissedIds)
    }
  }

  fun restoreCryptoSignals() {
    var persisted: Pair<Map<String, Long>, Set<String>>? = null
    _uiState.update { state ->
      val activeIds = state.cryptoFeedRawSignals.map { it.id }.toSet()
      val nextDismissed = if (state.showAllCryptoInChartFeed) {
        emptySet()
      } else {
        state.dismissedCryptoSignalIds - activeIds
      }
      val nextMap = if (state.showAllCryptoInChartFeed) {
        emptyMap()
      } else {
        state.cryptoSignalsClearedAtByTicker - state.selectedCryptoSymbol.ticker.uppercase()
      }
      persisted = nextMap to nextDismissed
      state.copy(
        dismissedCryptoSignalIds = nextDismissed,
        cryptoSignalsClearedAtByTicker = nextMap,
      )
    }
    persisted?.let { (clearedMap, dismissedIds) ->
      watchlistStorage?.saveCryptoClearedSignalsState(clearedMap, dismissedIds)
    }
  }

  fun focusCryptoSignal(signal: TradeSignal) {
    val targetSymbol = _uiState.value.cryptoWatchlist.firstOrNull {
      it.ticker.equals(signal.symbol, ignoreCase = true)
    } ?: return
    focusCounter += 1L
    _uiState.update {
      it.copy(
        selectedCryptoSymbol = targetSymbol,
        currentTab = TerminalTab.CRYPTO,
        isInspectMode = false,
        focusRequest = ChartFocusRequest(
          requestId = focusCounter,
          symbol = targetSymbol,
          candleIndex = signal.candleIndex,
        ),
      )
    }
  }

  // --- Options ---

  fun selectOptionSide(side: OptionSide) {
    _uiState.update { it.copy(selectedOptionSide = side) }
  }

  fun toggleShowAllStrikes() {
    _uiState.update { it.copy(showAllStrikes = !it.showAllStrikes) }
  }

  fun selectOptionExpiration(expirationSec: Long) {
    val sym = _uiState.value.selectedSymbol
    refreshOptionsChain(sym, expirationSec)
  }

  fun refreshSelectedOptions() {
    val sym = _uiState.value.selectedSymbol
    val exp = _uiState.value.optionsChains[sym.ticker]?.selectedExpiration
    refreshOptionsChain(sym, exp)
  }

  fun openOptionContractChart(contract: OptionContract) {
    val initialRange = OptionChartRange.DAY_1
    _uiState.update {
      it.copy(
        selectedOptionContract = contract,
        optionContractChart = OptionContractChartState(
          contractSymbol = contract.contractSymbol,
          range = initialRange,
          isLoading = true,
        ),
      )
    }
    fetchOptionContractChartInternal(contract.contractSymbol, initialRange, allowAutoFallback = true)
  }

  fun closeOptionContractChart() {
    optionChartJob?.cancel()
    optionChartJob = null
    _uiState.update {
      it.copy(
        selectedOptionContract = null,
        optionContractChart = OptionContractChartState(),
      )
    }
  }

  fun selectOptionChartRange(range: OptionChartRange) {
    val contract = _uiState.value.selectedOptionContract ?: return
    _uiState.update {
      it.copy(
        optionContractChart = OptionContractChartState(
          contractSymbol = contract.contractSymbol,
          range = range,
          isLoading = true,
        ),
      )
    }
    fetchOptionContractChartInternal(contract.contractSymbol, range, allowAutoFallback = false)
  }

  fun refreshOptionContractChart() {
    val contract = _uiState.value.selectedOptionContract ?: return
    val range = _uiState.value.optionContractChart.range
    _uiState.update {
      it.copy(
        optionContractChart = it.optionContractChart.copy(
          isLoading = true,
          errorMessage = null,
        ),
      )
    }
    fetchOptionContractChartInternal(contract.contractSymbol, range, allowAutoFallback = false)
  }

  private fun fetchOptionContractChartInternal(
    contractSymbol: String,
    range: OptionChartRange,
    allowAutoFallback: Boolean,
  ) {
    optionChartJob?.cancel()
    optionChartJob = viewModelScope.launch {
      val result = repository.fetchOptionContractChart(contractSymbol, range)
      if (allowAutoFallback && range == OptionChartRange.DAY_1) {
        val loaded = result.getOrNull()
        if (loaded != null && !loaded.hasBars) {
          // Off-hours or illiquid intraday session: try 5D, then 1M so the user sees real historical movement.
          val fiveDay = repository.fetchOptionContractChart(contractSymbol, OptionChartRange.DAY_5)
          val fiveDayLoaded = fiveDay.getOrNull()
          if (fiveDayLoaded != null && fiveDayLoaded.hasBars) {
            _uiState.update { state ->
              if (state.selectedOptionContract?.contractSymbol == contractSymbol) {
                state.copy(optionContractChart = fiveDayLoaded)
              } else state
            }
            return@launch
          }
          val oneMonth = repository.fetchOptionContractChart(contractSymbol, OptionChartRange.MONTH_1)
          val oneMonthLoaded = oneMonth.getOrNull()
          if (oneMonthLoaded != null && oneMonthLoaded.hasBars) {
            _uiState.update { state ->
              if (state.selectedOptionContract?.contractSymbol == contractSymbol) {
                state.copy(optionContractChart = oneMonthLoaded)
              } else state
            }
            return@launch
          }
        }
      }

      _uiState.update { state ->
        if (state.selectedOptionContract?.contractSymbol != contractSymbol) return@update state
        val updated = result.fold(
          onSuccess = { it },
          onFailure = { err ->
            state.optionContractChart.copy(
              isLoading = false,
              hasLoaded = true,
              errorMessage = err.message ?: "Unable to load historical prices for $contractSymbol.",
            )
          },
        )
        state.copy(optionContractChart = updated)
      }
    }
  }

  fun refreshIvRank(symbol: WatchedSymbol = _uiState.value.selectedSymbol) {
    ivRankJob?.cancel()
    val ticker = symbol.ticker
    _uiState.update { state ->
      val current = state.ivRankByTicker[ticker] ?: IvRankState(symbol = ticker)
      state.copy(
        ivRankByTicker = state.ivRankByTicker + (ticker to current.copy(isLoading = true, errorMessage = null)),
      )
    }
    ivRankJob = viewModelScope.launch {
      val result = repository.fetchVolatilityHistory(ticker)
      _uiState.update { state ->
        val updated = result.fold(
          onSuccess = { it },
          onFailure = { err ->
            val prev = state.ivRankByTicker[ticker] ?: IvRankState(symbol = ticker)
            prev.copy(
              isLoading = false,
              errorMessage = err.message ?: "Unable to load volatility rank history for $ticker.",
            )
          },
        )
        state.copy(ivRankByTicker = state.ivRankByTicker + (ticker to updated))
      }
    }
  }

  private fun refreshOptionsChain(symbol: WatchedSymbol, expirationSec: Long?) {
    optionsJob?.cancel()
    _uiState.update { state ->
      val current = state.optionsChains[symbol.ticker] ?: OptionsChainState(symbol = symbol)
      state.copy(
        optionsChains = state.optionsChains + (symbol.ticker to current.copy(isLoading = true, errorMessage = null)),
      )
    }

    optionsJob = viewModelScope.launch {
      val fallbackSpot = _uiState.value.snapshots[symbol.ticker]?.lastPrice ?: 0.0
      val result = repository.fetchOptionsChain(
        watched = symbol,
        expirationDateSec = expirationSec,
        fallbackSpotPrice = fallbackSpot,
      )
      _uiState.update { state ->
        val updated = result.fold(
          onSuccess = { it },
          onFailure = { err ->
            val prev = state.optionsChains[symbol.ticker] ?: OptionsChainState(symbol = symbol)
            prev.copy(
              isLoading = false,
              errorMessage = err.message ?: "Unable to fetch live options chain.",
            )
          },
        )
        state.copy(optionsChains = state.optionsChains + (symbol.ticker to updated))
      }
    }
  }

  // --- Chart & Settings ---

  fun selectRange(range: ChartRange) {
    if (_uiState.value.selectedRange == range) return
    _uiState.update { state ->
      state.copy(
        selectedRange = range,
        isInspectMode = false,
        focusRequest = null,
      )
    }
    hasInitialCryptoFetch = false
    restartPolling()
  }

  fun toggleChartStyle() {
    _uiState.update {
      val next = if (it.chartStyle == ChartStyle.CANDLES) ChartStyle.LINE else ChartStyle.CANDLES
      it.copy(chartStyle = next)
    }
  }

  fun setChartStyle(style: ChartStyle) {
    _uiState.update { it.copy(chartStyle = style) }
  }

  fun toggleInspectMode() {
    _uiState.update { it.copy(isInspectMode = !it.isInspectMode) }
  }

  fun toggleTheme() {
    _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
  }

  fun toggleChartTheme() {
    var nextDark = true
    _uiState.update { state ->
      nextDark = !state.isChartDarkTheme
      state.copy(isChartDarkTheme = nextDark)
    }
    watchlistStorage?.saveChartDarkTheme(nextDark)
  }

  fun setPollInterval(interval: PollInterval) {
    _uiState.update { it.copy(pollInterval = interval) }
    restartPolling()
  }

  fun toggleExtendedHours() {
    _uiState.update { it.copy(includePrePost = !it.includePrePost) }
    restartPolling()
  }

  fun updateOverlays(transform: (ChartOverlays) -> ChartOverlays) {
    var persistedOverlays: ChartOverlays? = null
    _uiState.update { state ->
      val next = transform(state.overlays)
      persistedOverlays = next
      state.copy(overlays = next)
    }
    persistedOverlays?.let { watchlistStorage?.saveChartOverlays(it) }
  }

  fun updateSignalConfig(transform: (SignalConfig) -> SignalConfig) {
    var persistedConfig: SignalConfig? = null
    _uiState.update { state ->
      val newConfig = transform(state.signalConfig)
      persistedConfig = newConfig
      val recomputed = state.snapshots.mapValues { (_, snap) ->
        if (snap.candles.isEmpty()) snap
        else {
          val analysis = TechnicalSignalEngine.analyze(
            symbol = snap.watched.ticker,
            rawCandles = snap.candles,
            config = newConfig,
          )
          snap.copy(
            candles = analysis.enrichedCandles,
            signals = analysis.signals,
            activeSignal = analysis.activeSignal,
            openingRange15m = analysis.openingRange15m,
            trendlineSegments = analysis.trendlineSegments,
            trendConfirmation = analysis.trendConfirmation,
            currentRsi = analysis.currentRsi,
            currentEmaFast = analysis.currentEmaFast,
            currentEmaSlow = analysis.currentEmaSlow,
            currentVwap = analysis.currentVwap,
          )
        }
      }
      val recomputedCrypto = state.cryptoSnapshots.mapValues { (_, snap) ->
        if (snap.candles.isEmpty()) snap
        else {
          val analysis = TechnicalSignalEngine.analyze(
            symbol = snap.watched.ticker,
            rawCandles = snap.candles,
            config = newConfig,
          )
          snap.copy(
            candles = analysis.enrichedCandles,
            signals = analysis.signals,
            activeSignal = analysis.activeSignal,
            openingRange15m = analysis.openingRange15m,
            trendlineSegments = analysis.trendlineSegments,
            trendConfirmation = analysis.trendConfirmation,
            currentRsi = analysis.currentRsi,
            currentEmaFast = analysis.currentEmaFast,
            currentEmaSlow = analysis.currentEmaSlow,
            currentVwap = analysis.currentVwap,
          )
        }
      }
      state.copy(signalConfig = newConfig, snapshots = recomputed, cryptoSnapshots = recomputedCrypto)
    }
    persistedConfig?.let { watchlistStorage?.saveSignalConfig(it) }
  }

  fun setSignalFilter(filter: SignalFilter) {
    _uiState.update { it.copy(signalFilter = filter) }
  }

  fun clearSignalsTab() {
    var persisted: Pair<Long, Set<String>>? = null
    _uiState.update { state ->
      val currentIds = state.allSignalsSorted.map { it.id }
      if (currentIds.isEmpty()) return@update state
      val maxSigTs = state.allSignalsSorted.maxOfOrNull { it.timestampSec } ?: 0L
      val fallbackNowSec = System.currentTimeMillis() / 1000L
      val nextClearedAt = maxOf(
        state.signalsClearedAtSec,
        if (maxSigTs > 0L) maxSigTs else fallbackNowSec,
      )
      val nextDismissed = (state.dismissedSignalIds + currentIds)
        .toList()
        .takeLast(500)
        .toSet()
      persisted = nextClearedAt to nextDismissed
      state.copy(
        signalsClearedAtSec = nextClearedAt,
        dismissedSignalIds = nextDismissed,
        signalFilter = SignalFilter.ALL,
      )
    }
    persisted?.let { (clearedAtSec, dismissedIds) ->
      watchlistStorage?.saveClearedSignalsState(clearedAtSec, dismissedIds)
    }
  }

  fun restoreClearedSignals() {
    watchlistStorage?.saveClearedSignalsState(0L, emptySet())
    _uiState.update {
      it.copy(
        dismissedSignalIds = emptySet(),
        signalsClearedAtSec = 0L,
      )
    }
  }

  fun clearChartSignals() {
    var persisted: Pair<Map<String, Long>, Set<String>>? = null
    _uiState.update { state ->
      val currentSignals = state.chartFeedRawSignals
      if (currentSignals.isEmpty()) return@update state
      val nextMap = state.chartSignalsClearedAtByTicker.toMutableMap()
      val fallbackNowSec = System.currentTimeMillis() / 1000L
      currentSignals.groupBy { it.symbol.uppercase() }.forEach { (ticker, sigs) ->
        val maxTs = sigs.maxOfOrNull { it.timestampSec } ?: fallbackNowSec
        nextMap[ticker] = maxOf(nextMap[ticker] ?: 0L, maxTs)
      }
      val nextDismissed = (state.dismissedChartSignalIds + currentSignals.map { it.id })
        .toList()
        .takeLast(500)
        .toSet()
      persisted = nextMap.toMap() to nextDismissed
      state.copy(
        dismissedChartSignalIds = nextDismissed,
        chartSignalsClearedAtByTicker = nextMap.toMap(),
      )
    }
    persisted?.let { (clearedMap, dismissedIds) ->
      watchlistStorage?.saveChartClearedSignalsState(clearedMap, dismissedIds)
    }
  }

  fun restoreChartSignals() {
    var persisted: Pair<Map<String, Long>, Set<String>>? = null
    _uiState.update { state ->
      val activeIds = state.chartFeedRawSignals.map { it.id }.toSet()
      val nextDismissed = if (state.showAllTickersInChartFeed) {
        emptySet()
      } else {
        state.dismissedChartSignalIds - activeIds
      }
      val nextMap = if (state.showAllTickersInChartFeed) {
        emptyMap()
      } else {
        state.chartSignalsClearedAtByTicker - state.selectedSymbol.ticker.uppercase()
      }
      persisted = nextMap to nextDismissed
      state.copy(
        dismissedChartSignalIds = nextDismissed,
        chartSignalsClearedAtByTicker = nextMap,
      )
    }
    persisted?.let { (clearedMap, dismissedIds) ->
      watchlistStorage?.saveChartClearedSignalsState(clearedMap, dismissedIds)
    }
  }

  fun toggleAllTickersInChartFeed() {
    _uiState.update { it.copy(showAllTickersInChartFeed = !it.showAllTickersInChartFeed) }
  }

  fun setShowSettingsSheet(show: Boolean) {
    _uiState.update { it.copy(showSettingsSheet = show) }
  }

  fun setShowFeedInfoSheet(show: Boolean) {
    _uiState.update { it.copy(showFeedInfoSheet = show) }
  }

  fun focusSignal(signal: TradeSignal) {
    val targetSymbol = _uiState.value.watchlist.firstOrNull {
      it.ticker.equals(signal.symbol, ignoreCase = true)
    } ?: return
    focusCounter += 1L
    _uiState.update {
      it.copy(
        selectedSymbol = targetSymbol,
        currentTab = TerminalTab.CHART,
        isInspectMode = false,
        focusRequest = ChartFocusRequest(
          requestId = focusCounter,
          symbol = targetSymbol,
          candleIndex = signal.candleIndex,
        ),
      )
    }
  }

  fun consumeFocusRequest() {
    _uiState.update { it.copy(focusRequest = null) }
  }

  fun refreshCryptoFearGreed() {
    fearGreedJob?.cancel()
    _uiState.update {
      it.copy(
        cryptoFearGreed = it.cryptoFearGreed.copy(
          isLoading = true,
          errorMessage = null,
        )
      )
    }
    fearGreedJob = viewModelScope.launch {
      val result = repository.fetchCryptoFearGreed()
      _uiState.update { state ->
        state.copy(
          cryptoFearGreed = result.fold(
            onSuccess = { it },
            onFailure = { err ->
              state.cryptoFearGreed.copy(
                isLoading = false,
                errorMessage = err.message ?: "Unable to load Fear & Greed Index.",
              )
            },
          )
        )
      }
    }
  }

  fun refreshCryptoMacroMetrics() {
    cryptoMacroJob?.cancel()
    _uiState.update {
      it.copy(
        altcoinSeason = it.altcoinSeason.copy(isLoading = true, errorMessage = null),
        btcDominance = it.btcDominance.copy(isLoading = true, errorMessage = null),
      )
    }
    cryptoMacroJob = viewModelScope.launch {
      val result = repository.fetchCryptoMacroMetrics()
      _uiState.update { state ->
        result.fold(
          onSuccess = { (altState, domState) ->
            state.copy(
              altcoinSeason = altState,
              btcDominance = domState,
            )
          },
          onFailure = { err ->
            val msg = err.message ?: "Unable to load crypto macro metrics."
            state.copy(
              altcoinSeason = state.altcoinSeason.copy(isLoading = false, errorMessage = msg),
              btcDominance = state.btcDominance.copy(isLoading = false, errorMessage = msg),
            )
          },
        )
      }
    }
  }

  fun refreshStockFearGreed() {
    stockFearGreedJob?.cancel()
    _uiState.update {
      it.copy(
        stockFearGreed = it.stockFearGreed.copy(
          isLoading = true,
          errorMessage = null,
        )
      )
    }
    stockFearGreedJob = viewModelScope.launch {
      val result = repository.fetchStockFearGreed()
      _uiState.update { state ->
        state.copy(
          stockFearGreed = result.fold(
            onSuccess = { it },
            onFailure = { err ->
              state.stockFearGreed.copy(
                isLoading = false,
                errorMessage = err.message ?: "Unable to load Stock Fear & Greed Index.",
              )
            },
          )
        )
      }
    }
  }

  fun refreshBullMarketPeakSignals() {
    bullPeakJob?.cancel()
    _uiState.update {
      it.copy(
        bullMarketPeak = it.bullMarketPeak.copy(
          isLoading = true,
          errorMessage = null,
        )
      )
    }
    bullPeakJob = viewModelScope.launch {
      val result = repository.fetchBullMarketPeakSignals()
      _uiState.update { state ->
        state.copy(
          bullMarketPeak = result.fold(
            onSuccess = { it },
            onFailure = { err ->
              state.bullMarketPeak.copy(
                isLoading = false,
                errorMessage = err.message ?: "Unable to load Bull Market Peak Signals.",
              )
            },
          )
        )
      }
    }
    if (_uiState.value.cryptoFearGreed.current == null && !_uiState.value.cryptoFearGreed.isLoading) {
      refreshCryptoFearGreed()
    }
    if ((_uiState.value.altcoinSeason.index == null && !_uiState.value.altcoinSeason.isLoading) ||
      (_uiState.value.btcDominance.btcDominancePct == null && !_uiState.value.btcDominance.isLoading)
    ) {
      refreshCryptoMacroMetrics()
    }
  }

  fun refreshCryptoLiquidations() {
    liquidationsJob?.cancel()
    _uiState.update {
      it.copy(
        cryptoLiquidations = it.cryptoLiquidations.copy(
          isLoading = true,
          errorMessage = null,
        )
      )
    }
    liquidationsJob = viewModelScope.launch {
      val result = repository.fetchCryptoLiquidations()
      _uiState.update { state ->
        state.copy(
          cryptoLiquidations = result.fold(
            onSuccess = { it },
            onFailure = { err ->
              state.cryptoLiquidations.copy(
                isLoading = false,
                errorMessage = err.message ?: "Unable to load live liquidation data.",
              )
            },
          )
        )
      }
    }
  }

  fun refreshNow() {
    viewModelScope.launch {
      fetchAllSymbols()
      fetchCryptoSymbols()
      when (_uiState.value.currentTab) {
        TerminalTab.CHART -> {
          refreshStockFearGreed()
          refreshQuarterlyDividends(_uiState.value.selectedSymbol)
          refreshDailyVolume(_uiState.value.selectedSymbol)
          refreshLongShort(_uiState.value.selectedSymbol)
        }
        TerminalTab.CRYPTO -> {
          refreshCryptoFearGreed()
          refreshCryptoMacroMetrics()
          refreshBullMarketPeakSignals()
          refreshCryptoLiquidations()
        }
        TerminalTab.OPTIONS -> {
          refreshSelectedOptions()
          refreshIvRank(_uiState.value.selectedSymbol)
        }
        TerminalTab.NEWS -> refreshNewsAndEarnings()
        else -> Unit
      }
    }
  }

  private fun restartPolling() {
    pollJob?.cancel()
    if (!isAppActive) return
    pollJob = viewModelScope.launch {
      while (isActive) {
        if (_uiState.value.currentTab == TerminalTab.CRYPTO) {
          fetchCryptoSymbols()
        } else {
          fetchAllSymbols()
          if (!hasInitialCryptoFetch) {
            fetchCryptoSymbols()
          }
        }
        val delayMs = _uiState.value.pollInterval.millis ?: break
        delay(delayMs)
      }
    }
  }

  private suspend fun fetchAllSymbols() {
    val stateNow = _uiState.value
    val symbols = stateNow.watchlist
    if (symbols.isEmpty()) return

    needsStockRangeRefresh = false
    _uiState.update { it.copy(isRefreshing = true) }

    val results = coroutineScope {
      symbols.map { watched ->
        async {
          watched to repository.fetchTickerSnapshot(
            watched = watched,
            range = stateNow.selectedRange,
            includePrePost = stateNow.includePrePost,
            signalConfig = stateNow.signalConfig,
          )
        }
      }.awaitAll()
    }

    val syncTime = System.currentTimeMillis()
    _uiState.update { state ->
      val updatedMap = state.snapshots.toMutableMap()
      var anySuccess = false
      results.forEach { (watched, result) ->
        // Ignore stale results for symbols removed while fetching
        if (state.watchlist.none { it.ticker == watched.ticker }) return@forEach
        result.fold(
          onSuccess = { snap ->
            anySuccess = true
            updatedMap[watched.ticker] = snap
          },
          onFailure = { error ->
            val existing = updatedMap[watched.ticker] ?: TickerSnapshot(watched = watched)
            updatedMap[watched.ticker] = existing.copy(
              isLoading = false,
              errorMessage = error.message ?: "Unable to reach live market feed.",
            )
          },
        )
      }
      state.copy(
        snapshots = updatedMap,
        isRefreshing = false,
        lastSyncMs = if (anySuccess) syncTime else state.lastSyncMs,
      )
    }
  }

  private suspend fun fetchCryptoSymbols() {
    val stateNow = _uiState.value
    val symbols = stateNow.cryptoWatchlist
    if (symbols.isEmpty()) return

    _uiState.update { it.copy(isRefreshing = true) }

    val results = coroutineScope {
      symbols.map { watched ->
        async {
          watched to repository.fetchTickerSnapshot(
            watched = watched,
            range = stateNow.selectedRange,
            includePrePost = true,
            signalConfig = stateNow.signalConfig,
          )
        }
      }.awaitAll()
    }

    hasInitialCryptoFetch = true
    val syncTime = System.currentTimeMillis()
    _uiState.update { state ->
      val updatedMap = state.cryptoSnapshots.toMutableMap()
      var anySuccess = false
      results.forEach { (watched, result) ->
        if (state.cryptoWatchlist.none { it.ticker == watched.ticker }) return@forEach
        result.fold(
          onSuccess = { snap ->
            anySuccess = true
            updatedMap[watched.ticker] = snap
          },
          onFailure = { error ->
            val existing = updatedMap[watched.ticker] ?: TickerSnapshot(watched = watched)
            updatedMap[watched.ticker] = existing.copy(
              isLoading = false,
              errorMessage = error.message ?: "Unable to reach live crypto feed.",
            )
          },
        )
      }
      state.copy(
        cryptoSnapshots = updatedMap,
        isRefreshing = false,
        lastSyncMs = if (anySuccess) syncTime else state.lastSyncMs,
      )
    }
  }

  companion object {
    fun factory(appContext: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return MarketViewModel(
            repository = MarketRepository(),
            watchlistStorage = WatchlistStorage(appContext),
          ) as T
        }
      }
  }
}
