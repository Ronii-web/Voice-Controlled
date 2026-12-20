package com.rounik.voicecontrol

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.rounik.voicecontrol.data.CommandAliasEntity
import com.rounik.voicecontrol.service.VoiceControlForegroundService
import com.rounik.voicecontrol.state.VoiceControlRuntime
import com.rounik.voicecontrol.ui.PermissionHelper
import com.rounik.voicecontrol.ui.PermissionStatusSnapshot
import com.rounik.voicecontrol.ui.VoiceControlRootScreen
import com.rounik.voicecontrol.ui.theme.VoiceControlTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val app: VoiceControlApp
        get() = application as VoiceControlApp

    private var permissionSnapshot by mutableStateOf(
        PermissionStatusSnapshot(
            hasMicrophone = false,
            hasNotifications = false,
            accessibilityEnabled = false,
            canWriteSettings = false
        )
    )

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshEnvironmentState()
        if (granted) {
            VoiceControlForegroundService.start(this)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshEnvironmentState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshEnvironmentState()

        setContent {
            VoiceControlTheme {
                val runtime by VoiceControlRuntime.uiState.collectAsState()
                val settings by app.settingsStore.settings.collectAsState()
                val aliases by app.database.commandAliasDao().observeAll().collectAsState(initial = emptyList())
                val history by app.database.commandHistoryDao().observeRecent().collectAsState(initial = emptyList())

                VoiceControlRootScreen(
                    runtime = runtime,
                    settings = settings,
                    permissions = permissionSnapshot,
                    aliases = aliases,
                    history = history,
                    onStartListening = { startVoiceControl() },
                    onStopListening = { VoiceControlForegroundService.stop(this) },
                    onTogglePause = { VoiceControlForegroundService.togglePause(this) },
                    onApplyEngineSettings = { VoiceControlForegroundService.reloadEngine(this) },
                    onRequestMicPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenAccessibilitySettings = {
                        PermissionHelper.openAccessibilitySettings(this)
                    },
                    onOpenWriteSettings = {
                        PermissionHelper.openWriteSettings(this)
                    },
                    onSimulateCommand = { text ->
                        lifecycleScope.launch {
                            app.commandCoordinator.processSpokenText(
                                rawSpeech = text,
                                confidence = 1.0f,
                                bypassWakeWord = true
                            )
                        }
                    },
                    onAddCustomAlias = { phrase, action, defaultTarget ->
                        lifecycleScope.launch {
                            app.database.commandAliasDao().upsert(
                                CommandAliasEntity(
                                    phrase = phrase.lowercase().trim(),
                                    actionName = action.name,
                                    defaultTarget = defaultTarget,
                                    isCustom = true
                                )
                            )
                        }
                    },
                    onDeleteAlias = { id ->
                        lifecycleScope.launch {
                            app.database.commandAliasDao().deleteById(id)
                        }
                    },
                    onClearHistory = {
                        lifecycleScope.launch {
                            app.database.commandHistoryDao().clearAll()
                        }
                    },
                    onUpdateSettings = { transform ->
                        app.settingsStore.update(transform)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshEnvironmentState()
    }

    private fun startVoiceControl() {
        refreshEnvironmentState()
        if (!permissionSnapshot.hasMicrophone) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionSnapshot.hasNotifications) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        VoiceControlForegroundService.start(this)
    }

    private fun refreshEnvironmentState() {
        permissionSnapshot = PermissionHelper.snapshot(this)
        VoiceControlRuntime.update { state ->
            state.copy(accessibilityConnected = permissionSnapshot.accessibilityEnabled)
        }
    }
}
