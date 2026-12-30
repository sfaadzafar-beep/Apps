package com.example.domain

import com.example.model.ActiveSignalSummary
import com.example.model.CandlePoint
import com.example.model.OpeningRange15m
import com.example.model.SignalAction
import com.example.model.SignalConfig
import com.example.model.TradeSignal
import com.example.model.TrendConfirmationSummary
import com.example.model.TrendDirection
import com.example.model.TrendlineKind
import com.example.model.TrendlineSegment
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class SignalAnalysisResult(
  val enrichedCandles: List<CandlePoint>,
  val signals: List<TradeSignal>,
  val activeSignal: ActiveSignalSummary,
  val openingRange15m: OpeningRange15m?,
  val trendlineSegments: List<TrendlineSegment> = emptyList(),
  val trendConfirmation: TrendConfirmationSummary = TrendConfirmationSummary(),
  val currentRsi: Double?,
  val currentEmaFast: Double?,
  val currentEmaSlow: Double?,
  val currentVwap: Double?,
)

object TechnicalSignalEngine {

  private val nyTimeZone: TimeZone = TimeZone.getTimeZone("America/New_York")
  private const val MARKET_OPEN_MINUTE = 9 * 60 + 30   // 09:30 ET
  private const val OR_END_MINUTE = 9 * 60 + 45        // 09:45 ET

  fun analyze(
    symbol: String,
    rawCandles: List<CandlePoint>,
    config: SignalConfig = SignalConfig(),
  ): SignalAnalysisResult {
    if (rawCandles.isEmpty()) {
      return SignalAnalysisResult(
        enrichedCandles = emptyList(),
        signals = emptyList(),
        activeSignal = ActiveSignalSummary(
          action = SignalAction.HOLD,
          strength = 1,
          headline = "No chart data",
          detail = "Waiting for exchange bars",
          updatedAtSec = 0L,
        ),
        openingRange15m = null,
        currentRsi = null,
        currentEmaFast = null,
        currentEmaSlow = null,
        currentVwap = null,
      )
    }

    val closes = rawCandles.map { it.close }
    val emaFastSeries = computeEma(closes, config.fastEmaPeriod)
    val emaSlowSeries = computeEma(closes, config.slowEmaPeriod)
    val trendEmaSeries = computeEma(closes, config.trendEmaPeriod.coerceIn(10, 200))
    val rsiSeries = computeRsi(closes, config.rsiPeriod)
    val vwapSeries = computeVwap(rawCandles)
    val (macdLineSeries, macdSignalSeries, macdHistSeries) = computeMacd(closes)
    val relVolSeries = computeRelativeVolume(rawCandles, period = 20)

    val enriched = rawCandles.mapIndexed { idx, c ->
      c.copy(
        emaFast = emaFastSeries[idx],
        emaSlow = emaSlowSeries[idx],
        trendEma = trendEmaSeries[idx],
        vwap = vwapSeries[idx],
        rsi = rsiSeries[idx],
        macdLine = macdLineSeries[idx],
        macdSignal = macdSignalSeries[idx],
        macdHist = macdHistSeries[idx],
        relativeVolume = relVolSeries[idx],
      )
    }

    val openingRange = computeOpeningRange15m(enriched)

    val avgVolume = rawCandles
      .map { it.volume }
      .filter { it > 0L }
      .average()
      .takeIf { !it.isNaN() && it > 0.0 } ?: 0.0

    val signals = mutableListOf<TradeSignal>()
    var lastSignalIndex = -10
    val minGapBars = if (rawCandles.size > 120) 8 else 4
    var orbHighFired = false
    var orbLowFired = false

    for (i in 1 until enriched.size) {
      val prev = enriched[i - 1]
      val curr = enriched[i]

      val pFast = prev.emaFast
      val pSlow = prev.emaSlow
      val cFast = curr.emaFast
      val cSlow = curr.emaSlow
      val pRsi = prev.rsi
      val cRsi = curr.rsi
      val pVwap = prev.vwap
      val cVwap = curr.vwap

      var triggered: TradeSignal? = null

      // 0. 15-Minute Opening Range Breakout / Breakdown (first decisive close after 09:45 ET)
      if (openingRange != null && openingRange.isComplete && i > openingRange.endIndex) {
        if (!orbHighFired && prev.close <= openingRange.high && curr.close > openingRange.high) {
          val aboveVwap = cVwap != null && curr.close >= cVwap
          orbHighFired = true
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_orb_buy",
            symbol = symbol,
            action = SignalAction.BUY,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = if (aboveVwap) 3 else 2,
            indicator = "15m ORB High Break",
            reason = "Broke above ORH ${String.format(Locale.US, "%.2f", openingRange.high)}${if (aboveVwap) " + VWAP" else ""}",
          )
        } else if (!orbLowFired && prev.close >= openingRange.low && curr.close < openingRange.low) {
          val belowVwap = cVwap != null && curr.close <= cVwap
          orbLowFired = true
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_orb_sell",
            symbol = symbol,
            action = SignalAction.SELL,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = if (belowVwap) 3 else 2,
            indicator = "15m ORB Low Break",
            reason = "Broke below ORL ${String.format(Locale.US, "%.2f", openingRange.low)}${if (belowVwap) " - VWAP" else ""}",
          )
        }
      }

