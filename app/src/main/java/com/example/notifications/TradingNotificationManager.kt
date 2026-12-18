package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.IndianMarketConfig
import com.example.domain.TradingSignal
import java.util.concurrent.atomic.AtomicInteger

class TradingNotificationManager(private val context: Context) {

    private val notificationIdCounter = AtomicInteger(1001)

    fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val signalsChannel = NotificationChannel(
                CHANNEL_SIGNALS,
                context.getString(R.string.channel_signals_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_signals_desc)
                enableVibration(true)
                enableLights(true)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_alerts_desc)
                enableVibration(true)
            }

            manager.createNotificationChannel(signalsChannel)
            manager.createNotificationChannel(alertsChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun notifySignalFlip(signal: TradingSignal): Boolean {
        if (!hasNotificationPermission()) return false
        val c = signal.primaryContract
        val title = "${signal.displaySymbol} · ${signal.signalType.displayLabel} (${signal.conviction}%)"
        val body = "${c.contractTitle} | Buy ${fmt(c.optionEntry)} · SL ${fmt(c.optionStopLoss)} · T1 ${fmt(c.optionTarget1)}"
        return postNotification(
            channelId = CHANNEL_SIGNALS,
            title = title,
            body = body,
            symbol = signal.symbol
        )
    }

    fun notifyPriceOrRuleAlert(symbol: String, title: String, body: String): Boolean {
        if (!hasNotificationPermission()) return false
        return postNotification(
            channelId = CHANNEL_ALERTS,
            title = title,
            body = body,
            symbol = symbol
        )
    }

    fun notifyTargetOrStopHit(symbol: String, statusLabel: String, body: String): Boolean {
        if (!hasNotificationPermission()) return false
        val name = IndianMarketConfig.displaySymbol(symbol)
        return postNotification(
            channelId = CHANNEL_SIGNALS,
            title = "$name · $statusLabel",
            body = body,
            symbol = symbol
        )
    }

    fun sendTestNotification(sampleSignal: TradingSignal?): Boolean {
        if (!hasNotificationPermission()) return false
        val symbol = sampleSignal?.symbol ?: "^NSEI"
        val title = sampleSignal?.let {
            "SignalEdge Test · ${it.displaySymbol} ${it.signalType.displayLabel}"
        } ?: "SignalEdge India Test Alert"
        val body = sampleSignal?.let {
            val c = it.primaryContract
            "${c.contractTitle} | Buy ${fmt(c.optionEntry)} · SL ${fmt(c.optionStopLoss)} · T1 ${fmt(c.optionTarget1)}"
        } ?: "Real-time NSE/BSE CE/PE buy, sell, stop-loss, and target alerts are active."

        return postNotification(
            channelId = CHANNEL_SIGNALS,
            title = title,
            body = body,
            symbol = symbol
        )
    }

    private fun postNotification(
        channelId: String,
        title: String,
        body: String,
        symbol: String
    ): Boolean {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SYMBOL, symbol)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            symbol.hashCode() + notificationIdCounter.get(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationIdCounter.incrementAndGet(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun fmt(v: Double): String = IndianMarketConfig.formatInr(v)

    companion object {
        const val CHANNEL_SIGNALS = "signaledge_trading_signals"
        const val CHANNEL_ALERTS = "signaledge_price_alerts"
        const val EXTRA_SYMBOL = "extra_symbol"
    }
}
