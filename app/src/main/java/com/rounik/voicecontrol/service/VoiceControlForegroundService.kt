package com.rounik.voicecontrol.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rounik.voicecontrol.MainActivity
import com.rounik.voicecontrol.R
import com.rounik.voicecontrol.VoiceControlApp
import com.rounik.voicecontrol.speech.SherpaSpeechEngine
import com.rounik.voicecontrol.state.ModelLoadState
import com.rounik.voicecontrol.state.VoiceControlRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceControlForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var speechEngine: SherpaSpeechEngine? = null
    private var userPaused = false
    private var ttsPaused = false

    private val app: VoiceControlApp
        get() = application as VoiceControlApp

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        app.setTtsPauseHandler { speaking ->
            ttsPaused = speaking
            applyPauseState()
        }
        app.commandCoordinator.onStopListeningRequested = {
            stopSelfCleanly()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                userPaused = !userPaused
                applyPauseState()
                updateNotification(if (userPaused) "Listening paused" else idleNotificationText())
                return START_STICKY
            }
            ACTION_RELOAD_ENGINE -> {
                startForegroundWithMic("Applying updated microphone sensitivity...")
                startSpeechEngine()
                return START_STICKY
            }
            else -> {
                if (!hasRecordAudioPermission()) {
                    VoiceControlRuntime.update {
                        it.copy(
                            serviceRunning = false,
                            isListening = false,
                            statusMessage = "Microphone permission is required to listen"
                        )
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }
                userPaused = false
                startForegroundWithMic("Loading Whisper base.en offline model...")
                VoiceControlRuntime.update {
                    it.copy(
                        serviceRunning = true,
                        statusMessage = "Loading Whisper base.en offline model..."
                    )
                }
                if (speechEngine == null) {
                    startSpeechEngine()
                } else {
                    applyPauseState()
                }
                return START_STICKY
            }
        }
    }

    private fun idleNotificationText(): String {
        val settings = app.settingsStore.current
        return if (settings.wakeWordEnabled) {
            "Say '${settings.wakeWord.replaceFirstChar { it.uppercase() }}' followed by your command"
        } else {
            "Listening offline — speak a command"
        }
    }

    private fun startSpeechEngine() {
        serviceScope.launch {
            shutdownSpeechEngine()
            val settings = app.settingsStore.current
            val modelId = settings.activeModelId

            VoiceControlRuntime.update {
                it.copy(
                    modelState = ModelLoadState.Loading(modelId),
                    isListening = false,
                    statusMessage = "Loading Whisper base.en offline model..."
                )
            }
            updateNotification("Loading Whisper base.en offline model...")

            val engine = SherpaSpeechEngine(
                context = this@VoiceControlForegroundService,
                lowVoiceBoostGain = settings.lowVoiceBoostGain,
                vadThreshold = settings.vadThreshold,
                minSilenceSeconds = settings.minSilenceSeconds,
                onMicLevel = { level, speechActive ->
                    VoiceControlRuntime.update {
                        it.copy(micLevel = level, isSpeechActive = speechActive)
                    }
                },
                onTranscribingChanged = { transcribing ->
                    VoiceControlRuntime.update {
                        it.copy(isTranscribing = transcribing)
                    }
                },
                onTranscript = { heardText ->
                    serviceScope.launch {
                        VoiceControlRuntime.update { it.copy(lastHeardText = heardText) }
                        val summary = app.commandCoordinator.processSpokenText(
                            rawSpeech = heardText,
                            bypassWakeWord = false
                        )
                        if (summary != null) {
                            updateNotification("${summary.feedback}")
                        } else if (VoiceControlRuntime.current.isWakeActive) {
                            updateNotification("AWAKE — Speak your command now...")
                        }
                    }
                },
                onError = { errMsg ->
                    VoiceControlRuntime.update {
                        it.copy(
                            isListening = false,
                            modelState = ModelLoadState.Error(errMsg),
                            statusMessage = "Speech engine error: $errMsg"
                        )
                    }
                    updateNotification("Voice engine stopped — tap to restart")
                }
            )

            val initResult = withContext(Dispatchers.IO) {
                engine.initialize().mapCatching {
                    engine.start().getOrThrow()
                }
            }

            initResult.onSuccess {
                speechEngine = engine
                applyPauseState()
                val readyMsg = idleNotificationText()
                VoiceControlRuntime.update {
                    it.copy(
                        serviceRunning = true,
                        isListening = !userPaused,
                        modelState = ModelLoadState.Ready(modelId),
                        statusMessage = readyMsg
                    )
                }
                updateNotification(readyMsg)
            }.onFailure { err ->
                engine.stopAndRelease()
                VoiceControlRuntime.update {
                    it.copy(
                        isListening = false,
                        modelState = ModelLoadState.Error(err.message ?: "Failed to start Whisper"),
                        statusMessage = "Could not start speech engine: ${err.message}"
                    )
                }
                updateNotification("Speech engine failed to start")
            }
        }
    }

    private fun applyPauseState() {
        val paused = userPaused || ttsPaused
        speechEngine?.setPaused(paused)
        VoiceControlRuntime.update {
            it.copy(
                isListening = speechEngine != null && !userPaused,
                isPausedForTts = ttsPaused,
                micLevel = if (paused) 0f else it.micLevel,
                isSpeechActive = if (paused) false else it.isSpeechActive,
                statusMessage = when {
                    userPaused -> "Listening paused"
                    ttsPaused -> "Speaking feedback (mic muted)"
                    it.isWakeActive -> "AWAKE — Speak your command now..."
                    speechEngine != null -> idleNotificationText()
                    else -> it.statusMessage
                }
            )
        }
    }

    private fun stopSelfCleanly() {
        shutdownSpeechEngine()
        VoiceControlRuntime.update {
            it.copy(
                serviceRunning = false,
                isListening = false,
                isWakeActive = false,
                isSpeechActive = false,
                isTranscribing = false,
                isPausedForTts = false,
                micLevel = 0f,
                statusMessage = "Voice control stopped"
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun shutdownSpeechEngine() {
        speechEngine?.stopAndRelease()
        speechEngine = null
    }

    override fun onDestroy() {
        app.setTtsPauseHandler(null)
        app.commandCoordinator.onStopListeningRequested = null
        shutdownSpeechEngine()
        serviceScope.cancel()
        VoiceControlRuntime.update {
            it.copy(
                serviceRunning = false,
                isListening = false,
                isWakeActive = false,
                isSpeechActive = false,
                isTranscribing = false,
                isPausedForTts = false,
                micLevel = 0f
            )
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun startForegroundWithMic(contentText: String) {
        val notification = buildNotification(contentText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(contentText: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceControlForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, VoiceControlForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseLabel = if (userPaused) "Resume" else "Pause"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("VoiceControl Active (Whisper Offline)")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, "Stop Listening", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Offline Voice Control",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows when VoiceControl is actively listening offline for voice commands"
            setShowBadge(false)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "voice_control_mic_channel"
        private const val NOTIFICATION_ID = 4101

        const val ACTION_START = "com.rounik.voicecontrol.action.START"
        const val ACTION_STOP = "com.rounik.voicecontrol.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.rounik.voicecontrol.action.TOGGLE_PAUSE"
        const val ACTION_RELOAD_ENGINE = "com.rounik.voicecontrol.action.RELOAD_ENGINE"

        fun start(context: Context) {
            val intent = Intent(context, VoiceControlForegroundService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceControlForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun togglePause(context: Context) {
            val intent = Intent(context, VoiceControlForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE)
            context.startService(intent)
        }

        fun reloadEngine(context: Context) {
            val intent = Intent(context, VoiceControlForegroundService::class.java).setAction(ACTION_RELOAD_ENGINE)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
