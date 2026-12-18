package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class NseOptionChainResponse(
    val records: NseOptionChainRecords? = null,
    val filtered: NseOptionChainFiltered? = null
)

@JsonClass(generateAdapter = true)
data class NseOptionChainRecords(
    val expiryDates: List<String>? = null,
    val data: List<NseOptionChainDatum>? = null,
    val timestamp: String? = null,
    val underlyingValue: Double? = null
)

@JsonClass(generateAdapter = true)
data class NseOptionChainFiltered(
    val data: List<NseOptionChainDatum>? = null
)

@JsonClass(generateAdapter = true)
data class NseOptionChainDatum(
    val strikePrice: Double? = null,
    val expiryDate: String? = null,
    @Json(name = "CE") val ce: NseOptionLeg? = null,
    @Json(name = "PE") val pe: NseOptionLeg? = null
)

@JsonClass(generateAdapter = true)
data class NseOptionLeg(
    val strikePrice: Double? = null,
    val expiryDate: String? = null,
    val underlying: String? = null,
    val openInterest: Long? = null,
    val changeinOpenInterest: Long? = null,
    val totalTradedVolume: Long? = null,
    val impliedVolatility: Double? = null,
    val lastPrice: Double? = null,
    val change: Double? = null,
    val pChange: Double? = null,
    val bidprice: Double? = null,
    val askPrice: Double? = null,
    val underlyingValue: Double? = null
)

@JsonClass(generateAdapter = true)
data class NseAllIndicesResponse(
    val data: List<NseIndexRow>? = null,
    val timestamp: String? = null
)

@JsonClass(generateAdapter = true)
data class NseIndexRow(
    val index: String? = null,
    val indexSymbol: String? = null,
    val last: Double? = null,
    val variation: Double? = null,
    val percentChange: Double? = null,
    val open: Double? = null,
    val high: Double? = null,
    val low: Double? = null,
    val previousClose: Double? = null
)

interface NseIndiaApi {
    @GET("api/option-chain-indices")
    suspend fun getIndexOptionChain(@Query("symbol") symbol: String): NseOptionChainResponse

    @GET("api/option-chain-equities")
    suspend fun getEquityOptionChain(@Query("symbol") symbol: String): NseOptionChainResponse

    @GET("api/allIndices")
    suspend fun getAllIndices(): NseAllIndicesResponse
}

/**
 * Real OkHttp client for nseindia.com with session cookie handshake.
 * Note: NSE enforces Akamai bot/geo checks that may return 401/403 from certain networks;
 * callers should handle failures transparently and surface live status to the user.
 */
object NseIndiaClient {
    private const val BASE_URL = "https://www.nseindia.com/"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val hostCookies = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(hostCookies) {
                for (incoming in cookies) {
                    hostCookies.removeAll { it.name == incoming.name && it.path == incoming.path }
                    hostCookies.add(incoming)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val hostCookies = cookieStore[url.host] ?: return emptyList()
            val now = System.currentTimeMillis()
            synchronized(hostCookies) {
                hostCookies.removeAll { it.expiresAt < now }
                return hostCookies.toList()
            }
        }
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "en-IN,en-US;q=0.9,en;q=0.8")
                .header("Referer", "https://www.nseindia.com/option-chain")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Connection", "keep-alive")
                .build()
            chain.proceed(request)
        }
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val api: NseIndiaApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NseIndiaApi::class.java)
    }

    @Volatile
    private var lastHandshakeMs: Long = 0L

    /**
     * Fetches NSE homepage and option-chain page to populate required session cookies.
     * Returns true if session cookies were obtained successfully.
     */
    fun ensureSessionCookies(forceRefresh: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!forceRefresh && (now - lastHandshakeMs) < 180_000L && cookieStore.isNotEmpty()) {
            return true
        }
        return try {
            val homeReq = Request.Builder()
                .url(BASE_URL)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()
            okHttpClient.newCall(homeReq).execute().use { resp ->
                if (!resp.isSuccessful) return false
            }
            val ocReq = Request.Builder()
                .url("https://www.nseindia.com/option-chain")
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Referer", BASE_URL)
                .build()
            okHttpClient.newCall(ocReq).execute().use { resp ->
                val ok = resp.isSuccessful
                if (ok) lastHandshakeMs = now
                ok
            }
        } catch (_: Exception) {
            false
        }
    }

    fun toNseApiSymbol(symbol: String): String? {
        val clean = symbol.trim().uppercase()
        return when (clean) {
            "^NSEI" -> "NIFTY"
            "^NSEBANK" -> "BANKNIFTY"
            "^CNXFIN" -> "FINNIFTY"
            "^NSEMDCP50" -> "MIDCPNIFTY"
            "^BSESN", "^INDIAVIX" -> null // BSE Sensex & VIX are not on NSE option-chain API
            else -> if (clean.endsWith(".NS")) clean.removeSuffix(".NS") else null
        }
    }

    fun isNseIndexSymbol(symbol: String): Boolean {
        val clean = symbol.trim().uppercase()
        return clean in setOf("^NSEI", "^NSEBANK", "^CNXFIN", "^NSEMDCP50")
    }

    fun officialOptionChainUrl(symbol: String): String {
        val nseSym = toNseApiSymbol(symbol)
        return when {
            symbol.trim().uppercase() == "^BSESN" ->
                "https://www.bseindia.com/markets/Derivatives/DeriReports/OptionChain.aspx"
            nseSym != null ->
                "https://www.nseindia.com/option-chain"
            else ->
                "https://www.nseindia.com/"
        }
    }
}
