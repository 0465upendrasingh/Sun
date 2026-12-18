package com.example

import android.app.Application
import com.example.data.MarketRepository
import com.example.data.local.AppDatabase
import com.example.data.prefs.PreferencesManager
import com.example.notifications.TradingNotificationManager

class SignalEdgeApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var preferencesManager: PreferencesManager
        private set
    lateinit var notificationManager: TradingNotificationManager
        private set
    lateinit var marketRepository: MarketRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        notificationManager = TradingNotificationManager(this).also {
            it.createChannels()
        }
        marketRepository = MarketRepository(
            watchlistDao = database.watchlistDao(),
            cachedQuoteDao = database.cachedQuoteDao(),
            signalHistoryDao = database.signalHistoryDao(),
            alertRuleDao = database.alertRuleDao(),
            notificationManager = notificationManager
        )
    }
}
