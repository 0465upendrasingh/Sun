package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object IndianMarketConfig {

    // Approximate India 91-day T-bill / MIBOR risk-free rate for Black-Scholes
    const val RISK_FREE_RATE = 0.068

    private val INDEX_SYMBOLS = setOf(
        "^NSEI",
        "^NSEBANK",
        "^BSESN",
        "^CNXFIN",
        "^NSEMDCP50",
        "^INDIAVIX"
    )

    private val DISPLAY_NAMES = mapOf(
        "^NSEI" to "NIFTY",
        "^NSEBANK" to "BANKNIFTY",
        "^BSESN" to "SENSEX",
        "^CNXFIN" to "FINNIFTY",
        "^NSEMDCP50" to "MIDCPNIFTY",
        "^INDIAVIX" to "INDIA VIX"
    )

    private val EXCHANGE_LABELS = mapOf(
        "^NSEI" to "NSE IDX",
        "^NSEBANK" to "NSE IDX",
        "^CNXFIN" to "NSE IDX",
        "^NSEMDCP50" to "NSE IDX",
        "^INDIAVIX" to "NSE VIX",
        "^BSESN" to "BSE IDX"
    )

    // Standard NSE/BSE F&O lot sizes (subject to periodic exchange revisions)
    private val LOT_SIZES = mapOf(
        "^NSEI" to 65,
        "^NSEBANK" to 30,
        "^CNXFIN" to 60,
        "^NSEMDCP50" to 120,
        "^BSESN" to 20,
        "RELIANCE.NS" to 250,
        "HDFCBANK.NS" to 550,
        "ICICIBANK.NS" to 700,
        "SBIN.NS" to 750,
        "INFY.NS" to 400,
        "TCS.NS" to 175,
        "TATAMOTORS.NS" to 550,
        "BHARTIARTL.NS" to 475,
        "LT.NS" to 150,
        "ITC.NS" to 1600,
        "KOTAKBANK.NS" to 400,
        "AXISBANK.NS" to 625,
        "BAJFINANCE.NS" to 125,
        "MARUTI.NS" to 50,
        "ADANIENT.NS" to 300,
        "SUNPHARMA.NS" to 350,
        "WIPRO.NS" to 1500,
        "HINDUNILVR.NS" to 300,
        "TATASTEEL.NS" to 5500,
        "M&M.NS" to 200,
        "NTPC.NS" to 1500,
        "POWERGRID.NS" to 1800,
        "TITAN.NS" to 175,
        "HCLTECH.NS" to 350,
        "ULTRACEMCO.NS" to 50,
        "ONGC.NS" to 1925,
        "COALINDIA.NS" to 1350,
        "JSWSTEEL.NS" to 675,
        "TRENT.NS" to 100
    )

    val DEFAULT_CAPITAL_OPTIONS = listOf(10_000.0, 25_000.0, 50_000.0, 100_000.0, 250_000.0)

    val POPULAR_FO_SUGGESTIONS: List<Pair<String, String>> = listOf(
        "^CNXFIN" to "Nifty Financial Services",
        "^NSEMDCP50" to "Nifty Midcap Select",
        "SBIN.NS" to "State Bank of India",
        "TATAMOTORS.NS" to "Tata Motors Ltd",
        "AXISBANK.NS" to "Axis Bank Ltd",
        "BAJFINANCE.NS" to "Bajaj Finance Ltd",
        "BHARTIARTL.NS" to "Bharti Airtel Ltd",
        "LT.NS" to "Larsen & Toubro Ltd",
        "ITC.NS" to "ITC Ltd",
        "WIPRO.NS" to "Wipro Ltd",
        "ADANIENT.NS" to "Adani Enterprises Ltd",
        "MARUTI.NS" to "Maruti Suzuki India"
    )

    fun isIndexSymbol(symbol: String): Boolean =
        symbol.trim().uppercase(Locale.US) in INDEX_SYMBOLS

    fun isTradableOptionSymbol(symbol: String): Boolean =
        symbol.trim().uppercase(Locale.US) != "^INDIAVIX"

    fun hasWeeklyExpiry(symbol: String): Boolean {
        val clean = symbol.trim().uppercase(Locale.US)
        return clean == "^NSEI" || clean == "^BSESN"
    }

    fun isBseIndex(symbol: String): Boolean =
        symbol.trim().uppercase(Locale.US) == "^BSESN"

    fun displaySymbol(symbol: String): String {
        val clean = symbol.trim().uppercase(Locale.US)
        DISPLAY_NAMES[clean]?.let { return it }
        return clean.removeSuffix(".NS").removeSuffix(".BO")
    }

    fun exchangeBadge(symbol: String): String {
        val clean = symbol.trim().uppercase(Locale.US)
        EXCHANGE_LABELS[clean]?.let { return it }
        return when {
            clean.endsWith(".BO") -> "BSE F&O"
            clean.endsWith(".NS") -> "NSE F&O"
            else -> "NSE"
        }
    }

    fun normalizeInputSymbol(raw: String): String {
        val clean = raw.trim().uppercase(Locale.US)
        if (clean.isEmpty()) return clean
        return when (clean) {
            "NIFTY", "NIFTY50", "NIFTY 50" -> "^NSEI"
            "BANKNIFTY", "NIFTYBANK", "BANK NIFTY" -> "^NSEBANK"
            "SENSEX", "BSESENSEX" -> "^BSESN"
            "FINNIFTY", "NIFTYFIN", "FIN NIFTY" -> "^CNXFIN"
            "MIDCPNIFTY", "MIDCAPNIFTY" -> "^NSEMDCP50"
            "INDIAVIX", "VIX" -> "^INDIAVIX"
            else -> {
                if (clean.startsWith("^") || clean.contains(".")) clean else "$clean.NS"
            }
        }
    }

    fun lotSizeForSymbol(symbol: String, spotPrice: Double = 0.0): Int {
        val clean = symbol.trim().uppercase(Locale.US)
        LOT_SIZES[clean]?.let { return it }
        // Approximate fallback matching SEBI ₹5L–₹10L stock F&O contract value band
        return if (spotPrice > 0.0) {
            when {
                spotPrice >= 10_000.0 -> 50
                spotPrice >= 5_000.0 -> 100
                spotPrice >= 2_500.0 -> 200
                spotPrice >= 1_000.0 -> 400
                spotPrice >= 500.0 -> 750
                spotPrice >= 200.0 -> 1500
                else -> 3000
            }
        } else {
            250
        }
    }

    fun strikeStepFor(symbol: String, spot: Double): Double {
        val clean = symbol.trim().uppercase(Locale.US)
        return when (clean) {
            "^NSEI", "^CNXFIN" -> 50.0
            "^NSEBANK", "^BSESN" -> 100.0
            "^NSEMDCP50" -> 25.0
            else -> when {
                spot < 100.0 -> 1.0
                spot < 250.0 -> 2.5
                spot < 500.0 -> 5.0
                spot < 1_000.0 -> 10.0
                spot < 2_500.0 -> 20.0
                spot < 5_000.0 -> 50.0
                spot < 10_000.0 -> 100.0
                spot < 25_000.0 -> 250.0
                else -> 500.0
            }
        }
    }

    fun formatInr(value: Double, decimals: Int = 2, showSign: Boolean = false): String {
        val negative = value < 0.0
        val absVal = abs(value)
        val rounded = if (decimals == 0) absVal.roundToLong().toDouble() else absVal
        val grouped = formatIndianGrouping(rounded, decimals)
        val prefix = when {
            negative -> "-₹"
            showSign -> "+₹"
            else -> "₹"
        }
        return "$prefix$grouped"
    }

    fun formatCompactInr(value: Double): String {
        val absVal = abs(value)
        val sign = if (value < 0.0) "-" else ""
        return when {
            absVal >= 10_000_000.0 -> "${sign}₹${String.format(Locale.US, "%.2f", absVal / 10_000_000.0)}Cr"
            absVal >= 100_000.0 -> "${sign}₹${String.format(Locale.US, "%.2f", absVal / 100_000.0)}L"
            else -> formatInr(value, decimals = 0)
        }
    }

    private fun formatIndianGrouping(value: Double, decimals: Int): String {
        val pattern = if (decimals > 0) "0.${"0".repeat(decimals)}" else "0"
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        val raw = df.format(value)
        val parts = raw.split(".")
        val intPart = parts[0]
        val fracPart = if (parts.size > 1) ".${parts[1]}" else ""

        if (intPart.length <= 3) return "$intPart$fracPart"

        val lastThree = intPart.takeLast(3)
        val remaining = intPart.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            sb.append(remaining[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return "${sb.reverse()},$lastThree$fracPart"
    }
}
