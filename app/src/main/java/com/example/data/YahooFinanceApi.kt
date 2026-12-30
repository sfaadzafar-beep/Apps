package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
  @Json(name = "chart") val chart: YahooChartEnvelope?,
)

@JsonClass(generateAdapter = true)
data class YahooChartEnvelope(
  @Json(name = "result") val result: List<YahooChartResult>?,
  @Json(name = "error") val error: YahooChartError?,
)

@JsonClass(generateAdapter = true)
data class YahooChartError(
  @Json(name = "code") val code: String?,
  @Json(name = "description") val description: String?,
)

@JsonClass(generateAdapter = true)
data class YahooChartResult(
  @Json(name = "meta") val meta: YahooChartMeta?,
  @Json(name = "timestamp") val timestamp: List<Long?>?,
  @Json(name = "indicators") val indicators: YahooIndicators?,
  @Json(name = "events") val events: YahooChartEvents? = null,
)

@JsonClass(generateAdapter = true)
data class YahooChartEvents(
  @Json(name = "dividends") val dividends: Map<String, YahooDividendEventDto>? = null,
)

@JsonClass(generateAdapter = true)
data class YahooDividendEventDto(
  @Json(name = "amount") val amount: Double? = null,
  @Json(name = "date") val date: Long? = null,
)

@JsonClass(generateAdapter = true)
data class YahooChartMeta(
  @Json(name = "currency") val currency: String?,
  @Json(name = "symbol") val symbol: String?,
  @Json(name = "exchangeName") val exchangeName: String?,
  @Json(name = "fullExchangeName") val fullExchangeName: String?,
  @Json(name = "shortName") val shortName: String?,
  @Json(name = "longName") val longName: String?,
  @Json(name = "regularMarketPrice") val regularMarketPrice: Double?,
  @Json(name = "regularMarketDayHigh") val regularMarketDayHigh: Double?,
  @Json(name = "regularMarketDayLow") val regularMarketDayLow: Double?,
  @Json(name = "regularMarketVolume") val regularMarketVolume: Long?,
  @Json(name = "chartPreviousClose") val chartPreviousClose: Double?,
  @Json(name = "previousClose") val previousClose: Double?,
  @Json(name = "regularMarketTime") val regularMarketTime: Long?,
  @Json(name = "marketState") val marketState: String?,
  @Json(name = "exchangeTimezoneName") val exchangeTimezoneName: String?,
)

@JsonClass(generateAdapter = true)
data class YahooIndicators(
  @Json(name = "quote") val quote: List<YahooQuoteSeries>?,
)

@JsonClass(generateAdapter = true)
data class YahooQuoteSeries(
  @Json(name = "open") val open: List<Double?>?,
  @Json(name = "high") val high: List<Double?>?,
  @Json(name = "low") val low: List<Double?>?,
  @Json(name = "close") val close: List<Double?>?,
  @Json(name = "volume") val volume: List<Long?>?,
)

@JsonClass(generateAdapter = true)
data class YahooSearchResponse(
  @Json(name = "quotes") val quotes: List<YahooSearchQuoteDto>?,
  @Json(name = "news") val news: List<YahooNewsItemDto>?,
)

@JsonClass(generateAdapter = true)
data class YahooNewsItemDto(
  @Json(name = "uuid") val uuid: String?,
  @Json(name = "title") val title: String?,
  @Json(name = "publisher") val publisher: String?,
  @Json(name = "link") val link: String?,
  @Json(name = "providerPublishTime") val providerPublishTime: Long?,
  @Json(name = "type") val type: String?,
  @Json(name = "relatedTickers") val relatedTickers: List<String>?,
)

@JsonClass(generateAdapter = true)
data class YahooSearchQuoteDto(
  @Json(name = "symbol") val symbol: String?,
  @Json(name = "shortname") val shortName: String?,
  @Json(name = "longname") val longName: String?,
  @Json(name = "exchDisp") val exchangeDisplay: String?,
  @Json(name = "exchange") val exchange: String?,
  @Json(name = "quoteType") val quoteType: String?,
)

interface YahooFinanceService {
  @GET("v8/finance/chart/{symbol}")
  suspend fun getChart(
    @Path("symbol") symbol: String,
    @Query("range") range: String,
    @Query("interval") interval: String,
    @Query("includePrePost") includePrePost: Boolean,
    @Query("events") events: String = "div,splits",
  ): YahooChartResponse

  @GET("v1/finance/search")
  suspend fun searchSymbols(
    @Query("q") query: String,
    @Query("quotesCount") quotesCount: Int = 10,
    @Query("newsCount") newsCount: Int = 0,
    @Query("enableFuzzyQuery") enableFuzzyQuery: Boolean = false,
  ): YahooSearchResponse
}

object MarketDataClient {
  private const val PRIMARY_BASE_URL = "https://query1.finance.yahoo.com/"
  private const val FALLBACK_BASE_URL = "https://query2.finance.yahoo.com/"
  private const val USER_AGENT =
    "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private val moshi: Moshi by lazy {
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val headerInterceptor = Interceptor { chain ->
    val req = chain.request().newBuilder()
      .header("User-Agent", USER_AGENT)
      .header("Accept", "application/json")
      .header("Cache-Control", "no-cache")
      .build()
    chain.proceed(req)
  }

  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .addInterceptor(headerInterceptor)
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(10, TimeUnit.SECONDS)
      .build()
  }

  val primaryService: YahooFinanceService by lazy {
    createService(PRIMARY_BASE_URL)
  }

  val fallbackService: YahooFinanceService by lazy {
    createService(FALLBACK_BASE_URL)
  }

  private fun createService(baseUrl: String): YahooFinanceService =
    Retrofit.Builder()
      .baseUrl(baseUrl)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(YahooFinanceService::class.java)
}
