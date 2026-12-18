package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WatchlistSymbolEntity::class,
        CachedQuoteEntity::class,
        SignalHistoryEntity::class,
        AlertRuleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchlistDao(): WatchlistDao
    abstract fun cachedQuoteDao(): CachedQuoteDao
    abstract fun signalHistoryDao(): SignalHistoryDao
    abstract fun alertRuleDao(): AlertRuleDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        // Strictly Indian NSE/BSE indices & liquid F&O stocks
        val DEFAULT_WATCHLIST = listOf(
            WatchlistSymbolEntity("^NSEI", "NIFTY 50 Index", 0),
            WatchlistSymbolEntity("^NSEBANK", "NIFTY Bank Index", 1),
            WatchlistSymbolEntity("^BSESN", "BSE SENSEX Index", 2),
            WatchlistSymbolEntity("^CNXFIN", "NIFTY Financial Services", 3),
            WatchlistSymbolEntity("RELIANCE.NS", "Reliance Industries Ltd", 4),
            WatchlistSymbolEntity("HDFCBANK.NS", "HDFC Bank Ltd", 5),
            WatchlistSymbolEntity("ICICIBANK.NS", "ICICI Bank Ltd", 6),
            WatchlistSymbolEntity("INFY.NS", "Infosys Ltd", 7),
            WatchlistSymbolEntity("TCS.NS", "Tata Consultancy Services", 8),
            WatchlistSymbolEntity("SBIN.NS", "State Bank of India", 9)
        )

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "signaledge.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
