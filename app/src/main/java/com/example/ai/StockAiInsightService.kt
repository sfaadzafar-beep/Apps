package com.example.ai

import android.util.Log
import com.example.model.AltcoinSeasonState
import com.example.model.BtcDominanceState
import com.example.model.BullMarketPeakState
import com.example.model.ChartRange
import com.example.model.DailyVolumeState
import com.example.model.FearGreedState
import com.example.model.IvRankState
import com.example.model.LiquidationState
import com.example.model.NewsArticle
import com.example.model.OptionsChainState
import com.example.model.SignalConfig
import com.example.model.StockAiInsight
import com.example.model.StockAiStance
import com.example.model.StockDividendsState
import com.example.model.StockLongShortState
import com.example.model.TickerSnapshot
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val TAG = "StockAiInsightService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

data class StockAiScanResult(
  val insight: StockAiInsight,
  val modelUsed: String,
)

class StockAiInsightService {

  private val insightSchema = Schema.obj(
    properties = mapOf(
      "stance" to Schema.enumeration(
        values = listOf("BULLISH", "BEARISH", "CAUTIOUS", "NEUTRAL"),
        description = "Overall short-to-medium term bias grounded strictly in the provided data",
      ),
      "confidenceScore" to Schema.integer(
        description = "Integer 0-100 reflecting signal alignment and data completeness",
      ),
      "headline" to Schema.string(
        description = "Crisp 6-12 word executive verdict for the stock",
      ),
      "summary" to Schema.string(
        description = "2-3 sentence executive synthesis connecting price action, technicals, sentiment, and flow",
      ),
      "technicalBreakdown" to Schema.string(
        description = "3-4 sentences covering EMA alignment, VWAP, RSI, MACD momentum, ORB/trendlines, and recent triggered signals",
      ),
      "positioningAndFlow" to Schema.string(
        description = "2-3 sentences interpreting short interest, days to cover, options Call/Put bias, volume vs average, and volatility if available",
      ),
      "supportLevels" to Schema.array(
        items = Schema.string(),
        description = "2-3 key downside price levels formatted with dollar sign (e.g. $582.10 (15m ORL))",
      ),
      "resistanceLevels" to Schema.array(
        items = Schema.string(),
        description = "2-3 key upside price levels formatted with dollar sign (e.g. $591.40 (Day High))",
      ),
      "bullCase" to Schema.array(
        items = Schema.string(),
        description = "2-3 concise, data-backed bullish factors citing exact metrics",
      ),
      "bearCase" to Schema.array(
        items = Schema.string(),
        description = "2-3 concise, data-backed bearish risks or headwinds citing exact metrics",
      ),
      "watchNext" to Schema.array(
        items = Schema.string(),
        description = "2-3 concrete informational levels or conditions traders should monitor next",
      ),
    ),
  )

  private val sharedSystemInstruction = content {
    text(
      "You are an institutional equity market analyst powering PulseDesk. " +
        "Analyze ONLY the live market metrics supplied in the user prompt. " +
        "Never invent prices, ratios, news, earnings dates, or analyst ratings that were not provided; " +
        "if a metric is missing or unavailable, explicitly say so briefly. " +
        "Be precise, concise, balanced, and cite exact numbers from the snapshot. " +
        "Frame everything as objective market research — never give direct buy/sell financial advice."
    )
  }

