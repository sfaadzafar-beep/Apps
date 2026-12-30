package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YahooOptionsResponse(
  @Json(name = "optionChain") val optionChain: YahooOptionChainEnvelope?,
)

@JsonClass(generateAdapter = true)
data class YahooOptionChainEnvelope(
  @Json(name = "result") val result: List<YahooOptionChainResult>?,
  @Json(name = "error") val error: YahooChartError?,
)

@JsonClass(generateAdapter = true)
data class YahooOptionChainResult(
  @Json(name = "underlyingSymbol") val underlyingSymbol: String?,
  @Json(name = "expirationDates") val expirationDates: List<Long>?,
  @Json(name = "quote") val quote: YahooOptionUnderlyingQuote?,
  @Json(name = "options") val options: List<YahooOptionExpiryBlock>?,
)

@JsonClass(generateAdapter = true)
data class YahooOptionUnderlyingQuote(
  @Json(name = "regularMarketPrice") val regularMarketPrice: Double?,
  @Json(name = "bid") val bid: Double?,
  @Json(name = "bidSize") val bidSize: Long?,
  @Json(name = "ask") val ask: Double?,
  @Json(name = "askSize") val askSize: Long?,
  @Json(name = "regularMarketTime") val regularMarketTime: Long?,
)

@JsonClass(generateAdapter = true)
data class YahooOptionExpiryBlock(
  @Json(name = "expirationDate") val expirationDate: Long?,
  @Json(name = "calls") val calls: List<YahooOptionContractDto>?,
  @Json(name = "puts") val puts: List<YahooOptionContractDto>?,
)

@JsonClass(generateAdapter = true)
data class YahooOptionContractDto(
  @Json(name = "contractSymbol") val contractSymbol: String?,
  @Json(name = "strike") val strike: Double?,
  @Json(name = "lastPrice") val lastPrice: Double?,
  @Json(name = "bid") val bid: Double?,
  @Json(name = "ask") val ask: Double?,
  @Json(name = "change") val change: Double?,
  @Json(name = "percentChange") val percentChange: Double?,
  @Json(name = "volume") val volume: Long?,
  @Json(name = "openInterest") val openInterest: Long?,
  @Json(name = "impliedVolatility") val impliedVolatility: Double?,
  @Json(name = "inTheMoney") val inTheMoney: Boolean?,
  @Json(name = "expiration") val expiration: Long?,
)

// --- QuoteSummary DTOs for Earnings Calls & Calendar Events ---