      // 1. Primary signal: EMA fast/slow crossover
      if (triggered == null && pFast != null && pSlow != null && cFast != null && cSlow != null) {
        if (pFast <= pSlow && cFast > cSlow && (i - lastSignalIndex) >= minGapBars / 2) {
          val aboveVwap = cVwap != null && curr.close >= cVwap
          val healthyRsi = cRsi != null && cRsi in 35.0..72.0
          val strength = 1 + (if (aboveVwap) 1 else 0) + (if (healthyRsi) 1 else 0)
          val rsiNote = cRsi?.let { " • RSI ${it.toInt()}" } ?: ""
          val vwapNote = if (aboveVwap) " above VWAP" else ""
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_ema_buy",
            symbol = symbol,
            action = SignalAction.BUY,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = strength,
            indicator = "EMA ${config.fastEmaPeriod}/${config.slowEmaPeriod} Cross",
            reason = "Bullish cross$vwapNote$rsiNote",
          )
        } else if (pFast >= pSlow && cFast < cSlow && (i - lastSignalIndex) >= minGapBars / 2) {
          val belowVwap = cVwap != null && curr.close <= cVwap
          val healthyRsi = cRsi != null && cRsi in 28.0..65.0
          val strength = 1 + (if (belowVwap) 1 else 0) + (if (healthyRsi) 1 else 0)
          val rsiNote = cRsi?.let { " • RSI ${it.toInt()}" } ?: ""
          val vwapNote = if (belowVwap) " below VWAP" else ""
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_ema_sell",
            symbol = symbol,
            action = SignalAction.SELL,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = strength,
            indicator = "EMA ${config.fastEmaPeriod}/${config.slowEmaPeriod} Cross",
            reason = "Bearish cross$vwapNote$rsiNote",
          )
        }
      }

      // 2. RSI reversal confirmation
      if (triggered == null && (i - lastSignalIndex) >= minGapBars && pRsi != null && cRsi != null) {
        if (pRsi < config.rsiOversold && cRsi >= config.rsiOversold && curr.close >= prev.close) {
          val strength = if (cVwap != null && curr.close > cVwap) 3 else 2
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_rsi_buy",
            symbol = symbol,
            action = SignalAction.BUY,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = strength,
            indicator = "RSI(${config.rsiPeriod}) Bounce",
            reason = "Recovered above ${config.rsiOversold.toInt()} (${String.format(Locale.US, "%.1f", cRsi)})",
          )
        } else if (pRsi > config.rsiOverbought && cRsi <= config.rsiOverbought && curr.close <= prev.close) {
          val strength = if (cVwap != null && curr.close < cVwap) 3 else 2
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_rsi_sell",
            symbol = symbol,
            action = SignalAction.SELL,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = strength,
            indicator = "RSI(${config.rsiPeriod}) Fade",
            reason = "Pulled below ${config.rsiOverbought.toInt()} (${String.format(Locale.US, "%.1f", cRsi)})",
          )
        }
      }

      // 3. Volume-backed VWAP reclaim / breakdown
      if (triggered == null && (i - lastSignalIndex) >= minGapBars && pVwap != null && cVwap != null && avgVolume > 0.0) {
        val highVol = curr.volume > avgVolume * 1.35
        if (highVol && prev.close < pVwap && curr.close > cVwap && (cFast == null || cSlow == null || cFast >= cSlow * 0.9995)) {
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_vwap_buy",
            symbol = symbol,
            action = SignalAction.BUY,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = 2,
            indicator = "VWAP Reclaim",
            reason = "High-volume break above VWAP",
          )
        } else if (highVol && prev.close > pVwap && curr.close < cVwap && (cFast == null || cSlow == null || cFast <= cSlow * 1.0005)) {
          triggered = TradeSignal(
            id = "${symbol}_${curr.timestampSec}_vwap_sell",
            symbol = symbol,
            action = SignalAction.SELL,
            timestampSec = curr.timestampSec,
            candleIndex = i,
            price = curr.close,
            strength = 2,
            indicator = "VWAP Break",
            reason = "High-volume drop below VWAP",
          )
        }
      }

      if (triggered != null) {
        signals.add(triggered)
        lastSignalIndex = i
      }
    }

    val (trendlineSegments, trendlineSignals) = computeTrendlinesWithBreaks(
      symbol = symbol,
      candles = enriched,
      config = config,
    )

    val mergedSignals = (signals + trendlineSignals)
      .map { sig ->
        val idx = sig.candleIndex.coerceIn(0, enriched.lastIndex)
        val dir = barTrendDirection(enriched, idx)
        val c = enriched[idx]
        val isBuy = sig.action == SignalAction.BUY
        val aligned = when (dir) {
          TrendDirection.UPTREND -> isBuy
          TrendDirection.DOWNTREND -> !isBuy
          TrendDirection.RANGING -> true
        }
        val momOk = when {
          c.macdHist == null -> false
          isBuy -> c.macdHist > 0.0
          else -> c.macdHist < 0.0
        }
        val volOk = c.relativeVolume != null && c.relativeVolume >= config.volumeConfirmMult
        sig.copy(
          trendAligned = aligned,
          momentumConfirmed = momOk,
          volumeConfirmed = volOk,
          relativeVolume = c.relativeVolume,
        )
      }
      .sortedWith(compareBy<TradeSignal> { it.candleIndex }.thenBy { if (it.isTrendlineBreak) 1 else 0 })

    val latest = enriched.last()
    val latestSignal = mergedSignals.lastOrNull()
    val activeSignal = computeActiveSummary(latest, latestSignal, openingRange, config)
    val trendConfirmation = computeTrendConfirmation(enriched, config)

    return SignalAnalysisResult(
      enrichedCandles = enriched,
      signals = mergedSignals.reversed(),
      activeSignal = activeSignal,
      openingRange15m = openingRange,
      trendlineSegments = trendlineSegments,
      trendConfirmation = trendConfirmation,
      currentRsi = latest.rsi,
      currentEmaFast = latest.emaFast,
      currentEmaSlow = latest.emaSlow,
      currentVwap = latest.vwap,
    )
  }

  /**
   * Finds the most recent trading day's 09:30–09:45 AM ET regular-session opening range.
   */
  private fun computeOpeningRange15m(candles: List<CandlePoint>): OpeningRange15m? {
    if (candles.size < 2) return null
    val cal = Calendar.getInstance(nyTimeZone)

    // Group candidate bar indices inside [09:30, 09:45) ET by trading day key
    val dayBars = linkedMapOf<Int, MutableList<Int>>()
    var lastDayWithAnyBar = -1
    var lastMinuteOfLastDay = -1

    for (i in candles.indices) {
      cal.timeInMillis = candles[i].timestampSec * 1000L
      val dayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
      val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
      if (dayKey != lastDayWithAnyBar) {
        lastDayWithAnyBar = dayKey
        lastMinuteOfLastDay = minuteOfDay
      } else if (minuteOfDay > lastMinuteOfLastDay) {
        lastMinuteOfLastDay = minuteOfDay
      }

      if (minuteOfDay in MARKET_OPEN_MINUTE until OR_END_MINUTE) {
        dayBars.getOrPut(dayKey) { mutableListOf() }.add(i)
      }
    }

    val latestEntry = dayBars.entries.lastOrNull() ?: return null
    val orDayKey = latestEntry.key
    val indices = latestEntry.value
    if (indices.isEmpty()) return null

    var high = Double.MIN_VALUE
    var low = Double.MAX_VALUE
    for (idx in indices) {
      val c = candles[idx]
      if (c.high > high) high = c.high
      if (c.low < low) low = c.low
    }
    if (high == Double.MIN_VALUE || low == Double.MAX_VALUE) return null

    val isComplete = orDayKey < lastDayWithAnyBar || lastMinuteOfLastDay >= OR_END_MINUTE
    return OpeningRange15m(
      high = high,
      low = low,
      mid = (high + low) / 2.0,
      startIndex = indices.first(),
      endIndex = indices.last(),
      startTimestampSec = candles[indices.first()].timestampSec,
      endTimestampSec = candles[indices.last()].timestampSec,
      isComplete = isComplete,
    )
  }

  private fun computeActiveSummary(
    latest: CandlePoint,
    latestSignal: TradeSignal?,
    openingRange: OpeningRange15m?,
    config: SignalConfig,
  ): ActiveSignalSummary {
    val fast = latest.emaFast
    val slow = latest.emaSlow
    val rsi = latest.rsi
    val vwap = latest.vwap

    var score = 0
    if (fast != null && slow != null) {
      val spreadPct = (fast - slow) / slow * 100.0
      if (spreadPct > 0.02) score += 2 else if (spreadPct > 0.0) score += 1
      if (spreadPct < -0.02) score -= 2 else if (spreadPct < 0.0) score -= 1
    }
    if (vwap != null) {
      if (latest.close > vwap) score += 1 else if (latest.close < vwap) score -= 1
    }
    if (openingRange != null && openingRange.isComplete) {
      if (latest.close > openingRange.high) score += 1
      else if (latest.close < openingRange.low) score -= 1
    }
    if (rsi != null) {
      if (rsi <= config.rsiOversold) score += 2
      else if (rsi >= config.rsiOverbought) score -= 2
      else if (rsi > 55.0) score += 1
      else if (rsi < 45.0) score -= 1
    }

    val action = when {
      score >= 2 -> SignalAction.BUY
      score <= -2 -> SignalAction.SELL
      else -> SignalAction.HOLD
    }
    val strength = abs(score).coerceIn(1, 3)

    val orText = openingRange?.let {
      when {
        !it.isComplete -> "OR Forming"
        latest.close > it.high -> "Above ORH"
        latest.close < it.low -> "Below ORL"
        else -> "Inside OR"
      }
    } ?: ""

    val vwapText = vwap?.let {
      val diff = ((latest.close - it) / it) * 100.0
      val sign = if (diff >= 0) "+" else ""
      "VWAP $sign${String.format(Locale.US, "%.2f", diff)}%"
    } ?: ""

    val headline = when (action) {
      SignalAction.BUY -> if (strength >= 3) "Strong Buy Bias" else "Buy Signal"
      SignalAction.SELL -> if (strength >= 3) "Strong Sell Bias" else "Sell Signal"
      SignalAction.HOLD -> "Neutral / Hold"
    }

    val detail = buildString {
      if (orText.isNotEmpty()) append("$orText • ")
      if (vwapText.isNotEmpty()) append(vwapText)
      if (latestSignal != null) {
        if (isNotEmpty()) append(" • ")
        append(latestSignal.indicator)
      }
    }.ifBlank { "Live bars synced" }

    return ActiveSignalSummary(
      action = action,
      strength = strength,
      headline = headline,
      detail = detail,
      updatedAtSec = latest.timestampSec,
    )
  }

  private fun computeEma(values: List<Double>, period: Int): List<Double?> {
    val result = MutableList<Double?>(values.size) { null }
    if (period <= 0 || values.size < period) return result

    var sum = 0.0
    for (i in 0 until period) {
      sum += values[i]
    }
    var ema = sum / period
    result[period - 1] = ema

    val multiplier = 2.0 / (period + 1.0)
    for (i in period until values.size) {
      ema = (values[i] - ema) * multiplier + ema
      result[i] = ema
    }
    return result
  }

  private fun computeRsi(values: List<Double>, period: Int): List<Double?> {
    val result = MutableList<Double?>(values.size) { null }
    if (period <= 0 || values.size <= period) return result

    var gainSum = 0.0
    var lossSum = 0.0
    for (i in 1..period) {
      val diff = values[i] - values[i - 1]
      if (diff >= 0) gainSum += diff else lossSum -= diff
    }

    var avgGain = gainSum / period
    var avgLoss = lossSum / period
    result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

    for (i in (period + 1) until values.size) {
      val diff = values[i] - values[i - 1]
      val gain = if (diff >= 0) diff else 0.0
      val loss = if (diff < 0) -diff else 0.0
      avgGain = ((avgGain * (period - 1)) + gain) / period
      avgLoss = ((avgLoss * (period - 1)) + loss) / period
      result[i] = when {
        avgLoss == 0.0 && avgGain == 0.0 -> 50.0
        avgLoss == 0.0 -> 100.0
        else -> 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
      }
    }
    return result
  }

  private fun computeVwap(candles: List<CandlePoint>): List<Double?> {
    val result = MutableList<Double?>(candles.size) { null }
    var cumPv = 0.0
    var cumVol = 0.0
    val cal = Calendar.getInstance(nyTimeZone)
    var currentDay = -1

    for (i in candles.indices) {
      val c = candles[i]
      cal.timeInMillis = c.timestampSec * 1000L
      val dayOfYear = cal.get(Calendar.DAY_OF_YEAR) + cal.get(Calendar.YEAR) * 1000
      if (dayOfYear != currentDay) {
        currentDay = dayOfYear
        cumPv = 0.0
        cumVol = 0.0
      }
      val typicalPrice = (c.high + c.low + c.close) / 3.0
      val vol = c.volume.coerceAtLeast(0L).toDouble()
      if (vol > 0.0) {
        cumPv += typicalPrice * vol
        cumVol += vol
      }
      result[i] = if (cumVol > 0.0) cumPv / cumVol else typicalPrice
    }
    return result
  }

  /**
   * LuxAlgo "Trendlines with Breaks":
   * Detects confirmed swing pivot highs/lows over `trendlineLength`, projects upper descending
   * resistance and lower ascending support lines using Wilder ATR(length) / length * slopeMult,
   * and fires non-repainting BUY / SELL break signals when price closes decisively through a line.
   */
  private fun computeTrendlinesWithBreaks(
    symbol: String,
    candles: List<CandlePoint>,
    config: SignalConfig,
  ): Pair<List<TrendlineSegment>, List<TradeSignal>> {
    if (candles.size < 10) return emptyList<TrendlineSegment>() to emptyList()

    val requestedLen = config.trendlineLength.coerceIn(3, 40)
    val len = if (candles.size < requestedLen * 2 + 2) {
      ((candles.size - 2) / 2).coerceAtLeast(3)
    } else {
      requestedLen
    }
    val slopeMult = config.trendlineSlope.coerceIn(0.2, 4.0)
    val atr = computeAtr(candles, len)

    val segments = mutableListOf<TrendlineSegment>()
    val breakSignals = mutableListOf<TradeSignal>()

    var upperAnchorIdx: Int? = null
    var upperAnchorPrice = 0.0
    var upperSlope = 0.0
    var upperBreakIdx: Int? = null
    var upperPos = 0

    var lowerAnchorIdx: Int? = null
    var lowerAnchorPrice = 0.0
    var lowerSlope = 0.0
    var lowerBreakIdx: Int? = null
    var lowerPos = 0

    for (i in (len * 2) until candles.size) {
      val pivotIdx = i - len
      val pHigh = candles[pivotIdx].high
      val pLow = candles[pivotIdx].low

      var isPivotHigh = true
      var isPivotLow = true
      for (k in (pivotIdx - len) until pivotIdx) {
        if (candles[k].high >= pHigh) isPivotHigh = false
        if (candles[k].low <= pLow) isPivotLow = false
        if (!isPivotHigh && !isPivotLow) break
      }
      if (isPivotHigh || isPivotLow) {
        for (k in (pivotIdx + 1)..(pivotIdx + len)) {
          if (candles[k].high > pHigh) isPivotHigh = false
          if (candles[k].low < pLow) isPivotLow = false
          if (!isPivotHigh && !isPivotLow) break
        }
      }

      val barSlope = ((atr[i] ?: 0.0) / len.toDouble() * slopeMult).coerceAtLeast(0.0)

      if (isPivotHigh) {
        upperAnchorIdx?.let { prevIdx ->
          val prevEnd = if (upperBreakIdx != null) {
            minOf(i, upperBreakIdx!! + 3)
          } else {
            (i - 1).coerceAtLeast(prevIdx)
          }
          segments.add(
            TrendlineSegment(
              kind = TrendlineKind.UPPER_RESISTANCE,
              startIndex = prevIdx,
              endIndex = prevEnd,
              startPrice = upperAnchorPrice,
              endPrice = upperAnchorPrice - upperSlope * (prevEnd - prevIdx),
              breakIndex = upperBreakIdx,
              isActive = false,
            )
          )
        }
        upperAnchorIdx = pivotIdx
        upperAnchorPrice = pHigh
        upperSlope = barSlope
        upperBreakIdx = null
        upperPos = 0
      }

      if (isPivotLow) {
        lowerAnchorIdx?.let { prevIdx ->
          val prevEnd = if (lowerBreakIdx != null) {
            minOf(i, lowerBreakIdx!! + 3)
          } else {
            (i - 1).coerceAtLeast(prevIdx)
          }
          segments.add(
            TrendlineSegment(
              kind = TrendlineKind.LOWER_SUPPORT,
              startIndex = prevIdx,
              endIndex = prevEnd,
              startPrice = lowerAnchorPrice,
              endPrice = lowerAnchorPrice + lowerSlope * (prevEnd - prevIdx),
              breakIndex = lowerBreakIdx,
              isActive = false,
            )
          )
        }
        lowerAnchorIdx = pivotIdx
        lowerAnchorPrice = pLow
        lowerSlope = barSlope
        lowerBreakIdx = null
        lowerPos = 0
      }

      val curr = candles[i]

      // Evaluate upper resistance breakout -> BUY
      upperAnchorIdx?.let { uIdx ->
        if (i > uIdx && upperPos == 0) {
          val upperLineVal = upperAnchorPrice - upperSlope * (i - uIdx)
          if (curr.close > upperLineVal) {
            upperPos = 1
            upperBreakIdx = i
            val vwapAligned = curr.vwap != null && curr.close >= curr.vwap
            breakSignals.add(
              TradeSignal(
                id = "${symbol}_${curr.timestampSec}_tl_buy",
                symbol = symbol,
                action = SignalAction.BUY,
                timestampSec = curr.timestampSec,
                candleIndex = i,
                price = curr.close,
                strength = if (vwapAligned) 3 else 2,
                indicator = "Lux TL Break",
                reason = "Broke above resistance TL (${String.format(Locale.US, "%.2f", upperLineVal)})${if (vwapAligned) " + VWAP" else ""}",
                isTrendlineBreak = true,
              )
            )
          }
        }
      }

      // Evaluate lower support breakdown -> SELL
      lowerAnchorIdx?.let { lIdx ->
        if (i > lIdx && lowerPos == 0) {
          val lowerLineVal = lowerAnchorPrice + lowerSlope * (i - lIdx)
          if (curr.close < lowerLineVal) {
            lowerPos = 1
            lowerBreakIdx = i
            val vwapAligned = curr.vwap != null && curr.close <= curr.vwap
            breakSignals.add(
              TradeSignal(
                id = "${symbol}_${curr.timestampSec}_tl_sell",
                symbol = symbol,
                action = SignalAction.SELL,
                timestampSec = curr.timestampSec,
                candleIndex = i,
                price = curr.close,
                strength = if (vwapAligned) 3 else 2,
                indicator = "Lux TL Break",
                reason = "Broke below support TL (${String.format(Locale.US, "%.2f", lowerLineVal)})${if (vwapAligned) " - VWAP" else ""}",
                isTrendlineBreak = true,
              )
            )
          }
        }
      }
    }

    val lastIdx = candles.lastIndex
    upperAnchorIdx?.let { uIdx ->
      segments.add(
        TrendlineSegment(
          kind = TrendlineKind.UPPER_RESISTANCE,
          startIndex = uIdx,
          endIndex = lastIdx,
          startPrice = upperAnchorPrice,
          endPrice = upperAnchorPrice - upperSlope * (lastIdx - uIdx),
          breakIndex = upperBreakIdx,
          isActive = true,
        )
      )
    }
    lowerAnchorIdx?.let { lIdx ->
      segments.add(
        TrendlineSegment(
          kind = TrendlineKind.LOWER_SUPPORT,
          startIndex = lIdx,
          endIndex = lastIdx,
          startPrice = lowerAnchorPrice,
          endPrice = lowerAnchorPrice + lowerSlope * (lastIdx - lIdx),
          breakIndex = lowerBreakIdx,
          isActive = true,
        )
      )
    }

    return segments to breakSignals
  }

  private fun computeAtr(candles: List<CandlePoint>, period: Int): List<Double?> {
    val result = MutableList<Double?>(candles.size) { null }
    if (period <= 0 || candles.size <= period) return result

    val tr = DoubleArray(candles.size)
    tr[0] = (candles[0].high - candles[0].low).coerceAtLeast(0.0)
    for (i in 1 until candles.size) {
      val c = candles[i]
      val prevClose = candles[i - 1].close
      tr[i] = maxOf(
        c.high - c.low,
        abs(c.high - prevClose),
        abs(c.low - prevClose),
      )
    }

    var sum = 0.0
    for (i in 0 until period) {
      sum += tr[i]
    }
    var rma = sum / period
    result[period - 1] = rma
    for (i in period until candles.size) {
      rma = ((rma * (period - 1)) + tr[i]) / period
      result[i] = rma
    }
    return result
  }

  private fun computeMacd(
    closes: List<Double>,
    fastPeriod: Int = 12,
    slowPeriod: Int = 26,
    signalPeriod: Int = 9,
  ): Triple<List<Double?>, List<Double?>, List<Double?>> {
    val size = closes.size
    val macdLine = MutableList<Double?>(size) { null }
    val signalLine = MutableList<Double?>(size) { null }
    val hist = MutableList<Double?>(size) { null }
    if (size < slowPeriod) return Triple(macdLine, signalLine, hist)

    val fast = computeEma(closes, fastPeriod)
    val slow = computeEma(closes, slowPeriod)
    val validValues = mutableListOf<Double>()
    val validIndices = mutableListOf<Int>()

    for (i in closes.indices) {
      val f = fast[i]
      val s = slow[i]
      if (f != null && s != null) {
        val m = f - s
        macdLine[i] = m
        validValues.add(m)
        validIndices.add(i)
      }
    }

    val sigEma = computeEma(validValues, signalPeriod)
    for (k in validIndices.indices) {
      val idx = validIndices[k]
      val s = sigEma[k]
      val m = macdLine[idx]
      if (s != null && m != null) {
        signalLine[idx] = s
        hist[idx] = m - s
      }
    }
    return Triple(macdLine, signalLine, hist)
  }

  private fun computeRelativeVolume(
    candles: List<CandlePoint>,
    period: Int = 20,
  ): List<Double?> {
    val result = MutableList<Double?>(candles.size) { null }
    if (candles.isEmpty()) return result

    for (i in candles.indices) {
      val currVol = candles[i].volume
      if (currVol <= 0L) {
        result[i] = null
        continue
      }
      val start = (i - period).coerceAtLeast(0)
      var sum = 0.0
      var count = 0
      for (k in start until i) {
        val v = candles[k].volume
        if (v > 0L) {
          sum += v.toDouble()
          count++
        }
      }
      if (count >= 3 && sum > 0.0) {
        result[i] = currVol.toDouble() / (sum / count)
      } else {
        result[i] = null
      }
    }
    return result
  }

  private fun barTrendDirection(candles: List<CandlePoint>, idx: Int): TrendDirection {
    val c = candles[idx]
    val trendVal = c.trendEma
    if (trendVal != null) {
      val prevTrendVal = (idx - 3).takeIf { it >= 0 }?.let { candles[it].trendEma }
      val slopeUp = prevTrendVal != null && trendVal > prevTrendVal * 1.0001
      val slopeDown = prevTrendVal != null && trendVal < prevTrendVal * 0.9999
      return when {
        c.close > trendVal && (slopeUp || (c.emaFast != null && c.emaSlow != null && c.emaFast >= c.emaSlow)) -> TrendDirection.UPTREND
        c.close < trendVal && (slopeDown || (c.emaFast != null && c.emaSlow != null && c.emaFast <= c.emaSlow)) -> TrendDirection.DOWNTREND
        else -> TrendDirection.RANGING
      }
    }
    // Fallback when fewer bars than trendEmaPeriod are loaded (e.g. early session)
    val fast = c.emaFast
    val slow = c.emaSlow
    val vwap = c.vwap
    return when {
      fast != null && slow != null && fast > slow && (vwap == null || c.close >= vwap) -> TrendDirection.UPTREND
      fast != null && slow != null && fast < slow && (vwap == null || c.close <= vwap) -> TrendDirection.DOWNTREND
      else -> TrendDirection.RANGING
    }
  }

  private fun computeTrendConfirmation(
    candles: List<CandlePoint>,
    config: SignalConfig,
  ): TrendConfirmationSummary {
    if (candles.isEmpty()) return TrendConfirmationSummary()
    val lastIdx = candles.lastIndex
    val latest = candles[lastIdx]
    val prev = candles.getOrNull(lastIdx - 1)
    val dir = barTrendDirection(candles, lastIdx)
    val trendVal = latest.trendEma
    val distPct = if (trendVal != null && trendVal > 0.0) {
      ((latest.close - trendVal) / trendVal) * 100.0
    } else null
    val slopeRising = trendVal?.let { curr ->
      (lastIdx - 3).takeIf { it >= 0 }?.let { candles[it].trendEma }?.let { prevT -> curr >= prevT }
    }

    val macdHist = latest.macdHist
    val prevHist = prev?.macdHist
    val momentumBullish = macdHist?.let { it > 0.0 }
    val momentumRising = macdHist != null && prevHist != null && macdHist > prevHist

    val rvol = latest.relativeVolume
    val volConfirmed = rvol != null && rvol >= config.volumeConfirmMult

    val isFullBull = dir == TrendDirection.UPTREND && momentumBullish == true && volConfirmed
    val isFullBear = dir == TrendDirection.DOWNTREND && momentumBullish == false && volConfirmed

    val overall = when {
      isFullBull -> "CONFIRMED LONG"
      isFullBear -> "CONFIRMED SHORT"
      dir == TrendDirection.UPTREND && momentumBullish == true -> if (rvol != null) "UP • LOW VOL" else "BULLISH ALIGNED"
      dir == TrendDirection.DOWNTREND && momentumBullish == false -> if (rvol != null) "DOWN • LOW VOL" else "BEARISH ALIGNED"
      dir == TrendDirection.UPTREND && momentumBullish == false -> "PULLBACK IN UPTREND"
      dir == TrendDirection.DOWNTREND && momentumBullish == true -> "BOUNCE IN DOWNTREND"
      else -> "MIXED / RANGING"
    }

    return TrendConfirmationSummary(
      direction = dir,
      trendEmaValue = trendVal,
      distanceFromTrendPct = distPct,
      isSlopeRising = slopeRising,
      macdHist = macdHist,
      macdLine = latest.macdLine,
      macdSignal = latest.macdSignal,
      momentumBullish = momentumBullish,
      momentumRising = momentumRising,
      relativeVolume = rvol,
      volumeConfirmed = volConfirmed,
      volumeThreshold = config.volumeConfirmMult,
      overallLabel = overall,
      isFullyConfirmed = isFullBull || isFullBear,
    )
  }
}