  private fun buildConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = insightSchema
    maxOutputTokens = 4096
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL_NAME,
      generationConfig = buildConfig(ThinkingLevel.LOW),
      systemInstruction = sharedSystemInstruction,
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL_NAME,
      generationConfig = buildConfig(ThinkingLevel.MINIMAL),
      systemInstruction = sharedSystemInstruction,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase(Locale.US)
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
    }
    return false
  }

  private suspend fun runStreamingWithFallback(prompt: String): Pair<String, String> {
    try {
      val json = withTimeout(PRIMARY_TIMEOUT_MS) {
        val buffer = StringBuilder()
        primaryModel.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            buffer.append(delta)
          }
        }
        buffer.toString()
      }
      return json to PRIMARY_MODEL_NAME
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME hit transient error; falling back", e)
    }

    val fallbackJson = withTimeout(FALLBACK_TIMEOUT_MS) {
      val buffer = StringBuilder()
      fallbackModel.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          buffer.append(delta)
        }
      }
      buffer.toString()
    }
    return fallbackJson to FALLBACK_MODEL_NAME
  }

  suspend fun analyzeStock(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    dailyVolume: DailyVolumeState,
    longShort: StockLongShortState,
    dividends: StockDividendsState,
    stockFearGreed: FearGreedState,
    optionsChain: OptionsChainState,
    ivRank: IvRankState,
    relatedArticles: List<NewsArticle>,
  ): StockAiScanResult {
    val prompt = buildStockPrompt(
      snapshot = snapshot,
      selectedRange = selectedRange,
      signalConfig = signalConfig,
      dailyVolume = dailyVolume,
      longShort = longShort,
      dividends = dividends,
      stockFearGreed = stockFearGreed,
      optionsChain = optionsChain,
      ivRank = ivRank,
      relatedArticles = relatedArticles,
    )

    val (rawJson, modelUsed) = runStreamingWithFallback(prompt)
    if (rawJson.isBlank()) {
      throw IllegalStateException("Gemini returned an empty response. Please try scanning again.")
    }

    val insight = parseInsightJson(rawJson)
    return StockAiScanResult(insight = insight, modelUsed = modelUsed)
  }

  suspend fun analyzeCrypto(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    cryptoFearGreed: FearGreedState,
    altcoinSeason: AltcoinSeasonState,
    btcDominance: BtcDominanceState,
    bullMarketPeak: BullMarketPeakState,
    liquidations: LiquidationState,
    relatedArticles: List<NewsArticle>,
  ): StockAiScanResult {
    val prompt = buildCryptoPrompt(
      snapshot = snapshot,
      selectedRange = selectedRange,
      signalConfig = signalConfig,
      cryptoFearGreed = cryptoFearGreed,
      altcoinSeason = altcoinSeason,
      btcDominance = btcDominance,
      bullMarketPeak = bullMarketPeak,
      liquidations = liquidations,
      relatedArticles = relatedArticles,
    )

    val (rawJson, modelUsed) = runStreamingWithFallback(prompt)
    if (rawJson.isBlank()) {
      throw IllegalStateException("Gemini returned an empty response. Please try scanning again.")
    }

    val insight = parseInsightJson(rawJson)
    return StockAiScanResult(insight = insight, modelUsed = modelUsed)
  }

  private fun parseInsightJson(rawJson: String): StockAiInsight {
    val json = JSONObject(rawJson)
    return StockAiInsight(
      stance = StockAiStance.fromRaw(json.optString("stance")),
      confidenceScore = json.optInt("confidenceScore", 50).coerceIn(0, 100),
      headline = json.optString("headline").trim().ifBlank { "Market Briefing Ready" },
      summary = json.optString("summary").trim(),
      technicalBreakdown = json.optString("technicalBreakdown").trim(),
      positioningAndFlow = json.optString("positioningAndFlow").trim(),
      supportLevels = json.optJSONArray("supportLevels").toCleanStringList(max = 4),
      resistanceLevels = json.optJSONArray("resistanceLevels").toCleanStringList(max = 4),
      bullCase = json.optJSONArray("bullCase").toCleanStringList(max = 4),
      bearCase = json.optJSONArray("bearCase").toCleanStringList(max = 4),
      watchNext = json.optJSONArray("watchNext").toCleanStringList(max = 4),
    )
  }

  private fun JSONArray?.toCleanStringList(max: Int): List<String> {
    if (this == null) return emptyList()
    val out = mutableListOf<String>()
    for (i in 0 until length()) {
      val item = optString(i).trim()
      if (item.isNotEmpty()) out.add(item)
      if (out.size >= max) break
    }
    return out
  }

  private fun buildStockPrompt(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    dailyVolume: DailyVolumeState,
    longShort: StockLongShortState,
    dividends: StockDividendsState,
    stockFearGreed: FearGreedState,
    optionsChain: OptionsChainState,
    ivRank: IvRankState,
    relatedArticles: List<NewsArticle>,
  ): String = buildString {
    val ticker = snapshot.watched.displayTicker
    appendLine("Perform a comprehensive research scan of $ticker (${snapshot.displayName}).")
    appendLine("Timeframe active: ${selectedRange.chipLabel} (${selectedRange.queryRange} / ${selectedRange.queryInterval} bars).")
    appendLine()

    appendLine("=== LIVE QUOTE ===")
    if (snapshot.hasData) {
      appendLine("Exchange: ${snapshot.exchangeName} | Market State: ${snapshot.marketState.ifBlank { "UNKNOWN" }}")
      appendLine("Last Price: ${Formatters.price(snapshot.lastPrice)} (${Formatters.signedChange(snapshot.change)} / ${Formatters.signedPercent(snapshot.changePercent)})")
      appendLine("Open: ${Formatters.price(snapshot.openPrice)} | Prev Close: ${Formatters.price(snapshot.previousClose)}")
      appendLine("Day Low: ${Formatters.price(snapshot.dayLow)} | Day High: ${Formatters.price(snapshot.dayHigh)}")
      appendLine("Session Volume: ${Formatters.compactVolume(snapshot.volume)}")
    } else {
      appendLine("Quote feed currently unavailable.")
    }
    appendLine()

    appendLine("=== TECHNICAL INDICATORS & TREND ===")
    appendLine("Active Signal: ${snapshot.activeSignal.action.name} (strength ${snapshot.activeSignal.strength}/3) — ${snapshot.activeSignal.headline}: ${snapshot.activeSignal.detail}")
    appendLine("Trend Confirmation: ${snapshot.trendConfirmation.direction.label} (${snapshot.trendConfirmation.overallLabel}, fullyConfirmed=${snapshot.trendConfirmation.isFullyConfirmed})")
    snapshot.currentEmaFast?.let { appendLine("EMA(${signalConfig.fastEmaPeriod}): ${Formatters.price(it)}") }
    snapshot.currentEmaSlow?.let { appendLine("EMA(${signalConfig.slowEmaPeriod}): ${Formatters.price(it)}") }
    snapshot.trendConfirmation.trendEmaValue?.let {
      val dist = snapshot.trendConfirmation.distanceFromTrendPct?.let { d -> " (${String.format(Locale.US, "%+.2f", d)}% vs price)" }.orEmpty()
      appendLine("Trend EMA(${signalConfig.trendEmaPeriod}): ${Formatters.price(it)}$dist | Slope rising: ${snapshot.trendConfirmation.isSlopeRising}")
    }
    snapshot.currentVwap?.let { appendLine("VWAP: ${Formatters.price(it)}") }
    snapshot.currentRsi?.let { appendLine("RSI(${signalConfig.rsiPeriod}): ${String.format(Locale.US, "%.1f", it)} (OS=${signalConfig.rsiOversold.toInt()}, OB=${signalConfig.rsiOverbought.toInt()})") }
    snapshot.trendConfirmation.macdLine?.let { m ->
      val sig = snapshot.trendConfirmation.macdSignal?.let { String.format(Locale.US, "%.3f", it) } ?: "--"
      val hist = snapshot.trendConfirmation.macdHist?.let { String.format(Locale.US, "%.3f", it) } ?: "--"
      appendLine("MACD: line=${String.format(Locale.US, "%.3f", m)}, signal=$sig, hist=$hist, bullish=${snapshot.trendConfirmation.momentumBullish}, rising=${snapshot.trendConfirmation.momentumRising}")
    }
    snapshot.trendConfirmation.relativeVolume?.let {
      appendLine("Relative Volume (RVOL): ${String.format(Locale.US, "%.2f", it)}x (confirm threshold ${signalConfig.volumeConfirmMult}x)")
    }
    snapshot.openingRange15m?.let { orb ->
      appendLine("15m Opening Range: Low=${Formatters.price(orb.low)}, Mid=${Formatters.price(orb.mid)}, High=${Formatters.price(orb.high)} (complete=${orb.isComplete})")
    }
    if (snapshot.signals.isNotEmpty()) {
      appendLine("Most recent triggered signals (up to 6):")
      snapshot.signals.sortedByDescending { it.timestampSec }.take(6).forEach { sig ->
        appendLine("  - ${sig.action.name} @ ${Formatters.price(sig.price)} via ${sig.indicator} (${sig.reason}, strength ${sig.strength}/3, trendAligned=${sig.trendAligned})")
      }
    }
    if (snapshot.candles.size >= 5) {
      val tail = snapshot.candles.takeLast(20)
      val windowHigh = tail.maxOf { it.high }
      val windowLow = tail.minOf { it.low }
      val firstClose = tail.first().close
      val lastClose = tail.last().close
      val driftPct = if (firstClose > 0.0) ((lastClose - firstClose) / firstClose) * 100.0 else 0.0
      appendLine("Recent ${tail.size}-bar window: Low=${Formatters.price(windowLow)}, High=${Formatters.price(windowHigh)}, Drift=${String.format(Locale.US, "%+.2f", driftPct)}%")
    }
    appendLine()

    appendLine("=== DAILY VOLUME VS AVERAGE ===")
    if (dailyVolume.hasData) {
      val latest = dailyVolume.bars.last()
      val avgVol = dailyVolume.bars.map { it.volume }.average()
      val ratio = if (avgVol > 0.0) latest.volume / avgVol else 1.0
      appendLine("Latest Daily Bar Volume: ${Formatters.compactVolume(latest.volume)} (${String.format(Locale.US, "%+.2f", latest.changePct)}% day)")
      appendLine("${dailyVolume.bars.size}-day Average Volume: ${Formatters.compactVolume(avgVol.toLong())} | Ratio: ${String.format(Locale.US, "%.2f", ratio)}x average")
    } else {
      appendLine("Daily volume history not yet loaded.")
    }
    appendLine()

    appendLine("=== LONG VS SHORT POSITIONING & OPTIONS FLOW ===")
    if (longShort.hasShareShortData) {
      longShort.sharesShort?.let { appendLine("Shares Short: ${Formatters.compactVolume(it)}") }
      longShort.shortFloatPctSafe?.let { appendLine("Short % of Float: ${String.format(Locale.US, "%.2f", it)}%") }
      longShort.shortRatioDaysToCover?.let { appendLine("Days to Cover: ${String.format(Locale.US, "%.2f", it)}") }
      longShort.shortChangeMoMPct?.let { appendLine("Short Interest MoM Change: ${String.format(Locale.US, "%+.1f", it)}%") }
      longShort.heldPercentInstitutions?.let { appendLine("Institutional Ownership: ${String.format(Locale.US, "%.1f", it)}%") }
      longShort.heldPercentInsiders?.let { appendLine("Insider Ownership: ${String.format(Locale.US, "%.1f", it)}%") }
    } else {
      appendLine("Share short interest: not reported (common for ETFs or not yet loaded).")
    }
    if (longShort.hasOptionsOi) {
      val pcrOi = if (longShort.callOpenInterest > 0L) longShort.putOpenInterest.toDouble() / longShort.callOpenInterest.toDouble() else 0.0
      appendLine("Options OI: Calls=${Formatters.compactVolume(longShort.callOpenInterest)} (${String.format(Locale.US, "%.1f", longShort.callOiSharePct)}%) vs Puts=${Formatters.compactVolume(longShort.putOpenInterest)} (${String.format(Locale.US, "%.1f", longShort.putOiSharePct)}%) | PCR=${String.format(Locale.US, "%.2f", pcrOi)}")
    }
    if (longShort.hasOptionsVolume) {
      val pcrVol = if (longShort.callVolume > 0L) longShort.putVolume.toDouble() / longShort.callVolume.toDouble() else 0.0
      appendLine("Options Volume: Calls=${Formatters.compactVolume(longShort.callVolume)} vs Puts=${Formatters.compactVolume(longShort.putVolume)} | Vol PCR=${String.format(Locale.US, "%.2f", pcrVol)}")
    }
    if (optionsChain.topOfBook.hasBidAsk) {
      val bid = optionsChain.topOfBook.bid?.let { Formatters.price(it) } ?: "--"
      val ask = optionsChain.topOfBook.ask?.let { Formatters.price(it) } ?: "--"
      appendLine("Top-of-Book: Bid=$bid / Ask=$ask")
    }
    if (ivRank.hasData) {
      val cur = ivRank.currentHv30Pct ?: 0.0
      val lo = ivRank.low52wPct ?: 0.0
      val hi = ivRank.high52wPct ?: 0.0
      val rank = if (hi > lo) ((cur - lo) / (hi - lo)) * 100.0 else 50.0
      appendLine("30D Realized Volatility (HV30 proxy): ${String.format(Locale.US, "%.1f", cur)}% | 52w Range: ${String.format(Locale.US, "%.1f", lo)}%–${String.format(Locale.US, "%.1f", hi)}% | HV Rank: ${String.format(Locale.US, "%.0f", rank.coerceIn(0.0, 100.0))}")
    }
    appendLine()

    appendLine("=== MARKET SENTIMENT & DIVIDENDS ===")
    stockFearGreed.current?.let { fg ->
      appendLine("US Stock Fear & Greed Index: ${fg.value}/100 (${fg.classification})")
    } ?: appendLine("US Stock Fear & Greed Index: unavailable.")
    if (dividends.hasDividends) {
      appendLine("Trailing 4Q Dividends: ${Formatters.price(dividends.total4QPerShare)}/share across ${dividends.quarters.size} quarters (avg ${Formatters.price(dividends.avgPerQuarterPerShare)}/quarter)")
    }
    appendLine()

    if (relatedArticles.isNotEmpty()) {
      appendLine("=== RECENT HEADLINES FOR $ticker ===")
      relatedArticles.take(5).forEach { art ->
        appendLine("  - [${art.impactTag.label}] ${art.title} (${art.publisher})")
      }
    }
  }

  private fun buildCryptoPrompt(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    cryptoFearGreed: FearGreedState,
    altcoinSeason: AltcoinSeasonState,
    btcDominance: BtcDominanceState,
    bullMarketPeak: BullMarketPeakState,
    liquidations: LiquidationState,
    relatedArticles: List<NewsArticle>,
  ): String = buildString {
    val coin = snapshot.watched.displayTicker
    appendLine("Perform a comprehensive cryptocurrency market research scan of $coin (${snapshot.displayName}, pair ${snapshot.watched.ticker}).")
    appendLine("Timeframe active: ${selectedRange.chipLabel} (${selectedRange.queryRange} / ${selectedRange.queryInterval} bars). Note: Crypto trades 24/7.")
    appendLine()

    appendLine("=== LIVE SPOT QUOTE ===")
    if (snapshot.hasData) {
      appendLine("Exchange: ${snapshot.exchangeName}")
      appendLine("Last Price: ${Formatters.price(snapshot.lastPrice)} (${Formatters.signedChange(snapshot.change)} / ${Formatters.signedPercent(snapshot.changePercent)})")
      appendLine("Open: ${Formatters.price(snapshot.openPrice)} | Prev Close: ${Formatters.price(snapshot.previousClose)}")
      appendLine("Session Low: ${Formatters.price(snapshot.dayLow)} | Session High: ${Formatters.price(snapshot.dayHigh)}")
      appendLine("Volume: ${Formatters.compactVolume(snapshot.volume)}")
    } else {
      appendLine("Spot quote currently unavailable.")
    }
    appendLine()

    appendLine("=== TECHNICAL INDICATORS & TREND ===")
    appendLine("Active Signal: ${snapshot.activeSignal.action.name} (strength ${snapshot.activeSignal.strength}/3) — ${snapshot.activeSignal.headline}: ${snapshot.activeSignal.detail}")
    appendLine("Trend Confirmation: ${snapshot.trendConfirmation.direction.label} (${snapshot.trendConfirmation.overallLabel}, fullyConfirmed=${snapshot.trendConfirmation.isFullyConfirmed})")
    snapshot.currentEmaFast?.let { appendLine("EMA(${signalConfig.fastEmaPeriod}): ${Formatters.price(it)}") }
    snapshot.currentEmaSlow?.let { appendLine("EMA(${signalConfig.slowEmaPeriod}): ${Formatters.price(it)}") }
    snapshot.trendConfirmation.trendEmaValue?.let {
      val dist = snapshot.trendConfirmation.distanceFromTrendPct?.let { d -> " (${String.format(Locale.US, "%+.2f", d)}% vs price)" }.orEmpty()
      appendLine("Trend EMA(${signalConfig.trendEmaPeriod}): ${Formatters.price(it)}$dist | Slope rising: ${snapshot.trendConfirmation.isSlopeRising}")
    }
    snapshot.currentVwap?.let { appendLine("VWAP: ${Formatters.price(it)}") }
    snapshot.currentRsi?.let { appendLine("RSI(${signalConfig.rsiPeriod}): ${String.format(Locale.US, "%.1f", it)} (OS=${signalConfig.rsiOversold.toInt()}, OB=${signalConfig.rsiOverbought.toInt()})") }
    snapshot.trendConfirmation.macdLine?.let { m ->
      val sig = snapshot.trendConfirmation.macdSignal?.let { String.format(Locale.US, "%.3f", it) } ?: "--"
      val hist = snapshot.trendConfirmation.macdHist?.let { String.format(Locale.US, "%.3f", it) } ?: "--"
      appendLine("MACD: line=${String.format(Locale.US, "%.3f", m)}, signal=$sig, hist=$hist, bullish=${snapshot.trendConfirmation.momentumBullish}, rising=${snapshot.trendConfirmation.momentumRising}")
    }
    snapshot.trendConfirmation.relativeVolume?.let {
      appendLine("Relative Volume (RVOL): ${String.format(Locale.US, "%.2f", it)}x (confirm threshold ${signalConfig.volumeConfirmMult}x)")
    }
    if (snapshot.signals.isNotEmpty()) {
      appendLine("Most recent triggered signals (up to 6):")
      snapshot.signals.sortedByDescending { it.timestampSec }.take(6).forEach { sig ->
        appendLine("  - ${sig.action.name} @ ${Formatters.price(sig.price)} via ${sig.indicator} (${sig.reason}, strength ${sig.strength}/3, trendAligned=${sig.trendAligned})")
      }
    }
    if (snapshot.candles.size >= 5) {
      val tail = snapshot.candles.takeLast(20)
      val windowHigh = tail.maxOf { it.high }
      val windowLow = tail.minOf { it.low }
      val firstClose = tail.first().close
      val lastClose = tail.last().close
      val driftPct = if (firstClose > 0.0) ((lastClose - firstClose) / firstClose) * 100.0 else 0.0
      appendLine("Recent ${tail.size}-bar window: Low=${Formatters.price(windowLow)}, High=${Formatters.price(windowHigh)}, Drift=${String.format(Locale.US, "%+.2f", driftPct)}%")
    }
    appendLine()

    appendLine("=== CRYPTO SENTIMENT & MACRO ===")
    cryptoFearGreed.current?.let { fg ->
      val prev = cryptoFearGreed.yesterday?.let { " | Yesterday: ${it.value} (${it.classification})" }.orEmpty()
      appendLine("Crypto Fear & Greed Index: ${fg.value}/100 (${fg.classification})$prev")
    } ?: appendLine("Crypto Fear & Greed Index: unavailable.")

    altcoinSeason.index?.let { idx ->
      appendLine("Altcoin Season Index: $idx/100 (${altcoinSeason.outperformingCount}/${altcoinSeason.totalAlts} alts beating BTC over 90d; BTC 90d=${String.format(Locale.US, "%+.1f", altcoinSeason.btcReturn90dPct)}%)")
    }
    btcDominance.btcDominancePct?.let { btcd ->
      val ethd = btcDominance.ethDominancePct?.let { " | ETH.D: ${String.format(Locale.US, "%.2f", it)}%" }.orEmpty()
      val mcapChg = btcDominance.marketCapChange24hPct?.let { " | Total MCap 24h: ${String.format(Locale.US, "%+.2f", it)}%" }.orEmpty()
      appendLine("Bitcoin Dominance (BTC.D): ${String.format(Locale.US, "%.2f", btcd)}%$ethd$mcapChg")
    }
    if (bullMarketPeak.hasData) {
      appendLine("Bull Market Peak Checklist: ${bullMarketPeak.triggeredCount}/${bullMarketPeak.evaluatedCount} triggered (Avg Cycle Heat: ${bullMarketPeak.averageHeatPct}%)")
      bullMarketPeak.btcSpotPrice?.let { appendLine("  BTC Spot ref: ${Formatters.price(it)}") }
      bullMarketPeak.signals.filter { it.isAvailable }.sortedByDescending { it.progress }.take(4).forEach { s ->
        appendLine("  - ${s.name}: ${s.currentDisplay} (target ${s.targetDisplay}, triggered=${s.isTriggered})")
      }
    }
    appendLine()

    appendLine("=== LIQUIDATIONS FLOW (${liquidations.windowLabel}) ===")
    if (liquidations.hasData) {
      appendLine("Total Market Liquidations: $${Formatters.compactVolume(liquidations.totalUsd!!.toLong())} (Longs ${String.format(Locale.US, "%.1f", liquidations.longSharePct)}% / Shorts ${String.format(Locale.US, "%.1f", liquidations.shortSharePct)}%)")
      val coinLiq = liquidations.topCoins.firstOrNull { it.coin.equals(coin, ignoreCase = true) }
      if (coinLiq != null) {
        appendLine("$coin Liquidations: Total=$${Formatters.compactVolume(coinLiq.totalUsd.toLong())} (Longs=$${Formatters.compactVolume(coinLiq.longUsd.toLong())}, Shorts=$${Formatters.compactVolume(coinLiq.shortUsd.toLong())})")
      }
    } else {
      appendLine("Liquidation feed not yet loaded.")
    }
    appendLine()

    if (relatedArticles.isNotEmpty()) {
      appendLine("=== RECENT CRYPTO HEADLINES ===")
      relatedArticles.take(5).forEach { art ->
        appendLine("  - [${art.impactTag.label}] ${art.title} (${art.publisher})")
      }
    }
  }
}
