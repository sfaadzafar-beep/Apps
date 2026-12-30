package com.example.model

data class WatchedSymbol(
  val ticker: String,
  val companyName: String,
  val shortTag: String = "Equity",
  val defaultExchange: String = "US Market",
  val isCustom: Boolean = false,
  val isCrypto: Boolean = false,
) {
  val displayTicker: String
    get() = if (isCrypto) ticker.removeSuffix("-USD") else ticker

  companion object {
    val SPY = WatchedSymbol("SPY", "SPDR S&P 500 ETF", "Index ETF", "NYSE Arca", isCustom = false)
    val QQQ = WatchedSymbol("QQQ", "Invesco QQQ Trust", "Nasdaq-100", "NASDAQ", isCustom = false)
    val NVDA = WatchedSymbol("NVDA", "NVIDIA Corp.", "Semis / AI", "NASDAQ", isCustom = false)
    val ANT = WatchedSymbol("ANT", "Anthropic, PBC", "AI Research", "NASDAQ", isCustom = false)

    val DEFAULTS: List<WatchedSymbol> = listOf(SPY, QQQ, NVDA, ANT)

    val POPULAR_SUGGESTIONS: List<WatchedSymbol> = listOf(
      WatchedSymbol("AAPL", "Apple Inc.", "Big Tech", "NASDAQ", isCustom = true),
      WatchedSymbol("MSFT", "Microsoft Corp.", "Cloud / AI", "NASDAQ", isCustom = true),
      WatchedSymbol("TSLA", "Tesla, Inc.", "EV / AI", "NASDAQ", isCustom = true),
      WatchedSymbol("AMZN", "Amazon.com, Inc.", "Cloud / Retail", "NASDAQ", isCustom = true),
      WatchedSymbol("META", "Meta Platforms", "Social / AI", "NASDAQ", isCustom = true),
      WatchedSymbol("GOOGL", "Alphabet Inc.", "Search / AI", "NASDAQ", isCustom = true),
      WatchedSymbol("AMD", "Advanced Micro Devices", "Semis", "NASDAQ", isCustom = true),
      WatchedSymbol("AVGO", "Broadcom Inc.", "Semis", "NASDAQ", isCustom = true),
      WatchedSymbol("PLTR", "Palantir Technologies", "Software / AI", "NASDAQ", isCustom = true),
      WatchedSymbol("NFLX", "Netflix, Inc.", "Streaming", "NASDAQ", isCustom = true),
      WatchedSymbol("IWM", "iShares Russell 2000", "Small-Cap ETF", "NYSE Arca", isCustom = true),
      WatchedSymbol("DIA", "SPDR Dow Jones ETF", "Index ETF", "NYSE Arca", isCustom = true),
    )

    val BTC = WatchedSymbol("BTC-USD", "Bitcoin USD", "Layer 1", "Crypto 24/7", isCustom = false, isCrypto = true)
    val ETH = WatchedSymbol("ETH-USD", "Ethereum USD", "Smart Contracts", "Crypto 24/7", isCustom = false, isCrypto = true)
    val SOL = WatchedSymbol("SOL-USD", "Solana USD", "Layer 1", "Crypto 24/7", isCustom = false, isCrypto = true)
    val XRP = WatchedSymbol("XRP-USD", "XRP USD", "Payments", "Crypto 24/7", isCustom = false, isCrypto = true)
    val DOGE = WatchedSymbol("DOGE-USD", "Dogecoin USD", "Meme", "Crypto 24/7", isCustom = false, isCrypto = true)

    val CRYPTO_DEFAULTS: List<WatchedSymbol> = listOf(BTC, ETH, SOL, XRP, DOGE)

    val CRYPTO_SUGGESTIONS: List<WatchedSymbol> = listOf(
      WatchedSymbol("ADA-USD", "Cardano USD", "Layer 1", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("AVAX-USD", "Avalanche USD", "Layer 1", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("LINK-USD", "Chainlink USD", "Oracle", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("BNB-USD", "BNB USD", "Exchange", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("LTC-USD", "Litecoin USD", "Payments", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("DOT-USD", "Polkadot USD", "Interop", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("BCH-USD", "Bitcoin Cash USD", "Payments", "Crypto 24/7", isCustom = true, isCrypto = true),
      WatchedSymbol("SHIB-USD", "Shiba Inu USD", "Meme", "Crypto 24/7", isCustom = true, isCrypto = true),
    )
  }
}

data class SymbolSearchResult(
  val ticker: String,
  val companyName: String,
  val exchange: String,
  val quoteType: String,
)

enum class ChartRange(
  val chipLabel: String,
  val queryRange: String,
  val queryInterval: String,
  val isIntraday: Boolean,
  val lookbackDays: Int? = null,
) {
  DAY_1M("1D•1m", "1d", "1m", true),
  DAY_2M("1D•2m", "1d", "2m", true),
  DAY_5M("1D•5m", "1d", "5m", true),
  DAY_15M("1D•15m", "1d", "15m", true),
  WEEK_7_15M("7D•15m", "1mo", "15m", true, lookbackDays = 7),
  MONTH_1H("1M•1h", "1mo", "1h", false),
  QUARTER_1D("3M•1d", "3mo", "1d", false),
  YTD_1D("YTD•1d", "ytd", "1d", false),
}

enum class ChartStyle {
  CANDLES,
  LINE,
}

enum class PollInterval(
  val label: String,
  val millis: Long?,
) {
  FIVE_SEC("5s", 5_000L),
  FIFTEEN_SEC("15s", 15_000L),
  THIRTY_SEC("30s", 30_000L),
  SIXTY_SEC("60s", 60_000L),
  MANUAL("Manual", null),
}

enum class SignalAction {
  BUY,
  SELL,
  HOLD,
}

enum class SignalFilter {
  ALL,
  BUY,
  SELL,
}

enum class OptionSide {
  CALL,
  PUT,
}

data class SignalConfig(
  val fastEmaPeriod: Int = 9,
  val slowEmaPeriod: Int = 21,
  val rsiPeriod: Int = 14,
  val rsiOversold: Double = 20.0,
  val rsiOverbought: Double = 80.0,
  val trendlineLength: Int = 14,
  val trendlineSlope: Double = 1.0,
  val trendEmaPeriod: Int = 50,
  val volumeConfirmMult: Double = 1.2,
  val filterSignalsByTrend: Boolean = false,
)

data class ChartOverlays(
  val showEmaFast: Boolean = true,
  val showEmaSlow: Boolean = false,
  val showVwap: Boolean = true,
  val showOpeningRange: Boolean = true,
  val showTrendlines: Boolean = true,
  val showTrendFilter: Boolean = true,
  val showMomentumPane: Boolean = true,
  val showRsiPane: Boolean = true,
  val showVolume: Boolean = true,
  val showSignals: Boolean = true,
  val showSignalPrices: Boolean = true,
  val showPrevClose: Boolean = true,
)

data class CandlePoint(
  val timestampSec: Long,
  val open: Double,
  val high: Double,
  val low: Double,
  val close: Double,
  val volume: Long,
  val emaFast: Double? = null,
  val emaSlow: Double? = null,
  val trendEma: Double? = null,
  val vwap: Double? = null,
  val rsi: Double? = null,
  val macdLine: Double? = null,
  val macdSignal: Double? = null,
  val macdHist: Double? = null,
  val relativeVolume: Double? = null,
)

data class OpeningRange15m(
  val high: Double,
  val low: Double,
  val mid: Double,
  val startIndex: Int,
  val endIndex: Int,
  val startTimestampSec: Long,
  val endTimestampSec: Long,
  val isComplete: Boolean,
)

enum class TrendlineKind {
  UPPER_RESISTANCE,
  LOWER_SUPPORT,
}

data class TrendlineSegment(
  val kind: TrendlineKind,
  val startIndex: Int,
  val endIndex: Int,
  val startPrice: Double,
  val endPrice: Double,
  val breakIndex: Int? = null,
  val isActive: Boolean = false,
)

enum class TrendDirection(val label: String) {
  UPTREND("UPTREND"),
  DOWNTREND("DOWNTREND"),
  RANGING("RANGING"),
}

data class TrendConfirmationSummary(
  val direction: TrendDirection = TrendDirection.RANGING,
  val trendEmaValue: Double? = null,
  val distanceFromTrendPct: Double? = null,
  val isSlopeRising: Boolean? = null,
  val macdHist: Double? = null,
  val macdLine: Double? = null,
  val macdSignal: Double? = null,
  val momentumBullish: Boolean? = null,
  val momentumRising: Boolean = false,
  val relativeVolume: Double? = null,
  val volumeConfirmed: Boolean = false,
  val volumeThreshold: Double = 1.2,
  val overallLabel: String = "Awaiting bars",
  val isFullyConfirmed: Boolean = false,
)

data class TradeSignal(
  val id: String,
  val symbol: String,
  val action: SignalAction,
  val timestampSec: Long,
  val candleIndex: Int,
  val price: Double,
  val strength: Int, // 1..3
  val indicator: String,
  val reason: String,
  val isTrendlineBreak: Boolean = false,
  val trendAligned: Boolean = true,
  val momentumConfirmed: Boolean = false,
  val volumeConfirmed: Boolean = false,
  val relativeVolume: Double? = null,
)

data class ActiveSignalSummary(
  val action: SignalAction,
  val strength: Int,
  val headline: String,
  val detail: String,
  val updatedAtSec: Long,
)

data class TopOfBookQuote(
  val bid: Double? = null,
  val bidSize: Long? = null,
  val ask: Double? = null,
  val askSize: Long? = null,
  val lastPrice: Double? = null,
  val quoteTimeSec: Long? = null,
) {
  val hasBidAsk: Boolean
    get() = (bid != null && bid > 0.0) || (ask != null && ask > 0.0)

  val spread: Double?
    get() = if (bid != null && ask != null && bid > 0.0 && ask > 0.0 && ask >= bid) {
      ask - bid
    } else null

  val spreadPercent: Double?
    get() {
      val s = spread ?: return null
      val mid = ((bid ?: 0.0) + (ask ?: 0.0)) / 2.0
      return if (mid > 0.0) (s / mid) * 100.0 else null
    }
}

data class OptionContract(
  val contractSymbol: String,
  val side: OptionSide,
  val strike: Double,
  val expirationSec: Long,
  val lastPrice: Double,
  val bid: Double,
  val ask: Double,
  val change: Double,
  val percentChange: Double,
  val volume: Long,
  val openInterest: Long,
  val impliedVolatility: Double,
  val delta: Double?,
  val inTheMoney: Boolean,
)

data class OptionsChainState(
  val symbol: WatchedSymbol,
  val underlyingPrice: Double = 0.0,
  val expirationDates: List<Long> = emptyList(),
  val selectedExpiration: Long? = null,
  val calls: List<OptionContract> = emptyList(),
  val puts: List<OptionContract> = emptyList(),
  val topOfBook: TopOfBookQuote = TopOfBookQuote(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasData: Boolean
    get() = calls.isNotEmpty() || puts.isNotEmpty()
}

data class TickerSnapshot(
  val watched: WatchedSymbol,
  val displayName: String = watched.companyName,
  val exchangeName: String = watched.defaultExchange,
  val marketState: String = "",
  val currency: String = "USD",
  val lastPrice: Double = 0.0,
  val previousClose: Double = 0.0,
  val openPrice: Double = 0.0,
  val dayHigh: Double = 0.0,
  val dayLow: Double = 0.0,
  val volume: Long = 0L,
  val change: Double = 0.0,
  val changePercent: Double = 0.0,
  val lastUpdatedMs: Long = 0L,
  val isLoading: Boolean = false,
  val hasData: Boolean = false,
  val errorMessage: String? = null,
  val candles: List<CandlePoint> = emptyList(),
  val signals: List<TradeSignal> = emptyList(),
  val activeSignal: ActiveSignalSummary = ActiveSignalSummary(
    action = SignalAction.HOLD,
    strength = 1,
    headline = "Awaiting bars",
    detail = "Loading live intraday feed",
    updatedAtSec = 0L,
  ),
  val openingRange15m: OpeningRange15m? = null,
  val trendlineSegments: List<TrendlineSegment> = emptyList(),
  val trendConfirmation: TrendConfirmationSummary = TrendConfirmationSummary(),
  val currentRsi: Double? = null,
  val currentEmaFast: Double? = null,
  val currentEmaSlow: Double? = null,
  val currentVwap: Double? = null,
)

enum class NewsImpactTag(val label: String) {
  EARNINGS("EARNINGS"),
  MACRO("MACRO"),
  ANALYST("ANALYST"),
  CATALYST("CATALYST"),
  MARKET("MARKET"),
}

enum class NewsViewMode {
  ALL,
  NEWS,
  GOV,
  CRYPTO,
  EARNINGS,
}

data class NewsArticle(
  val id: String,
  val title: String,
  val publisher: String,
  val url: String,
  val publishedSec: Long,
  val relatedTickers: List<String>,
  val impactTag: NewsImpactTag,
  val isGovRelated: Boolean = false,
  val isDirectPriceImpact: Boolean = false,
  val isCryptoRelated: Boolean = false,
  val isCryptoDirectPriceImpact: Boolean = false,
)

data class EarningsQuarterResult(
  val quarterLabel: String,
  val periodEndSec: Long,
  val epsEstimate: Double?,
  val epsActual: Double?,
  val surprisePercent: Double?,
) {
  val isBeat: Boolean?
    get() = if (epsActual != null && epsEstimate != null) epsActual >= epsEstimate else null
}

data class EarningsEvent(
  val symbol: String,
  val companyName: String,
  val nextEarningsDateSec: Long?,
  val nextEarningsEndDateSec: Long?,
  val isDateRange: Boolean,
  val epsEstimateAvg: Double?,
  val epsEstimateLow: Double?,
  val epsEstimateHigh: Double?,
  val revenueEstimateAvg: Long?,
  val revenueEstimateLow: Long?,
  val revenueEstimateHigh: Long?,
  val exDividendDateSec: Long?,
  val history: List<EarningsQuarterResult>,
)

data class NewsEarningsState(
  val articles: List<NewsArticle> = emptyList(),
  val earnings: List<EarningsEvent> = emptyList(),
  val isLoadingNews: Boolean = false,
  val isLoadingEarnings: Boolean = false,
  val newsError: String? = null,
  val earningsError: String? = null,
  val lastUpdatedMs: Long = 0L,
  val selectedViewMode: NewsViewMode = NewsViewMode.ALL,
  val selectedTickerFilter: String? = null, // null = All
  val highImpactOnly: Boolean = false,
)

data class FearGreedEntry(
  val value: Int,
  val classification: String,
  val timestampSec: Long,
)

data class FearGreedState(
  val current: FearGreedEntry? = null,
  val yesterday: FearGreedEntry? = null,
  val lastWeek: FearGreedEntry? = null,
  val lastMonth: FearGreedEntry? = null,
  val sourceName: String = "",
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
)

data class IndexPoint(
  val timestampSec: Long,
  val value: Double,
)

data class AltcoinPerformance(
  val symbol: String,
  val return90dPct: Double,
  val beatsBtc: Boolean,
)

data class AltcoinSeasonState(
  val index: Int? = null,
  val outperformingCount: Int = 0,
  val totalAlts: Int = 0,
  val btcReturn90dPct: Double = 0.0,
  val history: List<IndexPoint> = emptyList(),
  val topOutperformers: List<AltcoinPerformance> = emptyList(),
  val bottomPerformers: List<AltcoinPerformance> = emptyList(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
)

data class BtcDominanceState(
  val btcDominancePct: Double? = null,
  val ethDominancePct: Double? = null,
  val othersPct: Double? = null,
  val totalMarketCapUsd: Double? = null,
  val marketCapChange24hPct: Double? = null,
  val sourceName: String = "",
  val history: List<IndexPoint> = emptyList(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
)

data class PeakSignalItem(
  val id: String,
  val name: String,
  val formulaHint: String,
  val currentDisplay: String,
  val targetDisplay: String,
  val progress: Float, // 0f..1f toward triggering peak signal
  val isTriggered: Boolean,
  val isAvailable: Boolean = true,
)

data class BullMarketPeakState(
  val signals: List<PeakSignalItem> = emptyList(),
  val btcSpotPrice: Double? = null,
  val sma111: Double? = null,
  val sma350x2: Double? = null,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val triggeredCount: Int
    get() = signals.count { it.isAvailable && it.isTriggered }

  val evaluatedCount: Int
    get() = signals.count { it.isAvailable }

  val averageHeatPct: Int
    get() {
      val avail = signals.filter { it.isAvailable }
      if (avail.isEmpty()) return 0
      return kotlin.math.round(avail.map { it.progress }.average() * 100.0).toInt().coerceIn(0, 100)
    }

  val hasData: Boolean
    get() = signals.any { it.isAvailable }
}

data class LiquidationBucket(
  val timestampMs: Long,
  val label: String,
  val longUsd: Double,
  val shortUsd: Double,
)

data class CoinLiquidation(
  val coin: String,
  val longUsd: Double,
  val shortUsd: Double,
  val totalUsd: Double,
)

data class LiquidationState(
  val totalUsd: Double? = null,
  val longUsd: Double = 0.0,
  val shortUsd: Double = 0.0,
  val buckets: List<LiquidationBucket> = emptyList(),
  val topCoins: List<CoinLiquidation> = emptyList(),
  val windowLabel: String = "24H",
  val sourceName: String = "",
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasData: Boolean
    get() = totalUsd != null && totalUsd > 0.0

  val longSharePct: Double
    get() {
      val sum = longUsd + shortUsd
      return if (sum > 0.0) (longUsd / sum) * 100.0 else 50.0
    }

  val shortSharePct: Double
    get() {
      val sum = longUsd + shortUsd
      return if (sum > 0.0) (shortUsd / sum) * 100.0 else 50.0
    }
}

enum class StocksSubTab {
  CHART,
  DAILY_VOLUME,
}

data class DailyVolumeBar(
  val timestampSec: Long,
  val volume: Long,
  val open: Double,
  val close: Double,
  val isUpDay: Boolean,
) {
  val changePct: Double
    get() = if (open > 0.0) ((close - open) / open) * 100.0 else 0.0
}

data class DailyVolumeState(
  val symbol: String = "",
  val bars: List<DailyVolumeBar> = emptyList(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasData: Boolean
    get() = bars.isNotEmpty()
}

data class QuarterlyDividend(
  val quarterKey: Int, // year * 10 + quarter (1..4)
  val label: String, // e.g. "Q4 '26"
  val amountPerShare: Double,
  val payoutDateSec: Long,
  val payoutCount: Int,
)

data class StockDividendsState(
  val symbol: String = "",
  val quarters: List<QuarterlyDividend> = emptyList(),
  val currency: String = "USD",
  val isLoading: Boolean = false,
  val hasLoaded: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasDividends: Boolean
    get() = quarters.isNotEmpty()

  val total4QPerShare: Double
    get() = quarters.sumOf { it.amountPerShare }

  val avgPerQuarterPerShare: Double
    get() = if (quarters.isNotEmpty()) total4QPerShare / quarters.size.toDouble() else 0.0
}

data class IvHistoryPoint(
  val timestampSec: Long,
  val hv30Pct: Double,
)

data class IvRankState(
  val symbol: String = "",
  val hv30Series: List<IvHistoryPoint> = emptyList(),
  val currentHv30Pct: Double? = null,
  val low52wPct: Double? = null,
  val high52wPct: Double? = null,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasData: Boolean
    get() = hv30Series.size >= 10 && low52wPct != null && high52wPct != null
}

enum class OptionChartRange(
  val label: String,
  val yahooRange: String,
  val yahooInterval: String,
  val isIntraday: Boolean,
) {
  DAY_1("1D", "1d", "5m", true),
  DAY_5("5D", "5d", "15m", true),
  MONTH_1("1M", "1mo", "1h", false),
  MONTH_3("3M", "3mo", "1d", false),
}

data class OptionPriceBar(
  val timestampSec: Long,
  val open: Double,
  val high: Double,
  val low: Double,
  val close: Double,
  val volume: Long,
)

data class OptionContractChartState(
  val contractSymbol: String = "",
  val range: OptionChartRange = OptionChartRange.DAY_1,
  val bars: List<OptionPriceBar> = emptyList(),
  val previousClose: Double? = null,
  val isLoading: Boolean = false,
  val hasLoaded: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasBars: Boolean
    get() = bars.isNotEmpty()
}

data class StockLongShortState(
  val symbol: String = "",
  val sharesShort: Long? = null,
  val sharesShortPriorMonth: Long? = null,
  val shortRatioDaysToCover: Double? = null,
  val shortPercentOfFloat: Double? = null, // 0..100
  val floatShares: Long? = null,
  val sharesOutstanding: Long? = null,
  val heldPercentInstitutions: Double? = null, // 0..100
  val heldPercentInsiders: Double? = null, // 0..100
  val dateShortInterestSec: Long? = null,
  val callOpenInterest: Long = 0L,
  val putOpenInterest: Long = 0L,
  val callVolume: Long = 0L,
  val putVolume: Long = 0L,
  val optionsExpirySec: Long? = null,
  val isLoading: Boolean = false,
  val hasLoaded: Boolean = false,
  val errorMessage: String? = null,
  val lastUpdatedMs: Long = 0L,
) {
  val hasShareShortData: Boolean
    get() = (sharesShort != null && sharesShort > 0L) || (shortPercentOfFloat != null && shortPercentOfFloat > 0.0)

  val hasOptionsOi: Boolean
    get() = callOpenInterest > 0L || putOpenInterest > 0L

  val hasOptionsVolume: Boolean
    get() = callVolume > 0L || putVolume > 0L

  val hasAnyData: Boolean
    get() = hasShareShortData || hasOptionsOi || hasOptionsVolume

  val callOiSharePct: Double
    get() {
      val total = callOpenInterest + putOpenInterest
      return if (total > 0L) (callOpenInterest.toDouble() / total.toDouble()) * 100.0 else 50.0
    }

  val putOiSharePct: Double
    get() = 100.0 - callOiSharePct

  val callVolSharePct: Double
    get() {
      val total = callVolume + putVolume
      return if (total > 0L) (callVolume.toDouble() / total.toDouble()) * 100.0 else 50.0
    }

  val putVolSharePct: Double
    get() = 100.0 - callVolSharePct

  val shortFloatPctSafe: Double?
    get() = shortPercentOfFloat?.coerceIn(0.0, 100.0)

  val shortChangeMoMPct: Double?
    get() {
      val curr = sharesShort ?: return null
      val prev = sharesShortPriorMonth?.takeIf { it > 0L } ?: return null
      return ((curr - prev).toDouble() / prev.toDouble()) * 100.0
    }
}

enum class StockAiStance(val label: String) {
  BULLISH("BULLISH"),
  BEARISH("BEARISH"),
  CAUTIOUS("CAUTIOUS"),
  NEUTRAL("NEUTRAL");

  companion object {
    fun fromRaw(raw: String?): StockAiStance = when (raw?.trim()?.uppercase()) {
      "BULLISH" -> BULLISH
      "BEARISH" -> BEARISH
      "CAUTIOUS" -> CAUTIOUS
      else -> NEUTRAL
    }
  }
}

data class StockAiInsight(
  val stance: StockAiStance,
  val confidenceScore: Int, // 0..100
  val headline: String,
  val summary: String,
  val technicalBreakdown: String,
  val positioningAndFlow: String,
  val supportLevels: List<String>,
  val resistanceLevels: List<String>,
  val bullCase: List<String>,
  val bearCase: List<String>,
  val watchNext: List<String>,
)

data class StockAiScanState(
  val symbol: String = "",
  val insight: StockAiInsight? = null,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val modelUsed: String = "",
  val generatedAtMs: Long = 0L,
) {
  val hasInsight: Boolean
    get() = insight != null
}

data class PriceScenario(
  val label: String, // BULL, BASE, BEAR
  val targetPrice: Double,
  val movePercent: Double,
  val probabilityPct: Int,
  val rationale: String,
)

data class AssetPricePrediction(
  val predictionDateLabel: String,
  val spotPriceAtScan: Double,
  val predictedClosePrice: Double,
  val predictedChangePct: Double,
  val expectedRangeLow: Double,
  val expectedRangeHigh: Double,
  val directionBias: StockAiStance,
  val confidenceScore: Int, // 0..100
  val summary: String,
  val keyDrivers: List<String>,
  val scenarios: List<PriceScenario>,
  val invalidationLevel: String,
)

data class PricePredictionState(
  val symbol: String = "",
  val prediction: AssetPricePrediction? = null,
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val modelUsed: String = "",
  val generatedAtMs: Long = 0L,
) {
  val hasPrediction: Boolean
    get() = prediction != null
}





