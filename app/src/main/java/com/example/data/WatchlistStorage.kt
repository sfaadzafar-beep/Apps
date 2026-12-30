package com.example.data

import android.content.Context
import com.example.model.ChartOverlays
import com.example.model.SignalConfig
import com.example.model.WatchedSymbol
import org.json.JSONArray
import org.json.JSONObject

class WatchlistStorage(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadWatchlist(): List<WatchedSymbol> = loadList(KEY_WATCHLIST, WatchedSymbol.DEFAULTS, defaultCrypto = false)

  fun saveWatchlist(symbols: List<WatchedSymbol>) = saveList(KEY_WATCHLIST, symbols)

  fun loadCryptoWatchlist(): List<WatchedSymbol> = loadList(KEY_CRYPTO_WATCHLIST, WatchedSymbol.CRYPTO_DEFAULTS, defaultCrypto = true)

  fun saveCryptoWatchlist(symbols: List<WatchedSymbol>) = saveList(KEY_CRYPTO_WATCHLIST, symbols)

  fun loadSignalsClearedAtSec(): Long = prefs.getLong(KEY_SIGNALS_CLEARED_AT_SEC, 0L)

  fun loadDismissedSignalIds(): Set<String> =
    prefs.getStringSet(KEY_DISMISSED_SIGNAL_IDS, emptySet())?.toSet().orEmpty()

  fun saveClearedSignalsState(clearedAtSec: Long, dismissedIds: Set<String>) {
    val cappedIds = dismissedIds.toList().takeLast(MAX_DISMISSED_SIGNAL_IDS)
    prefs.edit()
      .putLong(KEY_SIGNALS_CLEARED_AT_SEC, clearedAtSec)
      .putStringSet(KEY_DISMISSED_SIGNAL_IDS, HashSet(cappedIds))
      .apply()
  }

  fun loadChartClearedAtByTicker(): Map<String, Long> = loadClearedAtMap(KEY_CHART_SIGNALS_CLEARED_AT_MAP)

  fun loadDismissedChartSignalIds(): Set<String> = loadIdSet(KEY_DISMISSED_CHART_SIGNAL_IDS)

  fun saveChartClearedSignalsState(clearedAtByTicker: Map<String, Long>, dismissedIds: Set<String>) =
    savePerTickerClearedState(
      mapKey = KEY_CHART_SIGNALS_CLEARED_AT_MAP,
      idsKey = KEY_DISMISSED_CHART_SIGNAL_IDS,
      clearedAtByTicker = clearedAtByTicker,
      dismissedIds = dismissedIds,
    )

  fun loadCryptoClearedAtByTicker(): Map<String, Long> = loadClearedAtMap(KEY_CRYPTO_SIGNALS_CLEARED_AT_MAP)

  fun loadDismissedCryptoSignalIds(): Set<String> = loadIdSet(KEY_DISMISSED_CRYPTO_SIGNAL_IDS)

  fun saveCryptoClearedSignalsState(clearedAtByTicker: Map<String, Long>, dismissedIds: Set<String>) =
    savePerTickerClearedState(
      mapKey = KEY_CRYPTO_SIGNALS_CLEARED_AT_MAP,
      idsKey = KEY_DISMISSED_CRYPTO_SIGNAL_IDS,
      clearedAtByTicker = clearedAtByTicker,
      dismissedIds = dismissedIds,
    )

  fun loadChartOverlays(): ChartOverlays {
    val raw = prefs.getString(KEY_CHART_OVERLAYS, null) ?: return ChartOverlays()
    val defaults = ChartOverlays()
    return runCatching {
      val obj = JSONObject(raw)
      ChartOverlays(
        showEmaFast = obj.optBoolean("showEmaFast", defaults.showEmaFast),
        showEmaSlow = obj.optBoolean("showEmaSlow", defaults.showEmaSlow),
        showVwap = obj.optBoolean("showVwap", defaults.showVwap),
        showOpeningRange = obj.optBoolean("showOpeningRange", defaults.showOpeningRange),
        showTrendlines = obj.optBoolean("showTrendlines", defaults.showTrendlines),
        showTrendFilter = obj.optBoolean("showTrendFilter", defaults.showTrendFilter),
        showMomentumPane = obj.optBoolean("showMomentumPane", defaults.showMomentumPane),
        showRsiPane = obj.optBoolean("showRsiPane", defaults.showRsiPane),
        showVolume = obj.optBoolean("showVolume", defaults.showVolume),
        showSignals = obj.optBoolean("showSignals", defaults.showSignals),
        showSignalPrices = obj.optBoolean("showSignalPrices", defaults.showSignalPrices),
        showPrevClose = obj.optBoolean("showPrevClose", defaults.showPrevClose),
      )
    }.getOrDefault(defaults)
  }

  fun saveChartOverlays(overlays: ChartOverlays) {
    val obj = JSONObject().apply {
      put("showEmaFast", overlays.showEmaFast)
      put("showEmaSlow", overlays.showEmaSlow)
      put("showVwap", overlays.showVwap)
      put("showOpeningRange", overlays.showOpeningRange)
      put("showTrendlines", overlays.showTrendlines)
      put("showTrendFilter", overlays.showTrendFilter)
      put("showMomentumPane", overlays.showMomentumPane)
      put("showRsiPane", overlays.showRsiPane)
      put("showVolume", overlays.showVolume)
      put("showSignals", overlays.showSignals)
      put("showSignalPrices", overlays.showSignalPrices)
      put("showPrevClose", overlays.showPrevClose)
    }
    prefs.edit().putString(KEY_CHART_OVERLAYS, obj.toString()).apply()
  }

  fun loadSignalConfig(): SignalConfig {
    val raw = prefs.getString(KEY_SIGNAL_CONFIG, null) ?: return SignalConfig()
    val defaults = SignalConfig()
    return runCatching {
      val obj = JSONObject(raw)
      val slowEma = obj.optInt("slowEmaPeriod", defaults.slowEmaPeriod).coerceIn(5, 50)
      val fastEma = obj.optInt("fastEmaPeriod", defaults.fastEmaPeriod).coerceIn(3, slowEma - 2)
      SignalConfig(
        fastEmaPeriod = fastEma,
        slowEmaPeriod = slowEma,
        rsiPeriod = obj.optInt("rsiPeriod", defaults.rsiPeriod).coerceIn(2, 50),
        rsiOversold = obj.optDouble("rsiOversold", defaults.rsiOversold).takeIf { it.isFinite() }?.coerceIn(10.0, 45.0) ?: defaults.rsiOversold,
        rsiOverbought = obj.optDouble("rsiOverbought", defaults.rsiOverbought).takeIf { it.isFinite() }?.coerceIn(55.0, 90.0) ?: defaults.rsiOverbought,
        trendlineLength = obj.optInt("trendlineLength", defaults.trendlineLength).coerceIn(4, 30),
        trendlineSlope = obj.optDouble("trendlineSlope", defaults.trendlineSlope).takeIf { it.isFinite() }?.coerceIn(0.4, 2.6) ?: defaults.trendlineSlope,
        trendEmaPeriod = obj.optInt("trendEmaPeriod", defaults.trendEmaPeriod).coerceIn(20, 200),
        volumeConfirmMult = obj.optDouble("volumeConfirmMult", defaults.volumeConfirmMult).takeIf { it.isFinite() }?.coerceIn(0.8, 2.5) ?: defaults.volumeConfirmMult,
        filterSignalsByTrend = obj.optBoolean("filterSignalsByTrend", defaults.filterSignalsByTrend),
      )
    }.getOrDefault(defaults)
  }

  fun saveSignalConfig(config: SignalConfig) {
    val obj = JSONObject().apply {
      put("fastEmaPeriod", config.fastEmaPeriod)
      put("slowEmaPeriod", config.slowEmaPeriod)
      put("rsiPeriod", config.rsiPeriod)
      put("rsiOversold", config.rsiOversold)
      put("rsiOverbought", config.rsiOverbought)
      put("trendlineLength", config.trendlineLength)
      put("trendlineSlope", config.trendlineSlope)
      put("trendEmaPeriod", config.trendEmaPeriod)
      put("volumeConfirmMult", config.volumeConfirmMult)
      put("filterSignalsByTrend", config.filterSignalsByTrend)
    }
    prefs.edit().putString(KEY_SIGNAL_CONFIG, obj.toString()).apply()
  }

  fun loadChartDarkTheme(): Boolean = prefs.getBoolean(KEY_CHART_DARK_THEME, true)

  fun saveChartDarkTheme(isDark: Boolean) {
    prefs.edit().putBoolean(KEY_CHART_DARK_THEME, isDark).apply()
  }

  private fun loadIdSet(key: String): Set<String> =
    prefs.getStringSet(key, emptySet())?.toSet().orEmpty()

  private fun loadClearedAtMap(key: String): Map<String, Long> {
    val raw = prefs.getString(key, null) ?: return emptyMap()
    return runCatching {
      val obj = JSONObject(raw)
      val map = mutableMapOf<String, Long>()
      val keys = obj.keys()
      while (keys.hasNext()) {
        val ticker = keys.next()
        val ts = obj.optLong(ticker, 0L)
        if (ticker.isNotBlank() && ts > 0L) {
          map[ticker.uppercase()] = ts
        }
      }
      map
    }.getOrDefault(emptyMap())
  }

  private fun savePerTickerClearedState(
    mapKey: String,
    idsKey: String,
    clearedAtByTicker: Map<String, Long>,
    dismissedIds: Set<String>,
  ) {
    val json = JSONObject()
    clearedAtByTicker.forEach { (ticker, ts) ->
      if (ticker.isNotBlank() && ts > 0L) {
        json.put(ticker.uppercase(), ts)
      }
    }
    val cappedIds = dismissedIds.toList().takeLast(MAX_DISMISSED_SIGNAL_IDS)
    prefs.edit()
      .putString(mapKey, json.toString())
      .putStringSet(idsKey, HashSet(cappedIds))
      .apply()
  }

  private fun loadList(key: String, defaults: List<WatchedSymbol>, defaultCrypto: Boolean): List<WatchedSymbol> {
    val raw = prefs.getString(key, null) ?: return defaults
    return runCatching {
      val array = JSONArray(raw)
      val list = mutableListOf<WatchedSymbol>()
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val ticker = obj.optString("ticker").trim().uppercase()
        if (ticker.isEmpty()) continue
        list.add(
          WatchedSymbol(
            ticker = ticker,
            companyName = obj.optString("companyName").ifBlank { ticker },
            shortTag = obj.optString("shortTag").ifBlank { if (defaultCrypto) "Crypto" else "Equity" },
            defaultExchange = obj.optString("defaultExchange").ifBlank { if (defaultCrypto) "Crypto 24/7" else "US Market" },
            isCustom = obj.optBoolean("isCustom", true),
            isCrypto = obj.optBoolean("isCrypto", defaultCrypto),
          )
        )
      }
      list.ifEmpty { defaults }
    }.getOrDefault(defaults)
  }

  private fun saveList(key: String, symbols: List<WatchedSymbol>) {
    val array = JSONArray()
    symbols.forEach { sym ->
      val obj = JSONObject().apply {
        put("ticker", sym.ticker.uppercase())
        put("companyName", sym.companyName)
        put("shortTag", sym.shortTag)
        put("defaultExchange", sym.defaultExchange)
        put("isCustom", sym.isCustom)
        put("isCrypto", sym.isCrypto)
      }
      array.put(obj)
    }
    prefs.edit().putString(key, array.toString()).apply()
  }

  companion object {
    private const val PREFS_NAME = "pulsedesk_watchlist_prefs"
    private const val KEY_WATCHLIST = "saved_watchlist_json"
    private const val KEY_CRYPTO_WATCHLIST = "saved_crypto_watchlist_json"
    private const val KEY_SIGNALS_CLEARED_AT_SEC = "signals_cleared_at_sec"
    private const val KEY_DISMISSED_SIGNAL_IDS = "dismissed_signal_ids"
    private const val KEY_CHART_SIGNALS_CLEARED_AT_MAP = "chart_signals_cleared_at_map_json"
    private const val KEY_DISMISSED_CHART_SIGNAL_IDS = "dismissed_chart_signal_ids"
    private const val KEY_CRYPTO_SIGNALS_CLEARED_AT_MAP = "crypto_signals_cleared_at_map_json"
    private const val KEY_DISMISSED_CRYPTO_SIGNAL_IDS = "dismissed_crypto_signal_ids"
    private const val KEY_CHART_OVERLAYS = "chart_overlays_json"
    private const val KEY_SIGNAL_CONFIG = "signal_config_json"
    private const val KEY_CHART_DARK_THEME = "chart_dark_theme_enabled"
    private const val MAX_DISMISSED_SIGNAL_IDS = 500
  }
}
