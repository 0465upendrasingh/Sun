package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
    val chart: YahooChartContainer?
)

@JsonClass(generateAdapter = true)
data class YahooChartContainer(
    val result: List<YahooChartResult>?,
    val error: YahooChartError?
)

@JsonClass(generateAdapter = true)
data class YahooChartError(
    val code: String?,
    val description: String?
)

@JsonClass(generateAdapter = true)
data class YahooChartResult(
    val meta: YahooChartMeta?,
    val timestamp: List<Long>?,
    val indicators: YahooIndicators?
)

@JsonClass(generateAdapter = true)
data class YahooChartMeta(
    val currency: String?,
    val symbol: String?,
    val longName: String?,
    val shortName: String?,
    val regularMarketPrice: Double?,
    val chartPreviousClose: Double?,
    val previousClose: Double?,
    val regularMarketDayHigh: Double?,
    val regularMarketDayLow: Double?,
    val regularMarketVolume: Long?,
    val regularMarketTime: Long?,
    val marketState: String?,
    val exchangeName: String?
)

@JsonClass(generateAdapter = true)
data class YahooIndicators(
    val quote: List<YahooQuoteIndicator>?
)

@JsonClass(generateAdapter = true)
data class YahooQuoteIndicator(
    val open: List<Double?>?,
    val high: List<Double?>?,
    val low: List<Double?>?,
    val close: List<Double?>?,
    val volume: List<Long?>?
)

@JsonClass(generateAdapter = true)
data class YahooSearchResponse(
    val quotes: List<YahooSearchQuote>?
)

@JsonClass(generateAdapter = true)
data class YahooSearchQuote(
    val symbol: String?,
    @Json(name = "shortname") val shortName: String?,
    @Json(name = "longname") val longName: String?,
    val exchDisp: String?,
    val exchange: String?,
    val quoteType: String?
)

interface YahooFinanceApi {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol") symbol: String,
        @Query("range") range: String,
        @Query("interval") interval: String,
        @Query("includePrePost") includePrePost: Boolean = false
    ): YahooChartResponse

    @GET("v1/finance/search")
    suspend fun searchSymbols(
        @Query("q") query: String,
        @Query("quotesCount") quotesCount: Int = 10,
        @Query("newsCount") newsCount: Int = 0
    ): YahooSearchResponse
}

object YahooFinanceClient {
    private const val PRIMARY_BASE = "https://query1.finance.yahoo.com/"
    private const val FALLBACK_BASE = "https://query2.finance.yahoo.com/"

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    val primaryApi: YahooFinanceApi by lazy {
        Retrofit.Builder()
            .baseUrl(PRIMARY_BASE)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YahooFinanceApi::class.java)
    }

    val fallbackApi: YahooFinanceApi by lazy {
        Retrofit.Builder()
            .baseUrl(FALLBACK_BASE)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YahooFinanceApi::class.java)
    }
}
