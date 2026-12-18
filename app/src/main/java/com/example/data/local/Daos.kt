package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlist_symbols ORDER BY sortOrder ASC, addedAtMs ASC")
    fun observeWatchlist(): Flow<List<WatchlistSymbolEntity>>

    @Query("SELECT * FROM watchlist_symbols ORDER BY sortOrder ASC, addedAtMs ASC")
    suspend fun getWatchlistOnce(): List<WatchlistSymbolEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WatchlistSymbolEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<WatchlistSymbolEntity>)

    @Query("DELETE FROM watchlist_symbols WHERE symbol = :symbol")
    suspend fun deleteBySymbol(symbol: String)

    @Query("DELETE FROM watchlist_symbols")
    suspend fun clearAll()
}

@Dao
interface CachedQuoteDao {
    @Query("SELECT * FROM cached_quotes")
    suspend fun getAllOnce(): List<CachedQuoteEntity>

    @Query("SELECT * FROM cached_quotes WHERE symbol = :symbol LIMIT 1")
    suspend fun getBySymbol(symbol: String): CachedQuoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CachedQuoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedQuoteEntity)
}

@Dao
interface SignalHistoryDao {
    @Query("SELECT * FROM signal_history ORDER BY timestampMs DESC LIMIT 100")
    fun observeHistory(): Flow<List<SignalHistoryEntity>>

    @Query("SELECT * FROM signal_history WHERE status = 'ACTIVE'")
    suspend fun getActiveSignals(): List<SignalHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SignalHistoryEntity): Long

    @Query("UPDATE signal_history SET status = :status, note = :note WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, note: String)

    @Query("DELETE FROM signal_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM signal_history")
    suspend fun clearHistory()
}

@Dao
interface AlertRuleDao {
    @Query("SELECT * FROM alert_rules ORDER BY createdAtMs DESC")
    fun observeRules(): Flow<List<AlertRuleEntity>>

    @Query("SELECT * FROM alert_rules WHERE isEnabled = 1")
    suspend fun getEnabledRulesOnce(): List<AlertRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: AlertRuleEntity): Long

    @Query("UPDATE alert_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE alert_rules SET lastTriggeredMs = :timestampMs WHERE id = :id")
    suspend fun markTriggered(id: Long, timestampMs: Long)

    @Query("DELETE FROM alert_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}
