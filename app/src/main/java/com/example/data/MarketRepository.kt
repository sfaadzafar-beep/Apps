package com.example.data

import com.example.domain.BlackScholesCalculator
import com.example.domain.TechnicalSignalEngine
import com.example.model.CandlePoint
import com.example.model.ChartRange
import com.example.model.OptionContract
import com.example.model.OptionSide
import com.example.model.OptionsChainState
import com.example.model.SignalConfig
import com.example.model.TickerSnapshot
import com.example.model.TopOfBookQuote
import com.example.model.WatchedSymbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException

class MarketRepository(
  private val primary: YahooFinanceService = MarketDataClient.primaryService,
  private val fallback: YahooFinanceService = MarketDataClient.fallbackService,
) {

  suspend fun fetchTickerSnapshot(
    watched: WatchedSymbol,
    range: ChartRange,
    includePrePost: Boolean,
    signalConfig: SignalConfig,
  ): Result<TickerSnapshot> = withContext(Dispatchers.IO) {
    val response = try {
      primary.getChart(
        symbol = watched.ticker,
        range = range.queryRange,
        interval = range.queryInterval,
        includePrePost = includePrePost,
      )
    } catch (primaryError: Throwable) {
      try {
        fallback.getChart(
          symbol = watched.ticker,
          range = range.queryRange,
          interval = range.queryInterval,
          includePrePost = includePrePost,
        )
      } catch (fallbackError: Throwable) {
        return@withContext Result.failure(fallbackError.ifBlankMessage(primaryError))
      }
    }

    val errorDesc = response.chart?.error?.description
    val chartResult = response.chart?.result?.firstOrNull()
    if (chartResult == null) {
      return@withContext Result.failure(
        IOException(errorDesc ?: "No live market data returned for ${watched.ticker}.")
      )
    }

    val meta = chartResult.meta
    val timestamps = chartResult.timestamp.orEmpty()
    val quote = chartResult.indicators?.quote?.firstOrNull()

    val rawCandles = mutableListOf<CandlePoint>()
    var lastValidClose: Double? = null

    for (i in timestamps.indices) {
      val ts = timestamps[i] ?: continue
      val close = quote?.close?.getOrNull(i) ?: continue
      if (close.isNaN() || close <= 0.0) continue

      val open = quote.open?.getOrNull(i)?.takeIf { !it.isNaN() && it > 0.0 } ?: lastValidClose ?: close
      val high = quote.high?.getOrNull(i)?.takeIf { !it.isNaN() && it > 0.0 } ?: maxOf(open, close)
      val low = quote.low?.getOrNull(i)?.takeIf { !it.isNaN() && it > 0.0 } ?: minOf(open, close)
      val vol = quote.volume?.getOrNull(i)?.coerceAtLeast(0L) ?: 0L

      rawCandles.add(
        CandlePoint(
          timestampSec = ts,
          open = open,
          high = maxOf(high, open, close),
          low = minOf(low, open, close),
          close = close,
          volume = vol,
        )
      )
      lastValidClose = close
    }

    val scopedCandles = range.lookbackDays?.let { days ->
      val latestTs = rawCandles.lastOrNull()?.timestampSec ?: return@let rawCandles
      val cutoffSec = latestTs - (days * 86_400L)
      rawCandles.filter { it.timestampSec >= cutoffSec }.ifEmpty { rawCandles }
    } ?: rawCandles

    val analysis = TechnicalSignalEngine.analyze(
      symbol = watched.ticker,
      rawCandles = scopedCandles,
      config = signalConfig,
    )

    val latestClose = rawCandles.lastOrNull()?.close ?: 0.0
    val lastPrice = when {
      includePrePost && rawCandles.isNotEmpty() -> latestClose
      meta?.regularMarketPrice != null && meta.regularMarketPrice > 0.0 -> meta.regularMarketPrice
      else -> latestClose
    }
    val previousClose = meta?.previousClose
      ?: meta?.chartPreviousClose
      ?: rawCandles.firstOrNull()?.open
      ?: lastPrice

    val change = lastPrice - previousClose
    val changePct = if (previousClose > 0.0) (change / previousClose) * 100.0 else 0.0
    val dayOpen = rawCandles.firstOrNull()?.open ?: lastPrice
    val dayHigh = meta?.regularMarketDayHigh?.takeIf { it > 0.0 }
      ?: rawCandles.maxOfOrNull { it.high }
      ?: lastPrice
    val dayLow = meta?.regularMarketDayLow?.takeIf { it > 0.0 }
      ?: rawCandles.minOfOrNull { it.low }
      ?: lastPrice
    val totalVol = meta?.regularMarketVolume?.takeIf { it > 0L }
      ?: rawCandles.sumOf { it.volume }

    val exchangeLabel = if (watched.isCrypto) {
      watched.defaultExchange.ifBlank { "Crypto 24/7" }
    } else {
      mapExchangeName(meta?.fullExchangeName ?: meta?.exchangeName, watched.defaultExchange)
    }
    val marketState = if (watched.isCrypto) {
      "24/7"
    } else {
      meta?.marketState?.uppercase()?.ifBlank { "REGULAR" }
        ?: inferMarketState(meta?.regularMarketTime)
    }

    val snapshot = TickerSnapshot(
      watched = watched,
      displayName = meta?.shortName?.takeIf { it.isNotBlank() }
        ?: meta?.longName?.takeIf { it.isNotBlank() }
        ?: watched.companyName,
      exchangeName = exchangeLabel,
      marketState = marketState,
      currency = meta?.currency ?: "USD",
      lastPrice = lastPrice,
      previousClose = previousClose,
      openPrice = dayOpen,
      dayHigh = dayHigh,
      dayLow = dayLow,
      volume = totalVol,
      change = change,
      changePercent = changePct,
      lastUpdatedMs = System.currentTimeMillis(),
      isLoading = false,
      hasData = rawCandles.isNotEmpty() || lastPrice > 0.0,
      errorMessage = null,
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

    Result.success(snapshot)
  }

  suspend fun fetchOptionsChain(
    watched: WatchedSymbol,
    expirationDateSec: Long?,
    fallbackSpotPrice: Double,
  ): Result<OptionsChainState> = withContext(Dispatchers.IO) {
    val response = try {
      YahooOptionsClient.fetchOptionsWithCrumb(
        symbol = watched.ticker,
        expirationDateSec = expirationDateSec,
      )
    } catch (e: Throwable) {
      return@withContext Result.failure(e)
    }

    val errorDesc = response.optionChain?.error?.description
    val result = response.optionChain?.result?.firstOrNull()
    if (result == null) {
      return@withContext Result.failure(
        IOException(errorDesc ?: "No options chain returned for ${watched.ticker}.")
      )
    }

    val quote = result.quote
    val spot = quote?.regularMarketPrice?.takeIf { it > 0.0 } ?: fallbackSpotPrice
    val block = result.options?.firstOrNull()
    val expDates = result.expirationDates.orEmpty()
    val activeExp = block?.expirationDate ?: expirationDateSec ?: expDates.firstOrNull()
    val nowSec = System.currentTimeMillis() / 1000L

    val calls = block?.calls.orEmpty().mapNotNull { dto ->
      mapOptionDto(dto, OptionSide.CALL, spot, activeExp ?: 0L, nowSec)
    }.sortedBy { it.strike }

    val puts = block?.puts.orEmpty().mapNotNull { dto ->
      mapOptionDto(dto, OptionSide.PUT, spot, activeExp ?: 0L, nowSec)
    }.sortedBy { it.strike }

    val topOfBook = TopOfBookQuote(
      bid = quote?.bid?.takeIf { it > 0.0 },
      bidSize = quote?.bidSize?.takeIf { it >= 0L },
      ask = quote?.ask?.takeIf { it > 0.0 },
      askSize = quote?.askSize?.takeIf { it >= 0L },
      lastPrice = quote?.regularMarketPrice?.takeIf { it > 0.0 },
      quoteTimeSec = quote?.regularMarketTime,
    )

    Result.success(
      OptionsChainState(
        symbol = watched,
        underlyingPrice = spot,
        expirationDates = expDates,
        selectedExpiration = activeExp,
        calls = calls,
        puts = puts,
        topOfBook = topOfBook,
        isLoading = false,
        errorMessage = null,
        lastUpdatedMs = System.currentTimeMillis(),
      )
    )
  }

  private fun mapOptionDto(
    dto: YahooOptionContractDto,
    side: OptionSide,
    spot: Double,
    fallbackExp: Long,
    nowSec: Long,
  ): OptionContract? {
    val strike = dto.strike ?: return null
    val exp = dto.expiration ?: fallbackExp
    val iv = dto.impliedVolatility ?: 0.0
    val bsDelta = BlackScholesCalculator.delta(
      side = side,
      spotPrice = spot,
      strike = strike,
      expirationSec = exp,
      impliedVolatility = iv,
      nowSec = nowSec,
    )
    return OptionContract(
      contractSymbol = dto.contractSymbol.orEmpty(),
      side = side,
      strike = strike,
      expirationSec = exp,
      lastPrice = dto.lastPrice ?: 0.0,
      bid = dto.bid ?: 0.0,
      ask = dto.ask ?: 0.0,
      change = dto.change ?: 0.0,
      percentChange = dto.percentChange ?: 0.0,
      volume = dto.volume ?: 0L,
      openInterest = dto.openInterest ?: 0L,
      impliedVolatility = iv,
      delta = bsDelta,
      inTheMoney = dto.inTheMoney ?: false,
    )
  }

  suspend fun searchSymbols(query: String): Result<List<com.example.model.SymbolSearchResult>> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

      val response = try {
        primary.searchSymbols(query = trimmed)
      } catch (primaryError: Throwable) {
        try {
          fallback.searchSymbols(query = trimmed)
        } catch (fallbackError: Throwable) {
          return@withContext Result.failure(fallbackError.ifBlankMessage(primaryError))
        }
      }

      val mapped = response.quotes.orEmpty()
        .mapNotNull { dto ->
          val sym = dto.symbol?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val type = dto.quoteType?.uppercase().orEmpty()
          // Focus on tradable equities, ETFs, and indices; skip irrelevant futures/options contracts
          if (type.isNotEmpty() && type !in setOf("EQUITY", "ETF", "INDEX", "MUTUALFUND", "CRYPTOCURRENCY")) {
            return@mapNotNull null
          }
          val name = dto.shortName?.takeIf { it.isNotBlank() }
            ?: dto.longName?.takeIf { it.isNotBlank() }
            ?: sym
          val exch = mapExchangeName(dto.exchangeDisplay ?: dto.exchange, "Market")
          com.example.model.SymbolSearchResult(
            ticker = sym,
            companyName = name,
            exchange = exch,
            quoteType = type.ifBlank { "EQUITY" },
          )
        }
        .distinctBy { it.ticker }

      Result.success(mapped)
    }

  suspend fun fetchMarketNews(
    watchlist: List<WatchedSymbol>,
    cryptoWatchlist: List<WatchedSymbol> = emptyList(),
  ): Result<List<com.example.model.NewsArticle>> = withContext(Dispatchers.IO) {
    val queries = buildList {
      watchlist.forEach { add(it.ticker) }
      cryptoWatchlist.take(4).forEach { add(it.ticker) }
      add("stock market Fed CPI earnings")
      add("Federal Reserve Powell interest rates stocks")
      add("White House tariffs Treasury Congress stock market")
      add("SEC DOJ FTC antitrust FDA stocks")
      add("Bitcoin Ethereum cryptocurrency price")
      add("crypto ETF SEC Binance Coinbase regulation")
      add("crypto market surge crash liquidation whale")
    }

    val allResponses = coroutineScope {
      queries.map { q ->
        async {
          runCatching {
            primary.searchSymbols(query = q, quotesCount = 0, newsCount = 10)
          }.recoverCatching {
            fallback.searchSymbols(query = q, quotesCount = 0, newsCount = 10)
          }.getOrNull()?.news.orEmpty().map { q to it }
        }
      }.awaitAll()
    }.flatten()

    if (allResponses.isEmpty()) {
      return@withContext Result.failure(IOException("Unable to load live market headlines right now."))
    }

    val byId = linkedMapOf<String, com.example.model.NewsArticle>()
    allResponses.forEach { (sourceQuery, dto) ->
      val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
      val link = dto.link?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return@forEach
      val id = dto.uuid?.takeIf { it.isNotBlank() } ?: link
      val related = buildSet {
        dto.relatedTickers.orEmpty().forEach { t ->
          val clean = t.trim().uppercase()
          if (clean.isNotEmpty()) add(clean)
        }
        if (sourceQuery.matches(Regex("^[A-Z0-9.\\-]{1,10}$"))) {
          add(sourceQuery)
        }
      }.toList()

      val govRelated = isGovStockNews(title) ||
        sourceQuery.startsWith("Federal Reserve") ||
        sourceQuery.startsWith("White House") ||
        sourceQuery.startsWith("SEC DOJ")
      val directPriceImpact = govRelated && isDirectGovPriceImpact(title)

      val cryptoTickerSet = cryptoWatchlist.map { it.ticker.uppercase() }.toSet()
      val cryptoRelated = isCryptoNews(title) ||
        sourceQuery.startsWith("Bitcoin Ethereum") ||
        sourceQuery.startsWith("crypto ETF") ||
        sourceQuery.startsWith("crypto market") ||
        sourceQuery.uppercase() in cryptoTickerSet ||
        related.any { it.endsWith("-USD") || it in cryptoTickerSet }
      val cryptoDirectPriceImpact = cryptoRelated && isDirectCryptoPriceImpact(title)

      val existing = byId[id]
      if (existing != null) {
        val mergedTickers = (existing.relatedTickers + related).distinct()
        byId[id] = existing.copy(
          relatedTickers = mergedTickers,
          isGovRelated = existing.isGovRelated || govRelated,
          isDirectPriceImpact = existing.isDirectPriceImpact || directPriceImpact,
          isCryptoRelated = existing.isCryptoRelated || cryptoRelated,
          isCryptoDirectPriceImpact = existing.isCryptoDirectPriceImpact || cryptoDirectPriceImpact,
        )
      } else {
        byId[id] = com.example.model.NewsArticle(
          id = id,
          title = title,
          publisher = dto.publisher?.takeIf { it.isNotBlank() } ?: "Market News",
          url = link,
          publishedSec = dto.providerPublishTime ?: 0L,
          relatedTickers = related,
          impactTag = classifyNewsImpact(title),
          isGovRelated = govRelated,
          isDirectPriceImpact = directPriceImpact,
          isCryptoRelated = cryptoRelated,
          isCryptoDirectPriceImpact = cryptoDirectPriceImpact,
        )
      }
    }

    val sorted = byId.values.sortedByDescending { it.publishedSec }
    Result.success(sorted)
  }

  suspend fun fetchEarningsCalendar(
    watchlist: List<WatchedSymbol>,
  ): Result<List<com.example.model.EarningsEvent>> = withContext(Dispatchers.IO) {
    if (watchlist.isEmpty()) return@withContext Result.success(emptyList())

    val results = coroutineScope {
      watchlist.map { watched ->
        async {
          runCatching {
            val resp = YahooOptionsClient.fetchEarningsSummaryWithCrumb(watched.ticker)
            val summary = resp.quoteSummary?.result?.firstOrNull() ?: return@runCatching null
            val cal = summary.calendarEvents
            val earn = cal?.earnings
            val hist = summary.earningsHistory?.history.orEmpty()
              .sortedByDescending { it.quarter?.raw ?: 0.0 }
              .take(4)
              .map { item ->
                com.example.model.EarningsQuarterResult(
                  quarterLabel = item.quarter?.fmt?.takeIf { it.isNotBlank() } ?: item.period.orEmpty(),
                  periodEndSec = item.quarter?.raw?.toLong() ?: 0L,
                  epsEstimate = item.epsEstimate?.raw,
                  epsActual = item.epsActual?.raw,
                  surprisePercent = item.surprisePercent?.raw?.let { it * 100.0 },
                )
              }

            val dates = earn?.earningsDate.orEmpty().mapNotNull { it.raw?.toLong() }.filter { it > 0L }
            val nextDate = dates.firstOrNull()
            val endDate = if (dates.size > 1) dates.last() else null
            val hasMeaningfulData = nextDate != null || earn?.earningsAverage?.raw != null || hist.isNotEmpty()
            if (!hasMeaningfulData) return@runCatching null

            com.example.model.EarningsEvent(
              symbol = watched.ticker,
              companyName = watched.companyName,
              nextEarningsDateSec = nextDate,
              nextEarningsEndDateSec = endDate,
              isDateRange = endDate != null && endDate != nextDate,
              epsEstimateAvg = earn?.earningsAverage?.raw,
              epsEstimateLow = earn?.earningsLow?.raw,
              epsEstimateHigh = earn?.earningsHigh?.raw,
              revenueEstimateAvg = earn?.revenueAverage?.raw,
              revenueEstimateLow = earn?.revenueLow?.raw,
              revenueEstimateHigh = earn?.revenueHigh?.raw,
              exDividendDateSec = cal?.exDividendDate?.raw?.toLong()?.takeIf { it > 0L },
              history = hist,
            )
          }
        }
      }.awaitAll()
    }

    val allFailed = results.all { it.isFailure }
    if (allFailed) {
      val firstErr = results.firstNotNullOfOrNull { it.exceptionOrNull() }
      return@withContext Result.failure(firstErr ?: IOException("Unable to fetch earnings calendar."))
    }

    val events = results
      .mapNotNull { it.getOrNull() }
      .sortedWith(compareBy<com.example.model.EarningsEvent> { it.nextEarningsDateSec ?: Long.MAX_VALUE }.thenBy { it.symbol })

    Result.success(events)
  }

  private fun classifyNewsImpact(title: String): com.example.model.NewsImpactTag {
    val lower = title.lowercase()
    return when {
      listOf("earnings", "eps", "quarterly", "q1 ", "q2 ", "q3 ", "q4 ", "revenue", "guidance", "outlook", "profit", "beat", "miss")
        .any { lower.contains(it) } -> com.example.model.NewsImpactTag.EARNINGS

      listOf("fed ", "federal reserve", "powell", "cpi", "inflation", "interest rate", "rate cut", "rate hike", "payroll", "jobs", "gdp", "treasury", "tariff", "fomc")
        .any { lower.contains(it) } -> com.example.model.NewsImpactTag.MACRO

      listOf("upgrade", "downgrade", "price target", "analyst", "outperform", "buy rating", "sell rating", "wall street", "initiates")
        .any { lower.contains(it) } -> com.example.model.NewsImpactTag.ANALYST

      listOf("acquisition", "acquire", "merger", "ipo", "split", "buyback", "dividend", "lawsuit", "antitrust", "fda", "launch", "deal", "chip", "ai ")
        .any { lower.contains(it) } -> com.example.model.NewsImpactTag.CATALYST

      else -> com.example.model.NewsImpactTag.MARKET
    }
  }

  private fun isGovStockNews(title: String): Boolean {
    val lower = title.lowercase()
    val govKeywords = listOf(
      "federal reserve", "fed ", "fed's", "fomc", "powell", "white house",
      "trump", "biden", "president", "administration", "congress", "senate",
      "house bill", "capitol", "federal", "u.s. government", "government",
      "treasury", "bessent", "yellen", "tariff", "trade war", "trade deal",
      "sanction", "export control", "export curb", "commerce dept", "pentagon",
      "defense contract", "sec ", "sec'", "doj", "justice dept", "ftc", "fda",
      "antitrust", "regulat", "subsid", "chips act", "shutdown", "debt ceiling",
      "fiscal", "stimulus", "interest rate", "rate cut", "rate hike", "cpi",
      "inflation report", "payroll", "jobs report", "gdp", "supreme court",
      "executive order", "tax bill", "tax cut",
    )
    return govKeywords.any { lower.contains(it) }
  }

  private fun isDirectGovPriceImpact(title: String): Boolean {
    val lower = title.lowercase()
    val impactKeywords = listOf(
      "plunge", "surge", "tumble", "drop", "fall", "soar", "rall", "spike",
      "sink", "slump", "tank", "jump", "slide", "wipe", "sell-off", "selloff",
      "crash", "shock", "plummet", "climb", "boost", "hammer", "hit ", "hits ",
      "send", "push", "drag", "lift", "tariff", "rate cut", "rate hike",
      "holds rates", "ban ", "bans ", "banned", "curb", "restrict", "block",
      "approv", "reject", "fine ", "fined", "penalty", "subpoena", "probe",
      "investig", "lawsuit", "sues ", "sued", "charges", "halt", "suspend",
      "award", "contract", "cut guidance", "warning", "downgrade", "upgrade",
      "%", "billion", "trillion", "stock", "shares", "nasdaq", "s&p", "dow",
      "market", "treasury yield",
    )
    return impactKeywords.any { lower.contains(it) }
  }

  private fun isCryptoNews(title: String): Boolean {
    val lower = title.lowercase()
    val cryptoKeywords = listOf(
      "bitcoin", "btc", "ethereum", "eth ", "ether ", "solana", "sol ", "xrp",
      "ripple", "dogecoin", "doge", "crypto", "cryptocurrency", "altcoin",
      "stablecoin", "usdt", "usdc", "tether", "defi", "blockchain", "binance",
      "coinbase", "kraken", "memecoin", "meme coin", "halving", "mining",
      "web3", "cardano", "avalanche", "avax", "chainlink", "litecoin",
      "polkadot", "shiba", "bnb", "bitfinex", "okx", "microstrategy",
      "strategy buys", "spot etf", "bitcoin etf", "ether etf", "crypto etf",
    )
    return cryptoKeywords.any { lower.contains(it) }
  }

  private fun isDirectCryptoPriceImpact(title: String): Boolean {
    val lower = title.lowercase()
    val impactKeywords = listOf(
      "plunge", "surge", "tumble", "drop", "fall", "soar", "rall", "spike",
      "sink", "slump", "tank", "jump", "slide", "wipe", "sell-off", "selloff",
      "crash", "shock", "plummet", "climb", "boost", "hammer", "hit ", "hits ",
      "send", "push", "drag", "lift", "liquidat", "hack", "exploit", "breach",
      "theft", "stolen", "drain", "sec ", "sec'", "etf", "approv", "reject",
      "ban ", "bans ", "banned", "curb", "restrict", "block", "lawsuit",
      "sues ", "sued", "charges", "fine ", "fined", "penalty", "subpoena",
      "probe", "investig", "delist", "suspend", "halt", "whale", "inflow",
      "outflow", "record high", "all-time high", "ath", "halving", "breakout",
      "breakdown", "below $", "above $", "tariff", "rate cut", "rate hike",
      "fed ", "federal reserve", "trump", "treasury", "reserve", "%",
      "billion", "trillion", "price", "market cap",
    )
    return impactKeywords.any { lower.contains(it) }
  }

  private fun mapExchangeName(raw: String?, fallback: String): String {
    if (raw.isNullOrBlank()) return fallback
    return when (raw.uppercase()) {
      "NMS", "NGM", "NCM", "NASDAQGS", "NASDAQGM", "NASDAQCM" -> "NASDAQ"
      "PCX", "ASE", "ARCX" -> "NYSE Arca"
      "NYQ", "NYSE" -> "NYSE"
      "BTS", "BATS" -> "Cboe BZX"
      else -> raw
    }
  }

  private fun inferMarketState(regularMarketTime: Long?): String {
    if (regularMarketTime == null || regularMarketTime <= 0L) return "MARKET"
    val ageSec = (System.currentTimeMillis() / 1000L) - regularMarketTime
    return if (ageSec in -300..900) "LIVE" else "EXTENDED"
  }

  suspend fun fetchCryptoFearGreed(): Result<com.example.model.FearGreedState> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resp = CryptoSentimentClient.service.getFearGreed(limit = 8)
        val entries = resp.data.orEmpty().mapNotNull { dto ->
          val value = dto.value?.trim()?.toIntOrNull() ?: return@mapNotNull null
          val classification = dto.valueClassification?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
          val ts = dto.timestamp?.trim()?.toLongOrNull() ?: 0L
          com.example.model.FearGreedEntry(
            value = value.coerceIn(0, 100),
            classification = classification,
            timestampSec = ts,
          )
        }
        if (entries.isEmpty()) {
          throw IOException("Crypto Fear & Greed Index returned no data.")
        }
        com.example.model.FearGreedState(
          current = entries.firstOrNull(),
          yesterday = entries.getOrNull(1),
          lastWeek = entries.getOrNull(7) ?: entries.lastOrNull()?.takeIf { entries.size > 2 },
          sourceName = "Alternative.me",
          isLoading = false,
          errorMessage = null,
          lastUpdatedMs = System.currentTimeMillis(),
        )
      }
    }

  suspend fun fetchStockFearGreed(): Result<com.example.model.FearGreedState> =
    withContext(Dispatchers.IO) {
      val nowMs = System.currentTimeMillis()
      val nowSec = nowMs / 1000L

      // Primary: CNN Business official Fear & Greed Index JSON feed
      val cnn = runCatching { StockSentimentClient.cnnService.getFearGreed().fearAndGreed }.getOrNull()
      val cnnScore = cnn?.score?.takeIf { it.isFinite() }
      if (cnnScore != null) {
        val currentVal = kotlin.math.round(cnnScore).toInt().coerceIn(0, 100)
        val ratingLabel = formatStockFearGreedLabel(cnn.rating, currentVal)
        fun entryFrom(raw: Double?): com.example.model.FearGreedEntry? {
          val d = raw?.takeIf { it.isFinite() } ?: return null
          val v = kotlin.math.round(d).toInt().coerceIn(0, 100)
          return com.example.model.FearGreedEntry(
            value = v,
            classification = classifyFearGreed(v),
            timestampSec = nowSec,
          )
        }
        return@withContext Result.success(
          com.example.model.FearGreedState(
            current = com.example.model.FearGreedEntry(
              value = currentVal,
              classification = ratingLabel,
              timestampSec = nowSec,
            ),
            yesterday = entryFrom(cnn.previousClose),
            lastWeek = entryFrom(cnn.previous1Week),
            lastMonth = entryFrom(cnn.previous1Month),
            sourceName = "CNN Business",
            isLoading = false,
            errorMessage = null,
            lastUpdatedMs = nowMs,
          )
        )
      }

      // Fallback: real Yahoo Finance US market composite (^VIX, ^GSPC vs 125d MA, SPY vs TLT, HYG vs IEF)
      val (vixSeries, spxSeries, spySeries, tltSeries, hygSeries, iefSeries) = coroutineScope {
        val vix = async { fetchDailyClosesList("^VIX", "6mo") }
        val spx = async { fetchDailyClosesList("^GSPC", "1y") }
        val spy = async { fetchDailyClosesList("SPY", "3mo") }
        val tlt = async { fetchDailyClosesList("TLT", "3mo") }
        val hyg = async { fetchDailyClosesList("HYG", "3mo") }
        val ief = async { fetchDailyClosesList("IEF", "3mo") }
        StockCompositeInputs(
          vix = vix.await(),
          spx = spx.await(),
          spy = spy.await(),
          tlt = tlt.await(),
          hyg = hyg.await(),
          ief = ief.await(),
        )
      }

      fun compositeScoreAt(offsetFromEnd: Int): Int? {
        val pillars = mutableListOf<Double>()

        // 1. Volatility (VIX level + vs 50d average)
        val vixIdx = vixSeries.lastIndex - offsetFromEnd
        if (vixIdx >= 0 && vixSeries.size > vixIdx) {
          val vixNow = vixSeries[vixIdx]
          val start = (vixIdx - 49).coerceAtLeast(0)
          val vixAvg = vixSeries.subList(start, vixIdx + 1).average()
          val levelScore = ((35.0 - vixNow) / (35.0 - 12.0)) * 100.0
          val relScore = if (vixAvg > 0.0) 50.0 + ((vixAvg - vixNow) / vixAvg) * 120.0 else levelScore
          pillars.add((levelScore * 0.55 + relScore * 0.45).coerceIn(0.0, 100.0))
        }

        // 2. S&P 500 Momentum (^GSPC vs 125d MA)
        val spxIdx = spxSeries.lastIndex - offsetFromEnd
        if (spxIdx >= 30 && spxSeries.size > spxIdx) {
          val spxNow = spxSeries[spxIdx]
          val start = (spxIdx - 124).coerceAtLeast(0)
          val ma125 = spxSeries.subList(start, spxIdx + 1).average()
          if (ma125 > 0.0) {
            val pctAbove = ((spxNow / ma125) - 1.0) * 100.0
            pillars.add((50.0 + pctAbove * 6.0).coerceIn(0.0, 100.0))
          }
        }

        // 3. Safe Haven Demand (SPY vs TLT 20-trading-day spread)
        val spyIdx = spySeries.lastIndex - offsetFromEnd
        val tltIdx = tltSeries.lastIndex - offsetFromEnd
        if (spyIdx >= 20 && tltIdx >= 20) {
          val spyRet = (spySeries[spyIdx] / spySeries[spyIdx - 20] - 1.0) * 100.0
          val tltRet = (tltSeries[tltIdx] / tltSeries[tltIdx - 20] - 1.0) * 100.0
          pillars.add((50.0 + (spyRet - tltRet) * 5.0).coerceIn(0.0, 100.0))
        }

        // 4. Junk Bond Demand (HYG vs IEF 20-trading-day spread)
        val hygIdx = hygSeries.lastIndex - offsetFromEnd
        val iefIdx = iefSeries.lastIndex - offsetFromEnd
        if (hygIdx >= 20 && iefIdx >= 20) {
          val hygRet = (hygSeries[hygIdx] / hygSeries[hygIdx - 20] - 1.0) * 100.0
          val iefRet = (iefSeries[iefIdx] / iefSeries[iefIdx - 20] - 1.0) * 100.0
          pillars.add((50.0 + (hygRet - iefRet) * 10.0).coerceIn(0.0, 100.0))
        }

        return if (pillars.isNotEmpty()) kotlin.math.round(pillars.average()).toInt().coerceIn(0, 100) else null
      }

      val nowScore = compositeScoreAt(0)
        ?: return@withContext Result.failure(IOException("Unable to load Stock Fear & Greed Index right now."))

      fun makeEntry(score: Int?): com.example.model.FearGreedEntry? =
        score?.let {
          com.example.model.FearGreedEntry(
            value = it,
            classification = classifyFearGreed(it),
            timestampSec = nowSec,
          )
        }

      Result.success(
        com.example.model.FearGreedState(
          current = makeEntry(nowScore),
          yesterday = makeEntry(compositeScoreAt(1)),
          lastWeek = makeEntry(compositeScoreAt(5)),
          lastMonth = makeEntry(compositeScoreAt(21)),
          sourceName = "Market Composite (VIX • S&P • Bonds)",
          isLoading = false,
          errorMessage = null,
          lastUpdatedMs = nowMs,
        )
      )
    }

  private data class StockCompositeInputs(
    val vix: List<Double>,
    val spx: List<Double>,
    val spy: List<Double>,
    val tlt: List<Double>,
    val hyg: List<Double>,
    val ief: List<Double>,
  )

  private suspend fun fetchDailyClosesList(symbol: String, range: String): List<Double> {
    val resp = runCatching {
      primary.getChart(symbol = symbol, range = range, interval = "1d", includePrePost = false)
    }.recoverCatching {
      fallback.getChart(symbol = symbol, range = range, interval = "1d", includePrePost = false)
    }.getOrNull() ?: return emptyList()
    val closes = resp.chart?.result?.firstOrNull()?.indicators?.quote?.firstOrNull()?.close.orEmpty()
    return closes.filterNotNull().filter { it > 0.0 && it.isFinite() }
  }

  private fun formatStockFearGreedLabel(rawRating: String?, score: Int): String {
    val cleaned = rawRating?.trim()?.takeIf { it.isNotEmpty() } ?: return classifyFearGreed(score)
    return cleaned.split(" ", "_")
      .filter { it.isNotBlank() }
      .joinToString(" ") { part ->
        part.lowercase().replaceFirstChar { ch -> ch.uppercase() }
      }
  }

  private fun classifyFearGreed(value: Int): String = when {
    value <= 24 -> "Extreme Fear"
    value <= 44 -> "Fear"
    value <= 54 -> "Neutral"
    value <= 74 -> "Greed"
    else -> "Extreme Greed"
  }

  suspend fun fetchCryptoMacroMetrics(): Result<Pair<com.example.model.AltcoinSeasonState, com.example.model.BtcDominanceState>> =
    withContext(Dispatchers.IO) {
      val altSymbols = listOf(
        "ETH-USD", "XRP-USD", "SOL-USD", "BNB-USD", "DOGE-USD",
        "ADA-USD", "TRX-USD", "AVAX-USD", "LINK-USD", "DOT-USD",
        "LTC-USD", "BCH-USD", "XLM-USD", "HBAR-USD", "SHIB-USD",
        "NEAR-USD", "ICP-USD", "ETC-USD", "AAVE-USD", "ATOM-USD",
      )

      val (btcCloses, altClosesBySymbol, globalSnap) = coroutineScope {
        val btcDeferred = async { fetchDailyClosesMap("BTC-USD", "6mo") }
        val altsDeferred = altSymbols.map { sym ->
          async { sym to fetchDailyClosesMap(sym, "6mo") }
        }
        val globalDeferred = async { fetchGlobalDominance() }
        Triple(
          btcDeferred.await(),
          altsDeferred.awaitAll().toMap().filterValues { it.size >= 95 },
          globalDeferred.await(),
        )
      }

      val nowMs = System.currentTimeMillis()
      val btcTimeline = btcCloses.entries.sortedBy { it.key }
      if (btcTimeline.size < 95 && globalSnap == null) {
        return@withContext Result.failure(IOException("Unable to load crypto market breadth or dominance data."))
      }

      // 1. Compute rolling 90-day Altcoin Season Index & history from real daily closes
      val altSeasonState = if (btcTimeline.size >= 95 && altClosesBySymbol.isNotEmpty()) {
        val altSortedDays = altClosesBySymbol.mapValues { (_, map) -> map.entries.sortedBy { it.key } }
        fun closestClose(series: List<Map.Entry<Long, Double>>, targetDay: Long): Double? {
          if (series.isEmpty()) return null
          var best: Map.Entry<Long, Double>? = null
          var bestDiff = Long.MAX_VALUE
          for (entry in series) {
            val diff = kotlin.math.abs(entry.key - targetDay)
            if (diff < bestDiff) {
              bestDiff = diff
              best = entry
            }
          }
          // Require within 2 calendar days
          return if (best != null && bestDiff <= 2L) best.value else null
        }

        val lookbackDays = 90L
        val historyPoints = mutableListOf<com.example.model.IndexPoint>()
        var latestOutperforming = 0
        var latestTotal = 0
        var latestBtcRet = 0.0
        val latestPerformances = mutableListOf<com.example.model.AltcoinPerformance>()

        val latestBtcDay = btcTimeline.last().key
        val startDay = latestBtcDay - 89L // up to ~90 daily history points

        btcTimeline.forEachIndexed { idx, (dayKey, btcCloseNow) ->
          if (dayKey < startDay) return@forEachIndexed
          val btcClose90 = closestClose(btcTimeline, dayKey - lookbackDays) ?: return@forEachIndexed
          if (btcClose90 <= 0.0) return@forEachIndexed
          val btcRet = ((btcCloseNow / btcClose90) - 1.0) * 100.0
          val isLatest = idx == btcTimeline.lastIndex

          var outCount = 0
          var validCount = 0
          altSortedDays.forEach { (sym, series) ->
            val nowClose = closestClose(series, dayKey) ?: return@forEach
            val prevClose = closestClose(series, dayKey - lookbackDays) ?: return@forEach
            if (prevClose <= 0.0) return@forEach
            val altRet = ((nowClose / prevClose) - 1.0) * 100.0
            val beats = altRet > btcRet
            validCount++
            if (beats) outCount++
            if (isLatest) {
              latestPerformances.add(
                com.example.model.AltcoinPerformance(
                  symbol = sym,
                  return90dPct = altRet,
                  beatsBtc = beats,
                )
              )
            }
          }

          if (validCount >= 5) {
            val idxVal = (outCount.toDouble() / validCount.toDouble()) * 100.0
            historyPoints.add(
              com.example.model.IndexPoint(
                timestampSec = dayKey * 86_400L,
                value = idxVal,
              )
            )
            if (isLatest) {
              latestOutperforming = outCount
              latestTotal = validCount
              latestBtcRet = btcRet
            }
          }
        }

        val finalScore = historyPoints.lastOrNull()?.value?.let { kotlin.math.round(it).toInt().coerceIn(0, 100) }
        val sortedPerfs = latestPerformances.sortedByDescending { it.return90dPct }
        com.example.model.AltcoinSeasonState(
          index = finalScore,
          outperformingCount = latestOutperforming,
          totalAlts = latestTotal,
          btcReturn90dPct = latestBtcRet,
          history = historyPoints,
          topOutperformers = sortedPerfs.take(4),
          bottomPerformers = sortedPerfs.takeLast(4).reversed(),
          isLoading = false,
          errorMessage = if (finalScore == null) "Not enough 90-day crypto bars available." else null,
          lastUpdatedMs = nowMs,
        )
      } else {
        com.example.model.AltcoinSeasonState(
          isLoading = false,
          errorMessage = "Unable to load 90-day altcoin returns right now.",
        )
      }

      // 2. Compute live BTC Dominance (BTC.D) anchored to CoinGecko/CoinPaprika + 90d relative curve
      val btcDomState = if (globalSnap != null) {
        val d0 = globalSnap.btcDomPct.coerceIn(1.0, 99.0)
        val todayRatio = d0 / (100.0 - d0)
        val domHistory = if (btcTimeline.size >= 10 && altClosesBySymbol.isNotEmpty()) {
          val btcNow = btcTimeline.last().value
          val altNowBySym = altClosesBySymbol.mapValues { (_, m) -> m.maxByOrNull { it.key }?.value ?: 0.0 }
            .filterValues { it > 0.0 }
          val latestDay = btcTimeline.last().key
          btcTimeline
            .filter { it.key >= latestDay - 89L }
            .mapNotNull { (dayKey, btcClose) ->
              if (btcNow <= 0.0 || btcClose <= 0.0) return@mapNotNull null
              val rBtc = btcClose / btcNow
              val altRatios = altNowBySym.mapNotNull { (sym, altNow) ->
                val altClose = altClosesBySymbol[sym]?.get(dayKey)
                  ?: altClosesBySymbol[sym]?.entries?.minByOrNull { kotlin.math.abs(it.key - dayKey) }
                    ?.takeIf { kotlin.math.abs(it.key - dayKey) <= 2L }?.value
                if (altClose != null && altClose > 0.0) altClose / altNow else null
              }
              if (altRatios.size < 4) return@mapNotNull null
              val rAlt = altRatios.average()
              if (rAlt <= 0.0) return@mapNotNull null
              val ratio = todayRatio * (rBtc / rAlt)
              val estDom = (100.0 * (ratio / (1.0 + ratio))).coerceIn(1.0, 99.0)
              com.example.model.IndexPoint(
                timestampSec = dayKey * 86_400L,
                value = estDom,
              )
            }
            .toMutableList()
            .apply {
              if (isNotEmpty()) {
                val last = last()
                set(lastIndex, last.copy(value = d0))
              }
            }
        } else {
          emptyList()
        }

        com.example.model.BtcDominanceState(
          btcDominancePct = d0,
          ethDominancePct = globalSnap.ethDomPct,
          othersPct = (100.0 - d0 - (globalSnap.ethDomPct ?: 0.0)).coerceAtLeast(0.0),
          totalMarketCapUsd = globalSnap.totalCapUsd,
          marketCapChange24hPct = globalSnap.change24hPct,
          sourceName = globalSnap.sourceName,
          history = domHistory,
          isLoading = false,
          errorMessage = null,
          lastUpdatedMs = nowMs,
        )
      } else {
        com.example.model.BtcDominanceState(
          isLoading = false,
          errorMessage = "Unable to load live Bitcoin Dominance right now.",
        )
      }

      Result.success(altSeasonState to btcDomState)
    }

  private data class GlobalDominanceSnapshot(
    val btcDomPct: Double,
    val ethDomPct: Double?,
    val totalCapUsd: Double?,
    val change24hPct: Double?,
    val sourceName: String,
  )

  private suspend fun fetchGlobalDominance(): GlobalDominanceSnapshot? {
    val gecko = runCatching { CryptoSentimentClient.coinGeckoService.getGlobal().data }.getOrNull()
    val geckoBtc = gecko?.marketCapPercentage?.get("btc")
    if (geckoBtc != null && geckoBtc > 0.0) {
      return GlobalDominanceSnapshot(
        btcDomPct = geckoBtc,
        ethDomPct = gecko.marketCapPercentage["eth"],
        totalCapUsd = gecko.totalMarketCap?.get("usd"),
        change24hPct = gecko.marketCapChange24hUsd,
        sourceName = "CoinGecko",
      )
    }
    val paprika = runCatching { CryptoSentimentClient.coinPaprikaService.getGlobal() }.getOrNull()
    val papBtc = paprika?.bitcoinDominancePct
    if (papBtc != null && papBtc > 0.0) {
      return GlobalDominanceSnapshot(
        btcDomPct = papBtc,
        ethDomPct = null,
        totalCapUsd = paprika.marketCapUsd,
        change24hPct = paprika.marketCapChange24h,
        sourceName = "CoinPaprika",
      )
    }
    return null
  }

  private suspend fun fetchDailyClosesMap(symbol: String, range: String): Map<Long, Double> {
    val resp = runCatching {
      primary.getChart(symbol = symbol, range = range, interval = "1d", includePrePost = false)
    }.recoverCatching {
      fallback.getChart(symbol = symbol, range = range, interval = "1d", includePrePost = false)
    }.getOrNull() ?: return emptyMap()
    val result = resp.chart?.result?.firstOrNull() ?: return emptyMap()
    val timestamps = result.timestamp.orEmpty()
    val closes = result.indicators?.quote?.firstOrNull()?.close.orEmpty()
    val n = minOf(timestamps.size, closes.size)
    val map = linkedMapOf<Long, Double>()
    for (i in 0 until n) {
      val ts = timestamps[i] ?: continue
      val close = closes[i] ?: continue
      if (close > 0.0 && close.isFinite()) {
        map[ts / 86_400L] = close
      }
    }
    return map
  }

  suspend fun fetchBullMarketPeakSignals(): Result<com.example.model.BullMarketPeakState> =
    withContext(Dispatchers.IO) {
      val resp = runCatching {
        primary.getChart(symbol = "BTC-USD", range = "5y", interval = "1d", includePrePost = false)
      }.recoverCatching {
        fallback.getChart(symbol = "BTC-USD", range = "5y", interval = "1d", includePrePost = false)
      }.getOrElse { err ->
        return@withContext Result.failure(err)
      }

      val result = resp.chart?.result?.firstOrNull()
        ?: return@withContext Result.failure(IOException("Unable to load 5-year BTC history for peak signals."))

      val timestamps = result.timestamp.orEmpty()
      val quoteCloses = result.indicators?.quote?.firstOrNull()?.close.orEmpty()
      val n = minOf(timestamps.size, quoteCloses.size)
      val bars = ArrayList<Pair<Long, Double>>(n)
      for (i in 0 until n) {
        val ts = timestamps[i] ?: continue
        val close = quoteCloses[i] ?: continue
        if (close > 0.0 && close.isFinite()) {
          bars.add(ts to close)
        }
      }
      if (bars.size < 360) {
        return@withContext Result.failure(IOException("Not enough daily BTC bars to compute cycle-top indicators."))
      }

      val closes = bars.map { it.second }
      val spot = closes.last()
      fun sma(period: Int): Double? =
        if (closes.size >= period) closes.takeLast(period).average().takeIf { it > 0.0 } else null

      val sma50 = sma(50)
      val sma111 = sma(111)
      val sma200 = sma(200)
      val sma350 = sma(350)
      val sma350x2 = sma350?.let { it * 2.0 }
      val sma730 = sma(730)
      val sma1400 = sma(1400)

      val items = mutableListOf<com.example.model.PeakSignalItem>()

      // 1. Pi Cycle Top: 111d MA vs 2 x 350d MA
      if (sma111 != null && sma350x2 != null && sma350x2 > 0.0) {
        val ratio = sma111 / sma350x2
        items.add(
          com.example.model.PeakSignalItem(
            id = "pi_cycle",
            name = "Pi Cycle Top",
            formulaHint = "111d MA vs 350d MA × 2",
            currentDisplay = "${String.format(java.util.Locale.US, "%.2f", ratio)}x",
            targetDisplay = "≥1.00x",
            progress = ((ratio - 0.50) / 0.50).toFloat().coerceIn(0f, 1f),
            isTriggered = ratio >= 1.0,
          )
        )
      }

      // 2. Mayer Multiple: Price / 200d MA (peak ≥ 2.40x)
      if (sma200 != null) {
        val mayer = spot / sma200
        items.add(
          com.example.model.PeakSignalItem(
            id = "mayer_multiple",
            name = "Mayer Multiple",
            formulaHint = "BTC price ÷ 200d SMA",
            currentDisplay = "${String.format(java.util.Locale.US, "%.2f", mayer)}x",
            targetDisplay = "≥2.40x",
            progress = ((mayer - 0.60) / (2.40 - 0.60)).toFloat().coerceIn(0f, 1f),
            isTriggered = mayer >= 2.40,
          )
        )
      }

      // 3. 2-Year MA Multiplier: Price / 730d MA (peak ≥ 5.00x)
      if (sma730 != null) {
        val mult2y = spot / sma730
        items.add(
          com.example.model.PeakSignalItem(
            id = "ma_2y_multiplier",
            name = "2-Year MA Multiplier",
            formulaHint = "BTC price ÷ 730d SMA",
            currentDisplay = "${String.format(java.util.Locale.US, "%.2f", mult2y)}x",
            targetDisplay = "≥5.00x",
            progress = ((mult2y - 0.80) / (5.00 - 0.80)).toFloat().coerceIn(0f, 1f),
            isTriggered = mult2y >= 5.00,
          )
        )
      }

      // 4. Golden Ratio Multiplier: Price / 350d MA (peak ≥ 3.00x)
      if (sma350 != null) {
        val grMult = spot / sma350
        items.add(
          com.example.model.PeakSignalItem(
            id = "golden_ratio_mult",
            name = "Golden Ratio Multiplier",
            formulaHint = "BTC price ÷ 350d SMA (3× band)",
            currentDisplay = "${String.format(java.util.Locale.US, "%.2f", grMult)}x",
            targetDisplay = "≥3.00x",
            progress = ((grMult - 0.80) / (3.00 - 0.80)).toFloat().coerceIn(0f, 1f),
            isTriggered = grMult >= 3.00,
          )
        )
      }

      // 5. 200-Week MA Multiple: Price / 1400d MA (peak ≥ 4.00x)
      if (sma1400 != null) {
        val wmaMult = spot / sma1400
        items.add(
          com.example.model.PeakSignalItem(
            id = "wma_200_mult",
            name = "200-Week MA Multiple",
            formulaHint = "BTC price ÷ 1400d SMA",
            currentDisplay = "${String.format(java.util.Locale.US, "%.2f", wmaMult)}x",
            targetDisplay = "≥4.00x",
            progress = ((wmaMult - 1.00) / (4.00 - 1.00)).toFloat().coerceIn(0f, 1f),
            isTriggered = wmaMult >= 4.00,
          )
        )
      }

      // 6. Bitcoin Monthly RSI(14) computed from real monthly closes
      val monthlyCloses = linkedMapOf<Int, Double>()
      val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
      for ((ts, close) in bars) {
        cal.timeInMillis = ts * 1000L
        val key = cal.get(java.util.Calendar.YEAR) * 100 + cal.get(java.util.Calendar.MONTH)
        monthlyCloses[key] = close
      }
      val monthlyRsi = computeWilderRsi(monthlyCloses.values.toList(), 14)
      if (monthlyRsi != null) {
        items.add(
          com.example.model.PeakSignalItem(
            id = "monthly_rsi",
            name = "Bitcoin Monthly RSI",
            formulaHint = "Wilder RSI(14) on monthly closes",
            currentDisplay = String.format(java.util.Locale.US, "%.1f", monthlyRsi),
            targetDisplay = "≥80.0",
            progress = ((monthlyRsi - 30.0) / (80.0 - 30.0)).toFloat().coerceIn(0f, 1f),
            isTriggered = monthlyRsi >= 80.0,
          )
        )
      }

      // 7. 4-Year Rolling Price Z-Score
      val zWindow = if (closes.size >= 1460) closes.takeLast(1460) else closes
      val zMean = zWindow.average()
      val zVar = zWindow.map { val d = it - zMean; d * d }.average()
      val zStd = kotlin.math.sqrt(zVar)
      if (zStd > 0.0) {
        val zScore = (spot - zMean) / zStd
        items.add(
          com.example.model.PeakSignalItem(
            id = "price_z_score_4y",
            name = "4Y Price Z-Score",
            formulaHint = "Std devs above 4-year mean price",
            currentDisplay = "${String.format(java.util.Locale.US, "%.2f", zScore)}σ",
            targetDisplay = "≥2.50σ",
            progress = (zScore / 2.50).toFloat().coerceIn(0f, 1f),
            isTriggered = zScore >= 2.50,
          )
        )
      }

      // 8. BTC 1-Year Return (parabolic annual surge)
      if (closes.size >= 366) {
        val price1yAgo = closes[closes.size - 366]
        if (price1yAgo > 0.0) {
          val ret1y = ((spot / price1yAgo) - 1.0) * 100.0
          val sign = if (ret1y >= 0.0) "+" else ""
          items.add(
            com.example.model.PeakSignalItem(
              id = "btc_1y_return",
              name = "BTC 1-Year Return",
              formulaHint = "365-day price change",
              currentDisplay = "$sign${String.format(java.util.Locale.US, "%.1f", ret1y)}%",
              targetDisplay = "≥+200%",
              progress = (ret1y / 200.0).toFloat().coerceIn(0f, 1f),
              isTriggered = ret1y >= 200.0,
            )
          )
        }
      }

      // 9. 50d vs 200d MA Spread (trend extension)
      if (sma50 != null && sma200 != null) {
        val spreadPct = ((sma50 / sma200) - 1.0) * 100.0
        val sign = if (spreadPct >= 0.0) "+" else ""
        items.add(
          com.example.model.PeakSignalItem(
            id = "ma_50_200_spread",
            name = "50d / 200d MA Spread",
            formulaHint = "Medium vs long trend extension",
            currentDisplay = "$sign${String.format(java.util.Locale.US, "%.1f", spreadPct)}%",
            targetDisplay = "≥+45%",
            progress = (spreadPct / 45.0).toFloat().coerceIn(0f, 1f),
            isTriggered = spreadPct >= 45.0,
          )
        )
      }

      Result.success(
        com.example.model.BullMarketPeakState(
          signals = items,
          btcSpotPrice = spot,
          sma111 = sma111,
          sma350x2 = sma350x2,
          isLoading = false,
          errorMessage = null,
          lastUpdatedMs = System.currentTimeMillis(),
        )
      )
    }

  private fun computeWilderRsi(closes: List<Double>, period: Int): Double? {
    if (closes.size <= period) return null
    var avgGain = 0.0
    var avgLoss = 0.0
    for (i in 1..period) {
      val diff = closes[i] - closes[i - 1]
      if (diff >= 0.0) avgGain += diff else avgLoss -= diff
    }
    avgGain /= period.toDouble()
    avgLoss /= period.toDouble()
    for (i in (period + 1) until closes.size) {
      val diff = closes[i] - closes[i - 1]
      val gain = if (diff >= 0.0) diff else 0.0
      val loss = if (diff < 0.0) -diff else 0.0
      avgGain = (avgGain * (period - 1) + gain) / period.toDouble()
      avgLoss = (avgLoss * (period - 1) + loss) / period.toDouble()
    }
    return if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + (avgGain / avgLoss)))
  }

  suspend fun fetchCryptoLiquidations(): Result<com.example.model.LiquidationState> =
    withContext(Dispatchers.IO) {
      CryptoLiquidationsClient.fetchLongShortLiquidations()
    }

  suspend fun fetchDailyVolumeHistory(symbol: String): Result<com.example.model.DailyVolumeState> =
    withContext(Dispatchers.IO) {
      val resp = runCatching {
        primary.getChart(symbol = symbol, range = "3mo", interval = "1d", includePrePost = false)
      }.recoverCatching {
        fallback.getChart(symbol = symbol, range = "3mo", interval = "1d", includePrePost = false)
      }.getOrElse { err ->
        return@withContext Result.failure(err)
      }

      val result = resp.chart?.result?.firstOrNull()
        ?: return@withContext Result.failure(IOException("No daily volume history returned for $symbol."))

      val timestamps = result.timestamp.orEmpty()
      val quote = result.indicators?.quote?.firstOrNull()
      val opens = quote?.open.orEmpty()
      val closes = quote?.close.orEmpty()
      val volumes = quote?.volume.orEmpty()
      val n = minOf(timestamps.size, closes.size, volumes.size)

      val bars = mutableListOf<com.example.model.DailyVolumeBar>()
      for (i in 0 until n) {
        val ts = timestamps[i] ?: continue
        val vol = volumes[i] ?: continue
        val close = closes[i] ?: continue
        if (vol <= 0L || close <= 0.0 || !close.isFinite()) continue
        val open = opens.getOrNull(i)?.takeIf { it > 0.0 && it.isFinite() } ?: close
        val prevClose = bars.lastOrNull()?.close ?: open
        bars.add(
          com.example.model.DailyVolumeBar(
            timestampSec = ts,
            volume = vol,
            open = open,
            close = close,
            isUpDay = close >= prevClose,
          )
        )
      }

      if (bars.isEmpty()) {
        return@withContext Result.failure(IOException("Daily volume data is unavailable for $symbol."))
      }

      Result.success(
        com.example.model.DailyVolumeState(
          symbol = symbol,
          bars = bars,
          isLoading = false,
          errorMessage = null,
          lastUpdatedMs = System.currentTimeMillis(),
        )
      )
    }

  suspend fun fetchQuarterlyDividends(symbol: String): Result<com.example.model.StockDividendsState> =
    withContext(Dispatchers.IO) {
      val resp = runCatching {
        primary.getChart(
          symbol = symbol,
          range = "2y",
          interval = "1mo",
          includePrePost = false,
          events = "div",
        )
      }.recoverCatching {
        fallback.getChart(
          symbol = symbol,
          range = "2y",
          interval = "1mo",
          includePrePost = false,
          events = "div",
        )
      }.getOrElse { err ->
        return@withContext Result.failure(err)
      }

      val result = resp.chart?.result?.firstOrNull()
        ?: return@withContext Result.failure(IOException("Unable to load dividend history for $symbol."))

      val currency = result.meta?.currency ?: "USD"
      val rawDividends = result.events?.dividends.orEmpty().values
        .mapNotNull { dto ->
          val amount = dto.amount?.takeIf { it > 0.0 && it.isFinite() } ?: return@mapNotNull null
          val dateSec = dto.date?.takeIf { it > 0L } ?: return@mapNotNull null
          dateSec to amount
        }
        .sortedBy { it.first }

      if (rawDividends.isEmpty()) {
        return@withContext Result.success(
          com.example.model.StockDividendsState(
            symbol = symbol,
            quarters = emptyList(),
            currency = currency,
            isLoading = false,
            hasLoaded = true,
            errorMessage = null,
            lastUpdatedMs = System.currentTimeMillis(),
          )
        )
      }

      val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
      data class QuarterAcc(val key: Int, val label: String, var total: Double, var latestDateSec: Long, var count: Int)
      val byQuarter = linkedMapOf<Int, QuarterAcc>()

      for ((dateSec, amount) in rawDividends) {
        cal.timeInMillis = dateSec * 1000L
        val year = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH) // 0..11
        val qNum = (month / 3) + 1
        val qKey = year * 10 + qNum
        val qLabel = "Q$qNum '${(year % 100).toString().padStart(2, '0')}"
        val existing = byQuarter[qKey]
        if (existing != null) {
          existing.total += amount
          existing.latestDateSec = maxOf(existing.latestDateSec, dateSec)
          existing.count += 1
        } else {
          byQuarter[qKey] = QuarterAcc(
            key = qKey,
            label = qLabel,
            total = amount,
            latestDateSec = dateSec,
            count = 1,
          )
        }
      }

      val last4 = byQuarter.values
        .sortedBy { it.key }
        .takeLast(4)
        .map { acc ->
          com.example.model.QuarterlyDividend(
            quarterKey = acc.key,
            label = acc.label,
            amountPerShare = acc.total,
            payoutDateSec = acc.latestDateSec,
            payoutCount = acc.count,
          )
        }

      Result.success(
        com.example.model.StockDividendsState(
          symbol = symbol,
          quarters = last4,
          currency = currency,
          isLoading = false,
          hasLoaded = true,
          errorMessage = null,
          lastUpdatedMs = System.currentTimeMillis(),
        )
      )
    }

  suspend fun fetchVolatilityHistory(symbol: String): Result<com.example.model.IvRankState> =
    withContext(Dispatchers.IO) {
      val resp = runCatching {
        primary.getChart(symbol = symbol, range = "1y", interval = "1d", includePrePost = false)
      }.recoverCatching {
        fallback.getChart(symbol = symbol, range = "1y", interval = "1d", includePrePost = false)
      }.getOrElse { err ->
        return@withContext Result.failure(err)
      }

      val result = resp.chart?.result?.firstOrNull()
        ?: return@withContext Result.failure(IOException("Unable to load 1-year price history for $symbol."))

      val timestamps = result.timestamp.orEmpty()
      val closes = result.indicators?.quote?.firstOrNull()?.close.orEmpty()
      val n = minOf(timestamps.size, closes.size)

      val validPoints = ArrayList<Pair<Long, Double>>(n)
      for (i in 0 until n) {
        val ts = timestamps[i] ?: continue
        val close = closes[i] ?: continue
        if (close > 0.0 && close.isFinite()) {
          validPoints.add(ts to close)
        }
      }

      val window = 30
      if (validPoints.size < window + 10) {
        return@withContext Result.failure(IOException("Not enough daily history to compute 52W volatility rank for $symbol."))
      }

      // Compute daily log returns between consecutive valid closes
      val returns = DoubleArray(validPoints.size - 1)
      val returnTs = LongArray(validPoints.size - 1)
      for (i in 1 until validPoints.size) {
        val prev = validPoints[i - 1].second
        val curr = validPoints[i].second
        returns[i - 1] = kotlin.math.ln(curr / prev)
        returnTs[i - 1] = validPoints[i].first
      }

      val annualize = kotlin.math.sqrt(252.0) * 100.0
      val series = ArrayList<com.example.model.IvHistoryPoint>(returns.size - window + 1)
      for (end in (window - 1) until returns.size) {
        val start = end - window + 1
        var sum = 0.0
        for (j in start..end) sum += returns[j]
        val mean = sum / window.toDouble()
        var sqSum = 0.0
        for (j in start..end) {
          val d = returns[j] - mean
          sqSum += d * d
        }
        val variance = sqSum / (window - 1).toDouble()
        val hvPct = kotlin.math.sqrt(variance.coerceAtLeast(0.0)) * annualize
        if (hvPct.isFinite() && hvPct > 0.0) {
          series.add(com.example.model.IvHistoryPoint(timestampSec = returnTs[end], hv30Pct = hvPct))
        }
      }

      if (series.size < 10) {
        return@withContext Result.failure(IOException("Volatility history unavailable for $symbol."))
      }

      val low52w = series.minOf { it.hv30Pct }
      val high52w = series.maxOf { it.hv30Pct }
      val latestHv = series.last().hv30Pct

      Result.success(
        com.example.model.IvRankState(
          symbol = symbol,
          hv30Series = series,
          currentHv30Pct = latestHv,
          low52wPct = low52w,
          high52wPct = high52w,
          isLoading = false,
          errorMessage = null,
          lastUpdatedMs = System.currentTimeMillis(),
        )
      )
    }

  suspend fun fetchOptionContractChart(
    contractSymbol: String,
    range: com.example.model.OptionChartRange,
  ): Result<com.example.model.OptionContractChartState> =
    withContext(Dispatchers.IO) {
      val trimmed = contractSymbol.trim()
      if (trimmed.isEmpty()) {
        return@withContext Result.failure(IOException("Missing option contract symbol."))
      }

      val resp = runCatching {
        primary.getChart(
          symbol = trimmed,
          range = range.yahooRange,
          interval = range.yahooInterval,
          includePrePost = false,
          events = "",
        )
      }.recoverCatching {
        fallback.getChart(
          symbol = trimmed,
          range = range.yahooRange,
          interval = range.yahooInterval,
          includePrePost = false,
          events = "",
        )
      }.getOrElse { err ->
        return@withContext Result.failure(err)
      }

      val result = resp.chart?.result?.firstOrNull()
        ?: return@withContext Result.success(
          com.example.model.OptionContractChartState(
            contractSymbol = trimmed,
            range = range,
            bars = emptyList(),
            previousClose = null,
            isLoading = false,
            hasLoaded = true,
            errorMessage = null,
            lastUpdatedMs = System.currentTimeMillis(),
          )
        )

      val timestamps = result.timestamp.orEmpty()
      val quote = result.indicators?.quote?.firstOrNull()
      val opens = quote?.open.orEmpty()
      val highs = quote?.high.orEmpty()
      val lows = quote?.low.orEmpty()
      val closes = quote?.close.orEmpty()
      val volumes = quote?.volume.orEmpty()
      val n = minOf(timestamps.size, closes.size)

      val bars = ArrayList<com.example.model.OptionPriceBar>(n)
      for (i in 0 until n) {
        val ts = timestamps[i] ?: continue
        val close = closes[i]?.takeIf { it > 0.0 && it.isFinite() } ?: continue
        val open = opens.getOrNull(i)?.takeIf { it > 0.0 && it.isFinite() } ?: close
        val high = highs.getOrNull(i)?.takeIf { it > 0.0 && it.isFinite() } ?: maxOf(open, close)
        val low = lows.getOrNull(i)?.takeIf { it > 0.0 && it.isFinite() } ?: minOf(open, close)
        val vol = (volumes.getOrNull(i) ?: 0L).coerceAtLeast(0L)
        bars.add(
          com.example.model.OptionPriceBar(
            timestampSec = ts,
            open = open,
            high = maxOf(high, open, close),
            low = minOf(low, open, close),
            close = close,
            volume = vol,
          )
        )
      }

      val prevClose = result.meta?.chartPreviousClose?.takeIf { it > 0.0 && it.isFinite() }
        ?: result.meta?.previousClose?.takeIf { it > 0.0 && it.isFinite() }

      Result.success(
        com.example.model.OptionContractChartState(
          contractSymbol = trimmed,
          range = range,
          bars = bars,
          previousClose = prevClose,
          isLoading = false,
          hasLoaded = true,
          errorMessage = null,
          lastUpdatedMs = System.currentTimeMillis(),
        )
      )
    }

  suspend fun fetchStockLongShort(symbol: String): Result<com.example.model.StockLongShortState> =
    withContext(Dispatchers.IO) {
      val trimmed = symbol.trim()
      if (trimmed.isEmpty()) {
        return@withContext Result.failure(IOException("Missing stock symbol."))
      }

      val (summaryRes, optionsRes) = coroutineScope {
        val summaryDeferred = async {
          runCatching { YahooOptionsClient.fetchShortInterestWithCrumb(trimmed) }
        }
        val optionsDeferred = async {
          runCatching { YahooOptionsClient.fetchOptionsWithCrumb(trimmed, expirationDateSec = null) }
        }
        summaryDeferred.await() to optionsDeferred.await()
      }

      val stats = summaryRes.getOrNull()?.quoteSummary?.result?.firstOrNull()?.defaultKeyStatistics
      val optBlock = optionsRes.getOrNull()?.optionChain?.result?.firstOrNull()?.options?.firstOrNull()

      val sharesShort = stats?.sharesShort?.raw?.takeIf { it > 0L }
      val sharesShortPrior = stats?.sharesShortPriorMonth?.raw?.takeIf { it > 0L }
      val shortRatio = stats?.shortRatio?.raw?.takeIf { it > 0.0 && it.isFinite() }
      val shortPctFloat = stats?.shortPercentOfFloat?.raw?.takeIf { it > 0.0 && it.isFinite() }?.let { it * 100.0 }
        ?: stats?.sharesPercentSharesOut?.raw?.takeIf { it > 0.0 && it.isFinite() }?.let { it * 100.0 }
      val floatShares = stats?.floatShares?.raw?.takeIf { it > 0L }
      val sharesOut = stats?.sharesOutstanding?.raw?.takeIf { it > 0L }
      val instPct = stats?.heldPercentInstitutions?.raw?.takeIf { it >= 0.0 && it.isFinite() }?.let { (it * 100.0).coerceIn(0.0, 100.0) }
      val insiderPct = stats?.heldPercentInsiders?.raw?.takeIf { it >= 0.0 && it.isFinite() }?.let { (it * 100.0).coerceIn(0.0, 100.0) }
      val shortDateSec = stats?.dateShortInterest?.raw?.takeIf { it > 0L }

      val callOi = optBlock?.calls.orEmpty().sumOf { (it.openInterest ?: 0L).coerceAtLeast(0L) }
      val putOi = optBlock?.puts.orEmpty().sumOf { (it.openInterest ?: 0L).coerceAtLeast(0L) }
      val callVol = optBlock?.calls.orEmpty().sumOf { (it.volume ?: 0L).coerceAtLeast(0L) }
      val putVol = optBlock?.puts.orEmpty().sumOf { (it.volume ?: 0L).coerceAtLeast(0L) }
      val expirySec = optBlock?.expirationDate?.takeIf { it > 0L }

      val state = com.example.model.StockLongShortState(
        symbol = trimmed,
        sharesShort = sharesShort,
        sharesShortPriorMonth = sharesShortPrior,
        shortRatioDaysToCover = shortRatio,
        shortPercentOfFloat = shortPctFloat,
        floatShares = floatShares,
        sharesOutstanding = sharesOut,
        heldPercentInstitutions = instPct,
        heldPercentInsiders = insiderPct,
        dateShortInterestSec = shortDateSec,
        callOpenInterest = callOi,
        putOpenInterest = putOi,
        callVolume = callVol,
        putVolume = putVol,
        optionsExpirySec = expirySec,
        isLoading = false,
        hasLoaded = true,
        errorMessage = null,
        lastUpdatedMs = System.currentTimeMillis(),
      )

      if (!state.hasAnyData) {
        val err = summaryRes.exceptionOrNull() ?: optionsRes.exceptionOrNull()
        if (err != null) {
          return@withContext Result.failure(err)
        }
      }

      Result.success(state)
    }

  private fun Throwable.ifBlankMessage(secondary: Throwable): Throwable =
    if (!this.message.isNullOrBlank()) this else secondary
}
