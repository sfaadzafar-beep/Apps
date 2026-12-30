package com.example.data

import com.example.model.CoinLiquidation
import com.example.model.LiquidationBucket
import com.example.model.LiquidationState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object CryptoLiquidationsClient {
  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build()
  }

  private fun executeGet(url: String, headers: Map<String, String> = emptyMap()): String? {
    val builder = Request.Builder()
      .url(url)
      .header("Accept", "application/json")
      .header("User-Agent", "PulseDesk-Android/1.0")
    headers.forEach { (k, v) -> builder.header(k, v) }
    return runCatching {
      okHttpClient.newCall(builder.build()).execute().use { resp ->
        if (!resp.isSuccessful) return@use null
        resp.body?.string()?.takeIf { it.isNotBlank() }
      }
    }.getOrNull()
  }

  suspend fun fetchLongShortLiquidations(): Result<LiquidationState> {
    // 1. Primary: Blockmetric multi-exchange public summary (24h + hourly series + top coins)
    parseBlockmetricSummary()?.let { return Result.success(it) }

    // 2. Fallback 1: MarginPad multi-exchange keyless summary
    parseMarginPadSummary()?.let { return Result.success(it) }

    // 3. Fallback 2: OKX official v5 public forced-liquidation orders + contract multipliers
    parseOkxLiquidations()?.let { return Result.success(it) }

    return Result.failure(IOException("Unable to load live liquidation data right now."))
  }

  private fun parseBlockmetricSummary(): LiquidationState? {
    val raw = executeGet(
      url = "https://api.blockmetric.io/v1/liquidations/summary?hours=24",
      headers = mapOf("X-Blockmetric-Access" to "public"),
    ) ?: return null

    return runCatching {
      val root = JSONObject(raw)
      val payload = root.optJSONObject("data") ?: root.optJSONObject("summary") ?: root

      val totalsObj = payload.optJSONObject("totals") ?: payload
      var longUsd = firstDouble(totalsObj, "longUsd", "long_usd", "longsUsd", "totalLongUsd", "long")
      var shortUsd = firstDouble(totalsObj, "shortUsd", "short_usd", "shortsUsd", "totalShortUsd", "short")

      val hourFmt = SimpleDateFormat("HH:mm", Locale.US)
      val buckets = mutableListOf<LiquidationBucket>()
      val seriesArr = payload.optJSONArray("series")
        ?: payload.optJSONArray("hourly")
        ?: payload.optJSONArray("buckets")
        ?: payload.optJSONArray("timeline")
        ?: root.optJSONArray("series")

      if (seriesArr != null) {
        for (i in 0 until seriesArr.length()) {
          val item = seriesArr.optJSONObject(i) ?: continue
          val tsRaw = firstLong(item, "timestamp", "ts", "time", "hourMs", "startTime")
          val tsMs = if (tsRaw in 1_000_000_000L..9_999_999_999L) tsRaw * 1000L else tsRaw
          val lUsd = firstDouble(item, "longUsd", "long_usd", "longsUsd", "long")
          val sUsd = firstDouble(item, "shortUsd", "short_usd", "shortsUsd", "short")
          if (lUsd > 0.0 || sUsd > 0.0) {
            val label = if (tsMs > 0L) hourFmt.format(Date(tsMs)) else "${i + 1}"
            buckets.add(LiquidationBucket(tsMs, label, lUsd, sUsd))
          }
        }
      }

      if (longUsd <= 0.0 && shortUsd <= 0.0 && buckets.isNotEmpty()) {
        longUsd = buckets.sumOf { it.longUsd }
        shortUsd = buckets.sumOf { it.shortUsd }
      }

      val coinsArr = payload.optJSONArray("byCoin")
        ?: payload.optJSONArray("topCoins")
        ?: payload.optJSONArray("coins")
        ?: root.optJSONArray("byCoin")
      val topCoins = parseCoinsArray(coinsArr)

      val totalUsd = firstDouble(totalsObj, "totalUsd", "total_usd", "total_24h_usd", "total")
        .takeIf { it > 0.0 } ?: (longUsd + shortUsd)

      if (totalUsd <= 0.0) return@runCatching null

      LiquidationState(
        totalUsd = totalUsd,
        longUsd = longUsd,
        shortUsd = shortUsd,
        buckets = buckets.sortedBy { it.timestampMs },
        topCoins = topCoins.take(6),
        windowLabel = "24H",
        sourceName = "Blockmetric (Multi-Venue)",
        isLoading = false,
        errorMessage = null,
        lastUpdatedMs = System.currentTimeMillis(),
      )
    }.getOrNull()
  }

  private fun parseMarginPadSummary(): LiquidationState? {
    val raw = executeGet("https://marginpad.io/api/v1/liquidations") ?: return null
    return runCatching {
      val root = JSONObject(raw)
      val data = root.optJSONObject("data") ?: root
      val longUsd = firstDouble(data, "long_usd", "longUsd", "longs_usd", "long")
      val shortUsd = firstDouble(data, "short_usd", "shortUsd", "shorts_usd", "short")
      val totalUsd = firstDouble(data, "total_24h_usd", "total_usd", "totalUsd")
        .takeIf { it > 0.0 } ?: (longUsd + shortUsd)
      if (totalUsd <= 0.0) return@runCatching null

      val coinsArr = data.optJSONArray("top_liquidated_coins")
        ?: data.optJSONArray("topCoins")
        ?: data.optJSONArray("coins")
      val topCoins = parseCoinsArray(coinsArr)

      LiquidationState(
        totalUsd = totalUsd,
        longUsd = longUsd,
        shortUsd = shortUsd,
        buckets = emptyList(),
        topCoins = topCoins.take(6),
        windowLabel = "24H",
        sourceName = "MarginPad (Multi-Venue)",
        isLoading = false,
        errorMessage = null,
        lastUpdatedMs = System.currentTimeMillis(),
      )
    }.getOrNull()
  }

  private suspend fun parseOkxLiquidations(): LiquidationState? = coroutineScope {
    val ulys = listOf("BTC-USDT", "ETH-USDT", "SOL-USDT", "XRP-USDT", "DOGE-USDT")
    val defaultCtVals = mapOf(
      "BTC-USDT-SWAP" to 0.01,
      "ETH-USDT-SWAP" to 0.1,
      "SOL-USDT-SWAP" to 1.0,
      "XRP-USDT-SWAP" to 100.0,
      "DOGE-USDT-SWAP" to 1000.0,
    )

    val ctValDeferred = async {
      val raw = executeGet("https://www.okx.com/api/v5/public/instruments?instType=SWAP")
        ?: return@async defaultCtVals
      runCatching {
        val arr = JSONObject(raw).optJSONArray("data") ?: return@runCatching defaultCtVals
        val map = mutableMapOf<String, Double>()
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val instId = obj.optString("instId")
          val ctVal = obj.optString("ctVal").toDoubleOrNull() ?: continue
          if (instId.isNotEmpty() && ctVal > 0.0) map[instId] = ctVal
        }
        if (map.isEmpty()) defaultCtVals else map
      }.getOrDefault(defaultCtVals)
    }

    val orderResultsDeferred = ulys.map { uly ->
      async {
        val raw = executeGet(
          "https://www.okx.com/api/v5/public/liquidation-orders?instType=SWAP&state=filled&uly=$uly&limit=100"
        ) ?: return@async emptyList<RawLiqOrder>()
        parseOkxOrderJson(uly, raw)
      }
    }

    val ctValMap = ctValDeferred.await()
    val rawOrders = orderResultsDeferred.awaitAll().flatten()
    if (rawOrders.isEmpty()) return@coroutineScope null

    var totalLong = 0.0
    var totalShort = 0.0
    val coinTotals = mutableMapOf<String, Pair<Double, Double>>()
    val pricedOrders = mutableListOf<Triple<Long, Boolean, Double>>() // (tsMs, isLong, usd)

    for (ord in rawOrders) {
      val ctVal = ctValMap[ord.instId] ?: defaultCtVals[ord.instId] ?: 1.0
      val usd = ord.size * ctVal * ord.price
      if (!usd.isFinite() || usd <= 0.0) continue
      if (ord.isLong) totalLong += usd else totalShort += usd
      val prev = coinTotals[ord.coin] ?: (0.0 to 0.0)
      coinTotals[ord.coin] = if (ord.isLong) (prev.first + usd) to prev.second else prev.first to (prev.second + usd)
      pricedOrders.add(Triple(ord.tsMs, ord.isLong, usd))
    }

    val totalUsd = totalLong + totalShort
    if (totalUsd <= 0.0) return@coroutineScope null

    // Bucket events evenly across 12 chronological bars spanning the actual OKX sample window
    val minTs = pricedOrders.minOf { it.first }
    val maxTs = pricedOrders.maxOf { it.first }
    val spanMs = (maxTs - minTs).coerceAtLeast(60_000L)
    val bucketCount = 12
    val bucketSizeMs = spanMs.toDouble() / bucketCount.toDouble()
    val longArr = DoubleArray(bucketCount)
    val shortArr = DoubleArray(bucketCount)

    pricedOrders.forEach { (ts, isLong, usd) ->
      val idx = ((ts - minTs) / bucketSizeMs).toInt().coerceIn(0, bucketCount - 1)
      if (isLong) longArr[idx] += usd else shortArr[idx] += usd
    }

    val fmtPattern = if (spanMs > 36L * 3_600_000L) "MMM d" else "HH:mm"
    val timeFmt = SimpleDateFormat(fmtPattern, Locale.US)
    val buckets = (0 until bucketCount).map { i ->
      val bTs = minTs + (i * bucketSizeMs).toLong()
      LiquidationBucket(
        timestampMs = bTs,
        label = timeFmt.format(Date(bTs)),
        longUsd = longArr[i],
        shortUsd = shortArr[i],
      )
    }

    val topCoins = coinTotals.entries.map { (coin, pair) ->
      CoinLiquidation(
        coin = coin,
        longUsd = pair.first,
        shortUsd = pair.second,
        totalUsd = pair.first + pair.second,
      )
    }.sortedByDescending { it.totalUsd }

    val windowLbl = when {
      spanMs >= 20L * 3_600_000L -> "${((spanMs / 3_600_000.0).toInt().coerceAtLeast(1))}H"
      spanMs >= 3_600_000L -> "${String.format(Locale.US, "%.0f", spanMs / 3_600_000.0)}H"
      else -> "${(spanMs / 60_000L).coerceAtLeast(1)}M"
    }

    LiquidationState(
      totalUsd = totalUsd,
      longUsd = totalLong,
      shortUsd = totalShort,
      buckets = buckets,
      topCoins = topCoins.take(6),
      windowLabel = "RECENT $windowLbl",
      sourceName = "OKX Perpetual Swaps",
      isLoading = false,
      errorMessage = null,
      lastUpdatedMs = System.currentTimeMillis(),
    )
  }

  private data class RawLiqOrder(
    val coin: String,
    val instId: String,
    val isLong: Boolean,
    val size: Double,
    val price: Double,
    val tsMs: Long,
  )

  private fun parseOkxOrderJson(uly: String, raw: String): List<RawLiqOrder> = runCatching {
    val coin = uly.substringBefore("-")
    val dataArr = JSONObject(raw).optJSONArray("data") ?: return@runCatching emptyList()
    val out = mutableListOf<RawLiqOrder>()
    for (i in 0 until dataArr.length()) {
      val block = dataArr.optJSONObject(i) ?: continue
      val instId = block.optString("instId").ifBlank { "$uly-SWAP" }
      val details = block.optJSONArray("details") ?: continue
      for (j in 0 until details.length()) {
        val d = details.optJSONObject(j) ?: continue
        val sz = d.optString("sz").toDoubleOrNull() ?: continue
        val bkPx = d.optString("bkPx").toDoubleOrNull() ?: continue
        val ts = d.optString("ts").toLongOrNull() ?: continue
        val posSide = d.optString("posSide").lowercase()
        val side = d.optString("side").lowercase()
        // Long liquidation = long position closed by forced sell; Short liquidation = short closed by forced buy
        val isLong = when (posSide) {
          "long" -> true
          "short" -> false
          else -> side == "sell"
        }
        out.add(RawLiqOrder(coin = coin, instId = instId, isLong = isLong, size = sz, price = bkPx, tsMs = ts))
      }
    }
    out
  }.getOrDefault(emptyList())

  private fun parseCoinsArray(arr: JSONArray?): List<CoinLiquidation> {
    if (arr == null) return emptyList()
    val list = mutableListOf<CoinLiquidation>()
    for (i in 0 until arr.length()) {
      val obj = arr.optJSONObject(i) ?: continue
      val coin = obj.optString("coin")
        .ifBlank { obj.optString("symbol") }
        .ifBlank { obj.optString("asset") }
        .uppercase()
        .removeSuffix("USDT")
        .removeSuffix("-USD")
      if (coin.isBlank()) continue
      val lUsd = firstDouble(obj, "longUsd", "long_usd", "long")
      val sUsd = firstDouble(obj, "shortUsd", "short_usd", "short")
      val tUsd = firstDouble(obj, "totalUsd", "total_usd", "usd", "total")
        .takeIf { it > 0.0 } ?: (lUsd + sUsd)
      if (tUsd > 0.0) {
        list.add(CoinLiquidation(coin = coin, longUsd = lUsd, shortUsd = sUsd, totalUsd = tUsd))
      }
    }
    return list.sortedByDescending { it.totalUsd }
  }

  private fun firstDouble(obj: JSONObject, vararg keys: String): Double {
    for (k in keys) {
      if (obj.has(k) && !obj.isNull(k)) {
        val v = obj.optDouble(k, Double.NaN)
        if (!v.isNaN() && v.isFinite()) return v.coerceAtLeast(0.0)
      }
    }
    return 0.0
  }

  private fun firstLong(obj: JSONObject, vararg keys: String): Long {
    for (k in keys) {
      if (obj.has(k) && !obj.isNull(k)) {
        val v = obj.optLong(k, 0L)
        if (v > 0L) return v
      }
    }
    return 0L
  }
}