@JsonClass(generateAdapter = true)
data class YahooQuoteSummaryResponse(
  @Json(name = "quoteSummary") val quoteSummary: YahooQuoteSummaryEnvelope?,
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSummaryEnvelope(
  @Json(name = "result") val result: List<YahooQuoteSummaryResult>?,
  @Json(name = "error") val error: YahooChartError?,
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSummaryResult(
  @Json(name = "calendarEvents") val calendarEvents: YahooCalendarEvents?,
  @Json(name = "earningsHistory") val earningsHistory: YahooEarningsHistory?,
  @Json(name = "defaultKeyStatistics") val defaultKeyStatistics: YahooDefaultKeyStatistics?,
)

@JsonClass(generateAdapter = true)
data class YahooDefaultKeyStatistics(
  @Json(name = "sharesShort") val sharesShort: YahooRawFmtLong?,
  @Json(name = "sharesShortPriorMonth") val sharesShortPriorMonth: YahooRawFmtLong?,
  @Json(name = "shortRatio") val shortRatio: YahooRawFmtDouble?,
  @Json(name = "shortPercentOfFloat") val shortPercentOfFloat: YahooRawFmtDouble?,
  @Json(name = "sharesPercentSharesOut") val sharesPercentSharesOut: YahooRawFmtDouble?,
  @Json(name = "floatShares") val floatShares: YahooRawFmtLong?,
  @Json(name = "sharesOutstanding") val sharesOutstanding: YahooRawFmtLong?,
  @Json(name = "heldPercentInstitutions") val heldPercentInstitutions: YahooRawFmtDouble?,
  @Json(name = "heldPercentInsiders") val heldPercentInsiders: YahooRawFmtDouble?,
  @Json(name = "dateShortInterest") val dateShortInterest: YahooRawFmtLong?,
)

@JsonClass(generateAdapter = true)
data class YahooCalendarEvents(
  @Json(name = "earnings") val earnings: YahooCalendarEarnings?,
  @Json(name = "exDividendDate") val exDividendDate: YahooRawFmtDouble?,
)

@JsonClass(generateAdapter = true)
data class YahooCalendarEarnings(
  @Json(name = "earningsDate") val earningsDate: List<YahooRawFmtDouble>?,
  @Json(name = "earningsAverage") val earningsAverage: YahooRawFmtDouble?,
  @Json(name = "earningsLow") val earningsLow: YahooRawFmtDouble?,
  @Json(name = "earningsHigh") val earningsHigh: YahooRawFmtDouble?,
  @Json(name = "revenueAverage") val revenueAverage: YahooRawFmtLong?,
  @Json(name = "revenueLow") val revenueLow: YahooRawFmtLong?,
  @Json(name = "revenueHigh") val revenueHigh: YahooRawFmtLong?,
)

@JsonClass(generateAdapter = true)
data class YahooEarningsHistory(
  @Json(name = "history") val history: List<YahooEarningsHistoryItem>?,
)

@JsonClass(generateAdapter = true)
data class YahooEarningsHistoryItem(
  @Json(name = "epsActual") val epsActual: YahooRawFmtDouble?,
  @Json(name = "epsEstimate") val epsEstimate: YahooRawFmtDouble?,
  @Json(name = "surprisePercent") val surprisePercent: YahooRawFmtDouble?,
  @Json(name = "quarter") val quarter: YahooRawFmtDouble?,
  @Json(name = "period") val period: String?,
)

@JsonClass(generateAdapter = true)
data class YahooRawFmtDouble(
  @Json(name = "raw") val raw: Double?,
  @Json(name = "fmt") val fmt: String?,
)

@JsonClass(generateAdapter = true)
data class YahooRawFmtLong(
  @Json(name = "raw") val raw: Long?,
  @Json(name = "fmt") val fmt: String?,
)

interface YahooOptionsService {
  @GET("v7/finance/options/{symbol}")
  suspend fun getOptions(
    @Path("symbol") symbol: String,
    @Query("crumb") crumb: String,
    @Query("date") expirationDateSec: Long? = null,
  ): YahooOptionsResponse

  @GET("v10/finance/quoteSummary/{symbol}")
  suspend fun getQuoteSummary(
    @Path("symbol") symbol: String,
    @Query("modules") modules: String = "calendarEvents,earningsHistory",
    @Query("crumb") crumb: String,
  ): YahooQuoteSummaryResponse
}

/**
 * In-memory cookie jar to satisfy Yahoo Finance v7/v10 session cookie + crumb handshake.
 */
private class InMemoryCookieJar : CookieJar {
  private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

  override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
    val hostKey = rootDomain(url.host)
    val list = store.getOrPut(hostKey) { mutableListOf() }
    synchronized(list) {
      cookies.forEach { incoming ->
        list.removeAll { it.name == incoming.name && it.path == incoming.path }
        list.add(incoming)
      }
    }
  }

  override fun loadForRequest(url: HttpUrl): List<Cookie> {
    val hostKey = rootDomain(url.host)
    val list = store[hostKey] ?: return emptyList()
    val now = System.currentTimeMillis()
    synchronized(list) {
      list.removeAll { it.expiresAt < now }
      return list.toList()
    }
  }

  fun clear() {
    store.clear()
  }

  private fun rootDomain(host: String): String {
    val parts = host.split(".")
    return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts.last()}" else host
  }
}

