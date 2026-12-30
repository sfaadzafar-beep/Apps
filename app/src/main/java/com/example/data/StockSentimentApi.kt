package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class CnnFearGreedResponse(
  @Json(name = "fear_and_greed") val fearAndGreed: CnnFearGreedSummaryDto?,
)

@JsonClass(generateAdapter = true)
data class CnnFearGreedSummaryDto(
  @Json(name = "score") val score: Double?,
  @Json(name = "rating") val rating: String?,
  @Json(name = "timestamp") val timestamp: String?,
  @Json(name = "previous_close") val previousClose: Double?,
  @Json(name = "previous_1_week") val previous1Week: Double?,
  @Json(name = "previous_1_month") val previous1Month: Double?,
  @Json(name = "previous_1_year") val previous1Year: Double?,
)

interface CnnFearGreedService {
  @GET("index/fearandgreed/graphdata")
  suspend fun getFearGreed(): CnnFearGreedResponse
}

object StockSentimentClient {
  private const val CNN_BASE_URL = "https://production.dataviz.cnn.io/"
  private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

  private val moshi: Moshi by lazy {
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .addInterceptor { chain ->
        val req = chain.request().newBuilder()
          .header("User-Agent", BROWSER_USER_AGENT)
          .header("Accept", "application/json")
          .header("Referer", "https://www.cnn.com/")
          .build()
        chain.proceed(req)
      }
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build()
  }

  val cnnService: CnnFearGreedService by lazy {
    Retrofit.Builder()
      .baseUrl(CNN_BASE_URL)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(CnnFearGreedService::class.java)
  }
}
