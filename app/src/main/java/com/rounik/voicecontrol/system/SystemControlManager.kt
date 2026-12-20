package com.rounik.voicecontrol.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.rounik.voicecontrol.accessibility.MatchOrdering

data class ActionOutcome(
    val succeeded: Boolean,
    val message: String,
    val enteredSelectionMode: Boolean = false
)

class SystemControlManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun volumeUp(): ActionOutcome {
        return try {
            audioManager.adjustSuggestedStreamVolume(
                AudioManager.ADJUST_RAISE,
                AudioManager.USE_DEFAULT_STREAM_TYPE,
                AudioManager.FLAG_SHOW_UI
            )
            ActionOutcome(true, "Volume increased")
        } catch (e: Throwable) {
            ActionOutcome(false, "Unable to increase volume: ${e.message}")
        }
    }

    fun volumeDown(): ActionOutcome {
        return try {
            audioManager.adjustSuggestedStreamVolume(
                AudioManager.ADJUST_LOWER,
                AudioManager.USE_DEFAULT_STREAM_TYPE,
                AudioManager.FLAG_SHOW_UI
            )
            ActionOutcome(true, "Volume decreased")
        } catch (e: Throwable) {
            ActionOutcome(false, "Unable to decrease volume: ${e.message}")
        }
    }

    fun toggleMute(): ActionOutcome {
        return try {
            audioManager.adjustSuggestedStreamVolume(
                AudioManager.ADJUST_TOGGLE_MUTE,
                AudioManager.USE_DEFAULT_STREAM_TYPE,
                AudioManager.FLAG_SHOW_UI
            )
            ActionOutcome(true, "Volume mute toggled")
        } catch (e: Throwable) {
            ActionOutcome(false, "Unable to toggle mute: ${e.message}")
        }
    }

    fun adjustBrightness(deltaPercent: Int): ActionOutcome {
        if (!Settings.System.canWrite(context)) {
            return ActionOutcome(
                false,
                "Modify System Settings permission is needed to change brightness"
            )
        }
        return try {
            val current = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128
            )
            val currentPct = ((current / 255f) * 100f).toInt()
            val targetPct = (currentPct + deltaPercent).coerceIn(5, 100)
            setBrightnessPercent(targetPct)
        } catch (e: Throwable) {
            ActionOutcome(false, "Unable to adjust brightness: ${e.message}")
        }
    }

    fun setBrightnessPercent(percent: Int): ActionOutcome {
        if (!Settings.System.canWrite(context)) {
            return ActionOutcome(
                false,
                "Modify System Settings permission is needed to set brightness"
            )
        }
        return try {
            val clamped = percent.coerceIn(5, 100)
            val value = ((clamped / 100f) * 255f).toInt().coerceIn(10, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
            ActionOutcome(true, "Brightness set to $clamped percent")
        } catch (e: Throwable) {
            ActionOutcome(false, "Unable to set brightness: ${e.message}")
        }
    }

    fun tryLaunchInstalledApp(targetName: String): ActionOutcome? {
        val normalizedTarget = MatchOrdering.normalizeForSearch(targetName)
        if (normalizedTarget.isBlank()) return null

        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val bestMatch = activities
            .mapNotNull { info ->
                val label = info.loadLabel(pm)?.toString().orEmpty()
                val score = MatchOrdering.scoreTextMatch(label, normalizedTarget)
                if (score > 0) Triple(info, label, score) else null
            }
            .sortedWith(
                compareByDescending<Triple<android.content.pm.ResolveInfo, String, Int>> { it.third }
                    .thenBy { it.second.length }
            )
            .firstOrNull()
            ?: return null

        val packageName = bestMatch.first.activityInfo.packageName
        val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: return null
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            ActionOutcome(true, "Opened ${bestMatch.second}")
        } catch (e: Throwable) {
            ActionOutcome(false, "Could not launch ${bestMatch.second}: ${e.message}")
        }
    }
}