object YahooOptionsClient {
  private const val BASE_URL = "https://query2.finance.yahoo.com/"
  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

  private val cookieJar = InMemoryCookieJar()
  private val crumbMutex = Mutex()

  @Volatile
  private var cachedCrumb: String? = null

  private val moshi: Moshi by lazy {
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .cookieJar(cookieJar)
      .addInterceptor(Interceptor { chain ->
        val req = chain.request().newBuilder()
          .header("User-Agent", USER_AGENT)
          .header("Accept", "application/json,text/plain,*/*")
          .header("Accept-Language", "en-US,en;q=0.9")
          .build()
        chain.proceed(req)
      })
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  private val service: YahooOptionsService by lazy {
    Retrofit.Builder()
      .baseUrl(BASE_URL)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(YahooOptionsService::class.java)
  }

  suspend fun fetchOptionsWithCrumb(
    symbol: String,
    expirationDateSec: Long?,
  ): YahooOptionsResponse = withContext(Dispatchers.IO) {
    val crumb = ensureCrumb(forceRefresh = false)
    try {
      service.getOptions(symbol = symbol, crumb = crumb, expirationDateSec = expirationDateSec)
    } catch (e: HttpException) {
      if (e.code() == 401 || e.code() == 403) {
        val refreshedCrumb = ensureCrumb(forceRefresh = true)
        service.getOptions(symbol = symbol, crumb = refreshedCrumb, expirationDateSec = expirationDateSec)
      } else {
        throw e
      }
    }
  }

  suspend fun fetchEarningsSummaryWithCrumb(
    symbol: String,
  ): YahooQuoteSummaryResponse = withContext(Dispatchers.IO) {
    val crumb = ensureCrumb(forceRefresh = false)
    try {
      service.getQuoteSummary(symbol = symbol, crumb = crumb)
    } catch (e: HttpException) {
      if (e.code() == 401 || e.code() == 403) {
        val refreshedCrumb = ensureCrumb(forceRefresh = true)
        service.getQuoteSummary(symbol = symbol, crumb = refreshedCrumb)
      } else {
        throw e
      }
    }
  }

  suspend fun fetchShortInterestWithCrumb(
    symbol: String,
  ): YahooQuoteSummaryResponse = withContext(Dispatchers.IO) {
    val crumb = ensureCrumb(forceRefresh = false)
    try {
      service.getQuoteSummary(symbol = symbol, modules = "defaultKeyStatistics", crumb = crumb)
    } catch (e: HttpException) {
      if (e.code() == 401 || e.code() == 403) {
        val refreshedCrumb = ensureCrumb(forceRefresh = true)
        service.getQuoteSummary(symbol = symbol, modules = "defaultKeyStatistics", crumb = refreshedCrumb)
      } else {
        throw e
      }
    }
  }

  private suspend fun ensureCrumb(forceRefresh: Boolean): String = crumbMutex.withLock {
    val existing = cachedCrumb
    if (!forceRefresh && !existing.isNullOrBlank()) return@withLock existing

    if (forceRefresh) {
      cookieJar.clear()
      cachedCrumb = null
    }

    val seedUrls = listOf("https://fc.yahoo.com", "https://finance.yahoo.com/quote/SPY")
    for (url in seedUrls) {
      runCatching {
        val req = Request.Builder().url(url).get().build()
        okHttpClient.newCall(req).execute().use { it.body?.close() }
      }
    }

    val crumbReq = Request.Builder()
      .url("https://query2.finance.yahoo.com/v1/test/getcrumb")
      .get()
      .build()
    val crumbValue = okHttpClient.newCall(crumbReq).execute().use { resp ->
      val body = resp.body?.string()?.trim().orEmpty()
      if (!resp.isSuccessful || body.isBlank() || body.contains("<html", ignoreCase = true)) {
        throw IOException("Session handshake denied (HTTP ${resp.code}).")
      }
      body
    }

    cachedCrumb = crumbValue
    return@withLock crumbValue
  }
}
