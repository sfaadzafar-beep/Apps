package com.example.ai

import android.util.Log
import com.example.model.AltcoinSeasonState
import com.example.model.AssetPricePrediction
import com.example.model.BtcDominanceState
import com.example.model.BullMarketPeakState
import com.example.model.ChartRange
import com.example.model.DailyVolumeState
import com.example.model.FearGreedState
import com.example.model.IvRankState
import com.example.model.LiquidationState
import com.example.model.NewsArticle
import com.example.model.PriceScenario
import com.example.model.SignalConfig
import com.example.model.StockAiStance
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val TAG = "GeminiPricePredictor"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val PREDICTOR_TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
private val PREDICTOR_NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
private val PREDICTOR_TRANSIENT_PHRASES = listOf(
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

data class PricePredictionResult(
  val prediction: AssetPricePrediction,
  val modelUsed: String,
)

class GeminiPricePredictorService {

  private val scenarioSchema = Schema.obj(
    properties = mapOf(
      "label" to Schema.enumeration(
        values = listOf("BEAR", "BASE", "BULL"),
        description = "Scenario label",
      ),
      "targetPrice" to Schema.double(
        description = "Target price for the current date in USD",
      ),
      "probabilityPct" to Schema.integer(
        description = "Integer probability percentage (the three scenarios should sum to roughly 100)",
      ),
      "rationale" to Schema.string(
        description = "Concise 1-sentence reason grounded in the live indicators",
      ),
    ),
  )

  private val predictionSchema = Schema.obj(
    properties = mapOf(
      "predictedClosePrice" to Schema.double(
        description = "Central expected closing / end-of-day price for the current date in USD",
      ),
      "expectedRangeLow" to Schema.double(
        description = "Realistic lower bound of today's expected price range in USD (<= predictedClosePrice)",
      ),
      "expectedRangeHigh" to Schema.double(
        description = "Realistic upper bound of today's expected price range in USD (>= predictedClosePrice)",
      ),
      "directionBias" to Schema.enumeration(
        values = listOf("BULLISH", "BEARISH", "CAUTIOUS", "NEUTRAL"),
        description = "Current-date directional bias grounded in the supplied data",
      ),
      "confidenceScore" to Schema.integer(
        description = "Integer 0-100 confidence reflecting signal alignment and realized volatility",
      ),
      "summary" to Schema.string(
        description = "Concise 2-sentence explanation of the current-date price projection",
      ),
      "keyDrivers" to Schema.array(
        items = Schema.string(),
        description = "2-3 concise drivers referencing exact provided numbers",
      ),
      "scenarios" to Schema.array(
        items = scenarioSchema,
        description = "Exactly 3 scenarios in order: BEAR, BASE, BULL",
      ),
      "invalidationLevel" to Schema.string(
        description = "Specific price level that would invalidate the base-case projection (e.g. 'Break below $581.20')",
      ),
    ),
  )

  private val sharedSystemInstruction = content {
    text(
      "You are a quantitative market modeling assistant powering PulseDesk. " +
        "Produce a realistic, calibrated CURRENT-DATE price projection using ONLY the supplied live market data " +
        "(spot price, session range, EMAs, VWAP, RSI, MACD, volume, positioning/liquidations, sentiment, and recent bar volatility). " +
        "Keep intraday moves proportionate to recent observed volatility — never output wild unrealistic jumps. " +
        "Ensure expectedRangeLow <= predictedClosePrice <= expectedRangeHigh. " +
        "Ensure BEAR target < BASE target < BULL target, and the 3 scenario probabilities sum to 100. " +
        "Frame everything as probabilistic research modeling, never guaranteed returns or financial advice."
    )
  }

  private fun buildConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = predictionSchema
    maxOutputTokens = 4096
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = PRIMARY_MODEL,
      generationConfig = buildConfig(ThinkingLevel.LOW),
      systemInstruction = sharedSystemInstruction,
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = FALLBACK_MODEL,
      generationConfig = buildConfig(ThinkingLevel.MINIMAL),
      systemInstruction = sharedSystemInstruction,
    )
  }

  private fun isTransientFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase(Locale.US)
      if ("app check" in msg || PREDICTOR_NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
      return PREDICTOR_TRANSIENT_HTTP.containsMatchIn(msg) ||
        PREDICTOR_TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun runStreamingWithFallback(prompt: String): Pair<String, String> {
    try {
      val json = withTimeout(PRIMARY_TIMEOUT_MS) {
        val buffer = StringBuilder()
        primaryModel.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        buffer.toString()
      }
      return json to PRIMARY_MODEL
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary predictor $PRIMARY_MODEL timed out; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientFailure(e)) throw e
      Log.w(TAG, "Primary predictor $PRIMARY_MODEL hit transient error; falling back", e)
    }

    val fallbackJson = withTimeout(FALLBACK_TIMEOUT_MS) {
      val buffer = StringBuilder()
      fallbackModel.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) buffer.append(delta)
      }
      buffer.toString()
    }
    return fallbackJson to FALLBACK_MODEL
  }

  suspend fun predictStockPrice(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    dailyVolume: DailyVolumeState,
    longShort: StockLongShortState,
    stockFearGreed: FearGreedState,
    ivRank: IvRankState,
    relatedArticles: List<NewsArticle>,
  ): PricePredictionResult {
    val dateLabel = currentDateLabel()
    val prompt = buildString {
      appendLine("Forecast the price target and expected range for ${snapshot.watched.displayTicker} (${snapshot.displayName}) for TODAY: $dateLabel.")
      appendCommonSnapshotSection(snapshot, selectedRange, signalConfig, isCrypto = false)
      appendLine("=== STOCK CONTEXT ===")
      if (dailyVolume.hasData) {
        val latest = dailyVolume.bars.last()
        val avgVol = dailyVolume.bars.map { it.volume }.average()
        val ratio = if (avgVol > 0.0) latest.volume / avgVol else 1.0
        appendLine("Daily Volume vs ${dailyVolume.bars.size}d Avg: ${String.format(Locale.US, "%.2f", ratio)}x")
      }
      if (longShort.hasShareShortData) {
        longShort.shortFloatPctSafe?.let { appendLine("Short % Float: ${String.format(Locale.US, "%.2f", it)}%") }
        longShort.shortRatioDaysToCover?.let { appendLine("Days to Cover: ${String.format(Locale.US, "%.2f", it)}") }
      }
      if (longShort.hasOptionsOi && longShort.callOpenInterest > 0L) {
        val pcr = longShort.putOpenInterest.toDouble() / longShort.callOpenInterest.toDouble()
        appendLine("Options OI Put/Call Ratio: ${String.format(Locale.US, "%.2f", pcr)}")
      }
      if (ivRank.hasData) {
        appendLine("30D Realized Vol (HV30): ${String.format(Locale.US, "%.1f", ivRank.currentHv30Pct ?: 0.0)}% (52w ${String.format(Locale.US, "%.1f", ivRank.low52wPct ?: 0.0)}%–${String.format(Locale.US, "%.1f", ivRank.high52wPct ?: 0.0)}%)")
      }
      stockFearGreed.current?.let { appendLine("US Stock Fear & Greed: ${it.value}/100 (${it.classification})") }
      if (relatedArticles.isNotEmpty()) {
        appendLine("Recent headlines:")
        relatedArticles.take(4).forEach { appendLine("  - [${it.impactTag.label}] ${it.title}") }
      }
    }

    val (rawJson, modelUsed) = runStreamingWithFallback(prompt)
    if (rawJson.isBlank()) throw IllegalStateException("Gemini returned an empty prediction.")
    val prediction = parsePrediction(rawJson, snapshot.lastPrice, dateLabel)
    return PricePredictionResult(prediction = prediction, modelUsed = modelUsed)
  }

  suspend fun predictCryptoPrice(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    cryptoFearGreed: FearGreedState,
    altcoinSeason: AltcoinSeasonState,
    btcDominance: BtcDominanceState,
    bullMarketPeak: BullMarketPeakState,
    liquidations: LiquidationState,
    relatedArticles: List<NewsArticle>,
  ): PricePredictionResult {
    val dateLabel = currentDateLabel()
    val coin = snapshot.watched.displayTicker
    val prompt = buildString {
      appendLine("Forecast the end-of-day (24h UTC) price target and expected range for $coin (${snapshot.displayName}) for TODAY: $dateLabel.")
      appendCommonSnapshotSection(snapshot, selectedRange, signalConfig, isCrypto = true)
      appendLine("=== CRYPTO MACRO & FLOW ===")
      cryptoFearGreed.current?.let { appendLine("Crypto Fear & Greed: ${it.value}/100 (${it.classification})") }
      altcoinSeason.index?.let { appendLine("Altcoin Season Index: $it/100") }
      btcDominance.btcDominancePct?.let { appendLine("BTC Dominance: ${String.format(Locale.US, "%.2f", it)}%") }
      if (bullMarketPeak.hasData) {
        appendLine("Bull Market Peak Signals: ${bullMarketPeak.triggeredCount}/${bullMarketPeak.evaluatedCount} triggered (Heat ${bullMarketPeak.averageHeatPct}%)")
      }
      if (liquidations.hasData) {
        appendLine("24h Total Liquidations: $${Formatters.compactVolume(liquidations.totalUsd!!.toLong())} (Longs ${String.format(Locale.US, "%.1f", liquidations.longSharePct)}% / Shorts ${String.format(Locale.US, "%.1f", liquidations.shortSharePct)}%)")
        liquidations.topCoins.firstOrNull { it.coin.equals(coin, ignoreCase = true) }?.let { c ->
          appendLine("$coin Liquidations: $${Formatters.compactVolume(c.totalUsd.toLong())} (Longs $${Formatters.compactVolume(c.longUsd.toLong())} / Shorts $${Formatters.compactVolume(c.shortUsd.toLong())})")
        }
      }
      if (relatedArticles.isNotEmpty()) {
        appendLine("Recent crypto headlines:")
        relatedArticles.take(4).forEach { appendLine("  - [${it.impactTag.label}] ${it.title}") }
      }
    }

    val (rawJson, modelUsed) = runStreamingWithFallback(prompt)
    if (rawJson.isBlank()) throw IllegalStateException("Gemini returned an empty prediction.")
    val prediction = parsePrediction(rawJson, snapshot.lastPrice, dateLabel)
    return PricePredictionResult(prediction = prediction, modelUsed = modelUsed)
  }

  private fun StringBuilder.appendCommonSnapshotSection(
    snapshot: TickerSnapshot,
    selectedRange: ChartRange,
    signalConfig: SignalConfig,
    isCrypto: Boolean,
  ) {
    appendLine("Timeframe active: ${selectedRange.chipLabel} (${if (isCrypto) "24/7 crypto" else "US equity"})")
    appendLine("Current Spot Price: ${Formatters.price(snapshot.lastPrice)} (${snapshot.lastPrice})")
    appendLine("Prev Close: ${snapshot.previousClose} | Open: ${snapshot.openPrice} | Session Low: ${snapshot.dayLow} | Session High: ${snapshot.dayHigh}")
    appendLine("Session Change: ${Formatters.signedChange(snapshot.change)} (${Formatters.signedPercent(snapshot.changePercent)}) | Vol: ${Formatters.compactVolume(snapshot.volume)}")
    if (snapshot.candles.size >= 5) {
      val tail = snapshot.candles.takeLast(20)
      val avgRangePct = tail.mapNotNull { c ->
        if (c.close > 0.0) ((c.high - c.low) / c.close) * 100.0 else null
      }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
      val windowLow = tail.minOf { it.low }
      val windowHigh = tail.maxOf { it.high }
      val driftPct = if (tail.first().close > 0.0) ((tail.last().close - tail.first().close) / tail.first().close) * 100.0 else 0.0
      appendLine("Recent ${tail.size}-bar range: $windowLow to $windowHigh | Avg bar range: ${String.format(Locale.US, "%.2f", avgRangePct)}% | Drift: ${String.format(Locale.US, "%+.2f", driftPct)}%")
    }
    appendLine("Active Signal: ${snapshot.activeSignal.action.name} (${snapshot.activeSignal.strength}/3) — ${snapshot.activeSignal.headline}")
    appendLine("Trend: ${snapshot.trendConfirmation.direction.label} (${snapshot.trendConfirmation.overallLabel})")
    snapshot.currentEmaFast?.let { appendLine("EMA(${signalConfig.fastEmaPeriod}): ${Formatters.price(it)}") }
    snapshot.currentEmaSlow?.let { appendLine("EMA(${signalConfig.slowEmaPeriod}): ${Formatters.price(it)}") }
    snapshot.currentVwap?.let { appendLine("VWAP: ${Formatters.price(it)}") }
    snapshot.currentRsi?.let { appendLine("RSI(${signalConfig.rsiPeriod}): ${String.format(Locale.US, "%.1f", it)}") }
    snapshot.trendConfirmation.macdHist?.let { appendLine("MACD Hist: ${String.format(Locale.US, "%.4f", it)} (rising=${snapshot.trendConfirmation.momentumRising})") }
    snapshot.trendConfirmation.relativeVolume?.let { appendLine("RVOL: ${String.format(Locale.US, "%.2f", it)}x") }
    if (!isCrypto) {
      snapshot.openingRange15m?.let { orb ->
        appendLine("15m ORB: Low=${Formatters.price(orb.low)}, High=${Formatters.price(orb.high)}")
      }
    }
    appendLine()
  }

  private fun parsePrediction(
    rawJson: String,
    spotPrice: Double,
    dateLabel: String,
  ): AssetPricePrediction {
    val json = JSONObject(rawJson)
    val safeSpot = spotPrice.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
    val rawClose = json.optDouble("predictedClosePrice", safeSpot).takeIf { it.isFinite() && it > 0.0 } ?: safeSpot
    val rawLow = json.optDouble("expectedRangeLow", rawClose * 0.99).takeIf { it.isFinite() && it > 0.0 } ?: (rawClose * 0.99)
    val rawHigh = json.optDouble("expectedRangeHigh", rawClose * 1.01).takeIf { it.isFinite() && it > 0.0 } ?: (rawClose * 1.01)

    val rangeLow = minOf(rawLow, rawClose, rawHigh)
    val rangeHigh = maxOf(rawHigh, rawClose, rawLow)
    val predictedChangePct = ((rawClose - safeSpot) / safeSpot) * 100.0

    val scenariosArr = json.optJSONArray("scenarios")
    val scenarios = buildList {
      if (scenariosArr != null) {
        for (i in 0 until scenariosArr.length()) {
          val obj = scenariosArr.optJSONObject(i) ?: continue
          val target = obj.optDouble("targetPrice", rawClose).takeIf { it.isFinite() && it > 0.0 } ?: rawClose
          val movePct = ((target - safeSpot) / safeSpot) * 100.0
          val prob = obj.optInt("probabilityPct", 33).coerceIn(0, 100)
          add(
            PriceScenario(
              label = obj.optString("label").trim().uppercase(Locale.US).ifBlank { "BASE" },
              targetPrice = target,
              movePercent = movePct,
              probabilityPct = prob,
              rationale = obj.optString("rationale").trim(),
            )
          )
        }
      }
    }.sortedBy {
      when (it.label) {
        "BEAR" -> 0
        "BASE" -> 1
        "BULL" -> 2
        else -> 3
      }
    }

    val normalizedScenarios = if (scenarios.isNotEmpty() && scenarios.sumOf { it.probabilityPct } == 0) {
      scenarios.map { it.copy(probabilityPct = 33) }
    } else {
      scenarios
    }

    val driversArr: JSONArray? = json.optJSONArray("keyDrivers")
    val drivers = buildList {
      if (driversArr != null) {
        for (i in 0 until driversArr.length()) {
          val d = driversArr.optString(i).trim()
          if (d.isNotEmpty()) add(d)
          if (size >= 4) break
        }
      }
    }

    val bias = StockAiStance.fromRaw(json.optString("directionBias")).let { parsed ->
      if (parsed == StockAiStance.NEUTRAL && abs(predictedChangePct) >= 0.05) parsed else parsed
    }

    return AssetPricePrediction(
      predictionDateLabel = dateLabel,
      spotPriceAtScan = safeSpot,
      predictedClosePrice = rawClose,
      predictedChangePct = predictedChangePct,
      expectedRangeLow = rangeLow,
      expectedRangeHigh = rangeHigh,
      directionBias = bias,
      confidenceScore = json.optInt("confidenceScore", 55).coerceIn(0, 100),
      summary = json.optString("summary").trim(),
      keyDrivers = drivers,
      scenarios = normalizedScenarios,
      invalidationLevel = json.optString("invalidationLevel").trim(),
    )
  }

  private fun currentDateLabel(): String =
    SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
}
