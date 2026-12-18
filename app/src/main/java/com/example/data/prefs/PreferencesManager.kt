package com.example.data.prefs

import android.content.Context
import com.example.domain.RiskProfile
import com.example.domain.ThemeMode
import com.example.domain.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadPreferences())
    val state: StateFlow<UserPreferences> = _state.asStateFlow()

    private fun loadPreferences(): UserPreferences {
        val polling = prefs.getInt(KEY_POLLING_SEC, 30)
        val signalFlips = prefs.getBoolean(KEY_SIGNAL_FLIPS, true)
        val slTarget = prefs.getBoolean(KEY_SL_TARGET, true)
        val volatility = prefs.getBoolean(KEY_VOLATILITY, true)
        val nseOfficial = prefs.getBoolean(KEY_NSE_OFFICIAL, true)
        val riskName = prefs.getString(KEY_RISK_PROFILE, RiskProfile.BALANCED.name)
        val capitalInr = prefs.getFloat(KEY_CAPITAL_INR, 50_000f).toDouble()
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)

        return UserPreferences(
            pollingIntervalSeconds = polling,
            signalFlipAlertsEnabled = signalFlips,
            stopLossTargetAlertsEnabled = slTarget,
            volatilityAlertsEnabled = volatility,
            nseOfficialEnabled = nseOfficial,
            riskProfile = runCatching { RiskProfile.valueOf(riskName ?: "") }.getOrDefault(RiskProfile.BALANCED),
            capitalPerTrade = capitalInr.coerceAtLeast(5_000.0),
            themeMode = runCatching { ThemeMode.valueOf(themeName ?: "") }.getOrDefault(ThemeMode.DARK)
        )
    }

    fun updatePollingInterval(seconds: Int) {
        prefs.edit().putInt(KEY_POLLING_SEC, seconds).apply()
        _state.value = _state.value.copy(pollingIntervalSeconds = seconds)
    }

    fun setSignalFlipAlerts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SIGNAL_FLIPS, enabled).apply()
        _state.value = _state.value.copy(signalFlipAlertsEnabled = enabled)
    }

    fun setStopLossTargetAlerts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SL_TARGET, enabled).apply()
        _state.value = _state.value.copy(stopLossTargetAlertsEnabled = enabled)
    }

    fun setVolatilityAlerts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOLATILITY, enabled).apply()
        _state.value = _state.value.copy(volatilityAlertsEnabled = enabled)
    }

    fun setRiskProfile(profile: RiskProfile) {
        prefs.edit().putString(KEY_RISK_PROFILE, profile.name).apply()
        _state.value = _state.value.copy(riskProfile = profile)
    }

    fun setCapitalPerTrade(amount: Double) {
        val safe = amount.coerceIn(5_000.0, 2_500_000.0)
        prefs.edit().putFloat(KEY_CAPITAL_INR, safe.toFloat()).apply()
        _state.value = _state.value.copy(capitalPerTrade = safe)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setNseOfficialEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NSE_OFFICIAL, enabled).apply()
        _state.value = _state.value.copy(nseOfficialEnabled = enabled)
    }

    companion object {
        private const val PREFS_NAME = "signaledge_prefs"
        private const val KEY_POLLING_SEC = "polling_interval_sec"
        private const val KEY_SIGNAL_FLIPS = "signal_flips_enabled"
        private const val KEY_SL_TARGET = "sl_target_enabled"
        private const val KEY_VOLATILITY = "volatility_enabled"
        private const val KEY_NSE_OFFICIAL = "nse_official_enabled"
        private const val KEY_RISK_PROFILE = "risk_profile"
        private const val KEY_CAPITAL_INR = "capital_per_trade_inr"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
