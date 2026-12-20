package com.rounik.voicecontrol.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.rounik.voicecontrol.accessibility.VoiceAccessibilityService

data class PermissionStatusSnapshot(
    val hasMicrophone: Boolean,
    val hasNotifications: Boolean,
    val accessibilityEnabled: Boolean,
    val canWriteSettings: Boolean
)

object PermissionHelper {

    fun snapshot(context: Context): PermissionStatusSnapshot {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val a11yEnabled = VoiceAccessibilityService.instance != null ||
            isAccessibilityServiceEnabledInSettings(context)

        val canWrite = Settings.System.canWrite(context)

        return PermissionStatusSnapshot(
            hasMicrophone = hasMic,
            hasNotifications = hasNotifications,
            accessibilityEnabled = a11yEnabled,
            canWriteSettings = canWrite
        )
    }

    private fun isAccessibilityServiceEnabledInSettings(context: Context): Boolean {
        val expected = ComponentName(context, VoiceAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentName = ComponentName.unflattenFromString(splitter.next())
            if (componentName == expected) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openWriteSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
