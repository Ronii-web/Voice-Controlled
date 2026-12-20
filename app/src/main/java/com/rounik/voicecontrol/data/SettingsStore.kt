package com.rounik.voicecontrol.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val activeModelId: String = DEFAULT_MODEL_ID,
    val wakeWordEnabled: Boolean = true,
    val wakeWord: String = DEFAULT_WAKE_WORD,
    val awakeWindowSeconds: Int = 8,
    val lowVoiceBoostGain: Float = 6.0f,
    val vadThreshold: Float = 0.18f,
    val minSilenceSeconds: Float = 0.35f,
    val voiceFeedbackEnabled: Boolean = true,
    val wakeChimeEnabled: Boolean = true,
    val ocrFallbackEnabled: Boolean = true,
    val highlightOverlayEnabled: Boolean = true,
    val confirmDestructiveActions: Boolean = true,
    val swipeDistancePercent: Float = 0.62f,
    val swipeDurationMs: Long = 280L,
    val launchInstalledAppsFallback: Boolean = true
) {
    companion object {
        const val DEFAULT_MODEL_ID = "whisper-base-en-int8"
        const val DEFAULT_WAKE_WORD = "roni"
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "voice_control_settings_v4",
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings
        get() = _settings.value

    private fun load(): AppSettings = AppSettings(
        activeModelId = prefs.getString("active_model_id", AppSettings.DEFAULT_MODEL_ID)
            ?: AppSettings.DEFAULT_MODEL_ID,
        wakeWordEnabled = prefs.getBoolean("wake_word_enabled", true),
        wakeWord = prefs.getString("wake_word", AppSettings.DEFAULT_WAKE_WORD)
            ?.trim()?.lowercase()?.ifBlank { AppSettings.DEFAULT_WAKE_WORD }
            ?: AppSettings.DEFAULT_WAKE_WORD,
        awakeWindowSeconds = prefs.getInt("awake_window_seconds", 8).coerceIn(3, 20),
        lowVoiceBoostGain = prefs.getFloat("low_voice_boost_gain", 6.0f).coerceIn(1.0f, 12.0f),
        vadThreshold = prefs.getFloat("vad_threshold", 0.18f).coerceIn(0.10f, 0.80f),
        minSilenceSeconds = prefs.getFloat("min_silence_seconds", 0.35f).coerceIn(0.20f, 1.00f),
        voiceFeedbackEnabled = prefs.getBoolean("voice_feedback_enabled", true),
        wakeChimeEnabled = prefs.getBoolean("wake_chime_enabled", true),
        ocrFallbackEnabled = prefs.getBoolean("ocr_fallback_enabled", true),
        highlightOverlayEnabled = prefs.getBoolean("highlight_overlay_enabled", true),
        confirmDestructiveActions = prefs.getBoolean("confirm_destructive_actions", true),
        swipeDistancePercent = prefs.getFloat("swipe_distance_percent", 0.62f).coerceIn(0.25f, 0.85f),
        swipeDurationMs = prefs.getLong("swipe_duration_ms", 280L).coerceIn(120L, 900L),
        launchInstalledAppsFallback = prefs.getBoolean("launch_installed_apps_fallback", true)
    )

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString("active_model_id", next.activeModelId)
            .putBoolean("wake_word_enabled", next.wakeWordEnabled)
            .putString("wake_word", next.wakeWord)
            .putInt("awake_window_seconds", next.awakeWindowSeconds)
            .putFloat("low_voice_boost_gain", next.lowVoiceBoostGain)
            .putFloat("vad_threshold", next.vadThreshold)
            .putFloat("min_silence_seconds", next.minSilenceSeconds)
            .putBoolean("voice_feedback_enabled", next.voiceFeedbackEnabled)
            .putBoolean("wake_chime_enabled", next.wakeChimeEnabled)
            .putBoolean("ocr_fallback_enabled", next.ocrFallbackEnabled)
            .putBoolean("highlight_overlay_enabled", next.highlightOverlayEnabled)
            .putBoolean("confirm_destructive_actions", next.confirmDestructiveActions)
            .putFloat("swipe_distance_percent", next.swipeDistancePercent)
            .putLong("swipe_duration_ms", next.swipeDurationMs)
            .putBoolean("launch_installed_apps_fallback", next.launchInstalledAppsFallback)
            .apply()
    }
}
