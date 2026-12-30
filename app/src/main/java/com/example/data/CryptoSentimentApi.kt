package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class FearGreedResponse(
  @Json(name = "name") val name: String?,
  @Json(name = "data") val data: List<FearGreedItemDto>?,
)

@JsonClass(generateAdapter = true)
data class FearGreedItemDto(
  @Json(name = "value") val value: String?,
  @Json(name = "value_classification") val valueClassification: String?,
  @Json(name = "timestamp") val timestamp: String?,
)

@JsonClass(generateAdapter = true)
data class CoinGeckoGlobalResponse(
  @Json(name = "data") val data: CoinGeckoGlobalData?,
)

@JsonClass(generateAdapter = true)
data class CoinGeckoGlobalData(
  @Json(name = "total_market_cap") val totalMarketCap: Map<String, Double>?,
  @Json(name = "market_cap_percentage") val marketCapPercentage: Map<String, Double>?,
  @Json(name = "market_cap_change_percentage_24h_usd") val marketCapChange24hUsd: Double?,
)

@JsonClass(generateAdapter = true)
data class CoinPaprikaGlobalResponse(
  @Json(name = "market_cap_usd") val marketCapUsd: Double?,
  @Json(name = "bitcoin_dominance_percentage") val bitcoinDominancePct: Double?,
  @Json(name = "market_cap_change_24h") val marketCapChange24h: Double?,
)

interface CryptoSentimentService {
  @GET("fng/")
  suspend fun getFearGreed(
    @Query("limit") limit: Int = 8,
  ): FearGreedResponse
}

interface CoinGeckoGlobalService {
  @GET("api/v3/global")
  suspend fun getGlobal(): CoinGeckoGlobalResponse
}

interface CoinPaprikaGlobalService {
  @GET("v1/global")
  suspend fun getGlobal(): CoinPaprikaGlobalResponse
}

object CryptoSentimentClient {
  private const val ALT_ME_BASE_URL = "https://api.alternative.me/"
  private const val COINGECKO_BASE_URL = "https://api.coingecko.com/"
  private const val COINPAPRIKA_BASE_URL = "https://api.coinpaprika.com/"

  private val moshi: Moshi by lazy {
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build()
  }

  val service: CryptoSentimentService by lazy {
    buildRetrofit(ALT_ME_BASE_URL).create(CryptoSentimentService::class.java)
  }

  val coinGeckoService: CoinGeckoGlobalService by lazy {
    buildRetrofit(COINGECKO_BASE_URL).create(CoinGeckoGlobalService::class.java)
  }

  val coinPaprikaService: CoinPaprikaGlobalService by lazy {
    buildRetrofit(COINPAPRIKA_BASE_URL).create(CoinPaprikaGlobalService::class.java)
  }

  private fun buildRetrofit(baseUrl: String): Retrofit =
    Retrofit.Builder()
      .baseUrl(baseUrl)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
}
