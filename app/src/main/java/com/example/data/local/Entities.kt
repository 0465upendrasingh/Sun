package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watchlist_symbols")
data class WatchlistSymbolEntity(
    @PrimaryKey val symbol: String,
    val companyName: String,
    val sortOrder: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_quotes")
data class CachedQuoteEntity(
    @PrimaryKey val symbol: String,
    val companyName: String,
    val price: Double,
    val previousClose: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val volume: Long,
    val marketState: String,
    val currency: String,
    val timestampMs: Long,
    val intradayJson: String,
    val dailyJson: String
)

@Entity(tableName = "signal_history")
data class SignalHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val signalType: String,
    val contractLabel: String,
    val entryPrice: Double,
    val stopLossPrice: Double,
    val target1Price: Double,
    val target2Price: Double,
    val status: String,
    val note: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "alert_rules")
data class AlertRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val ruleType: String,
    val threshold: Double,
    val isEnabled: Boolean = true,
    val lastTriggeredMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)
