package com.rounik.voicecontrol.command

import android.media.AudioManager
import android.media.ToneGenerator
import com.rounik.voicecontrol.accessibility.VoiceAccessibilityService
import com.rounik.voicecontrol.data.CommandAliasDao
import com.rounik.voicecontrol.data.CommandHistoryDao
import com.rounik.voicecontrol.data.CommandHistoryEntity
import com.rounik.voicecontrol.data.SettingsStore
import com.rounik.voicecontrol.speech.TtsFeedbackManager
import com.rounik.voicecontrol.state.CommandExecutionSummary
import com.rounik.voicecontrol.state.PendingConfirmation
import com.rounik.voicecontrol.state.VoiceControlRuntime
import com.rounik.voicecontrol.system.ActionOutcome
import com.rounik.voicecontrol.system.SystemControlManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CommandCoordinator(
    private val settingsStore: SettingsStore,
    private val aliasDao: CommandAliasDao,
    private val historyDao: CommandHistoryDao,
    private val systemControl: SystemControlManager,
    private val ttsFeedback: TtsFeedbackManager,
    private val commandEngine: CommandEngine = CommandEngine()
) {
    private val executionMutex = Mutex()
    private val wakeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var awakeUntilMs: Long = 0L
    private var wakeTimeoutJob: Job? = null

    @Volatile
    var onStopListeningRequested: (() -> Unit)? = null

    /**
     * Processes spoken speech through the optional "Roni" wake-word gate, splits multi-sentence
     * commands, and executes each recognized command.
     * Returns null when speech was purely a wake-word activation or ignored while asleep.
     */
    suspend fun processSpokenText(
        rawSpeech: String,
        confidence: Float = 1.0f,
        bypassWakeWord: Boolean = false
    ): CommandExecutionSummary? = executionMutex.withLock {
        val settings = settingsStore.current
        val accessibility = VoiceAccessibilityService.instance

        val existingPending = VoiceControlRuntime.current.pendingConfirmation?.takeIf {
            System.currentTimeMillis() - it.createdAtMs <= CONFIRMATION_TIMEOUT_MS
        }
        if (existingPending == null && VoiceControlRuntime.current.pendingConfirmation != null) {
            VoiceControlRuntime.update { it.copy(pendingConfirmation = null) }
        }

        val inInteractiveFollowUp = (accessibility?.isInSelectionMode() == true) || (existingPending != null)
        val normalizedFull = commandEngine.normalize(rawSpeech)

        // Emergency stop always bypasses wake word
        val isEmergencyStop = normalizedFull in setOf(
            "stop listening", "pause listening", "disable voice control", "stop voice control"
        )

        var textToExecute = rawSpeech

        if (settings.wakeWordEnabled && !bypassWakeWord && !isEmergencyStop) {
            val now = System.currentTimeMillis()
            val currentlyAwake = (now < awakeUntilMs) || inInteractiveFollowUp
            val wakeCheck = commandEngine.extractAfterWakeWord(rawSpeech, settings.wakeWord)

            when {
                wakeCheck.wakeDetected && wakeCheck.remainderText.isBlank() -> {
                    // User said "Roni" -> wake up and wait for the task!
                    activateWakeWindow(settings.awakeWindowSeconds, settings.wakeChimeEnabled)
                    return@withLock null
                }

                wakeCheck.wakeDetected && wakeCheck.remainderText.isNotBlank() -> {
                    // User said "Roni open YouTube" in one breath!
                    playWakeChimeIfEnabled(settings.wakeChimeEnabled)
                    textToExecute = wakeCheck.remainderText
                }

                currentlyAwake -> {
                    // Already awake from saying "Roni" a moment ago -> execute directly!
                    textToExecute = rawSpeech
                }

                else -> {
                    // Asleep and wake word wasn't spoken -> ignore background speech cleanly
                    val wakeLabel = settings.wakeWord.replaceFirstChar { it.uppercase() }
                    VoiceControlRuntime.update {
                        it.copy(
                            isWakeActive = false,
                            statusMessage = "Waiting for '$wakeLabel' (ignored: \"$rawSpeech\")"
                        )
                    }
                    return@withLock null
                }
            }
        }

        val customAliases = aliasDao.getAll().mapNotNull { entity ->
            val action = runCatching { CommandAction.valueOf(entity.actionName) }.getOrNull()
                ?: return@mapNotNull null
            CustomAliasRule(
                phrase = entity.phrase,
                action = action,
                defaultTarget = entity.defaultTarget
            )
        }

        val clauses = commandEngine.splitIntoClauses(textToExecute)
        var lastSummary: CommandExecutionSummary? = null

        for (clause in clauses) {
            val currentPending = VoiceControlRuntime.current.pendingConfirmation?.takeIf {
                System.currentTimeMillis() - it.createdAtMs <= CONFIRMATION_TIMEOUT_MS
            }
            val context = ParserContext(
                inSelectionMode = accessibility?.isInSelectionMode() == true,
                awaitingConfirmation = currentPending != null
            )

            val parsed = commandEngine.parse(
                rawSpeech = clause,
                confidence = confidence,
                context = context,
                customAliases = customAliases
            )

            val outcome = when (parsed.action) {
                CommandAction.CONFIRM_ACTION -> {
                    if (currentPending != null) {
                        VoiceControlRuntime.update { it.copy(pendingConfirmation = null) }
                        executeAction(currentPending.command, accessibility)
                    } else {
                        ActionOutcome(false, "Nothing is waiting for confirmation")
                    }
                }

                CommandAction.CANCEL_ACTION -> {
                    VoiceControlRuntime.update { it.copy(pendingConfirmation = null) }
                    ActionOutcome(true, "Cancelled")
                }

                CommandAction.UNKNOWN -> {
                    ActionOutcome(false, "Heard \"$clause\" — not a recognised command")
                }

                else -> {
                    if (currentPending != null) {
                        VoiceControlRuntime.update { it.copy(pendingConfirmation = null) }
                    }
                    if (settings.confirmDestructiveActions && commandEngine.isDestructiveAction(parsed)) {
                        val prompt = buildConfirmationPrompt(parsed)
                        VoiceControlRuntime.update {
                            it.copy(
                                pendingConfirmation = PendingConfirmation(parsed, prompt),
                                statusMessage = prompt
                            )
                        }
                        ActionOutcome(true, prompt)
                    } else {
                        executeAction(parsed, accessibility)
                    }
                }
            }

            val summary = CommandExecutionSummary(
                rawSpeech = clause,
                action = parsed.action,
                target = parsed.target,
                confidence = confidence,
                succeeded = outcome.succeeded,
                feedback = outcome.message
            )

            historyDao.insert(
                CommandHistoryEntity(
                    rawSpeech = rawSpeech,
                    normalizedText = parsed.normalizedText,
                    actionName = parsed.action.name,
                    targetText = parsed.target,
                    confidence = confidence,
                    succeeded = outcome.succeeded,
                    feedbackMessage = outcome.message
                )
            )

            lastSummary = summary
            val shouldSpeak = settings.voiceFeedbackEnabled && parsed.action != CommandAction.UNKNOWN
            publishSummary(summary, speak = shouldSpeak)
        }

        // Stay awake if we entered duplicate selection or pending confirmation; otherwise sleep until next "Roni"
        val stayAwake = (accessibility?.isInSelectionMode() == true) ||
            (VoiceControlRuntime.current.pendingConfirmation != null)
        if (settings.wakeWordEnabled && !bypassWakeWord) {
            if (stayAwake) {
                activateWakeWindow(settings.awakeWindowSeconds, playChime = false)
            } else {
                clearWakeWindow()
            }
        }

        return@withLock lastSummary
    }

    private fun activateWakeWindow(seconds: Int, playChime: Boolean) {
        val wakeLabel = settingsStore.current.wakeWord.replaceFirstChar { it.uppercase() }
        awakeUntilMs = System.currentTimeMillis() + (seconds * 1000L)
        if (playChime) {
            playWakeChimeIfEnabled(true)
        }
        VoiceControlRuntime.update {
            it.copy(
                isWakeActive = true,
                statusMessage = "$wakeLabel AWAKE — Speak your command now (${seconds}s)"
            )
        }
        wakeTimeoutJob?.cancel()
        wakeTimeoutJob = wakeScope.launch {
            delay(seconds * 1000L)
            if (System.currentTimeMillis() >= awakeUntilMs) {
                clearWakeWindow()
            }
        }
    }

    private fun clearWakeWindow() {
        awakeUntilMs = 0L
        wakeTimeoutJob?.cancel()
        wakeTimeoutJob = null
        val wakeLabel = settingsStore.current.wakeWord.replaceFirstChar { it.uppercase() }
        VoiceControlRuntime.update {
            it.copy(
                isWakeActive = false,
                statusMessage = if (settingsStore.current.wakeWordEnabled && it.isListening) {
                    "Sleeping — Say '$wakeLabel' for next task"
                } else {
                    it.statusMessage
                }
            )
        }
    }

    private fun playWakeChimeIfEnabled(enabled: Boolean) {
        if (!enabled) return
        try {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
            wakeScope.launch {
                delay(200L)
                runCatching { tone.release() }
            }
        } catch (_: Throwable) {
        }
    }

    private suspend fun executeAction(
        parsed: ParsedCommand,
        accessibility: VoiceAccessibilityService?
    ): ActionOutcome {
        val settings = settingsStore.current
        return when (parsed.action) {
            CommandAction.STOP_LISTENING -> {
                onStopListeningRequested?.invoke()
                ActionOutcome(true, "Voice control stopped")
            }

            CommandAction.VOLUME_UP -> systemControl.volumeUp()
            CommandAction.VOLUME_DOWN -> systemControl.volumeDown()
            CommandAction.VOLUME_MUTE -> systemControl.toggleMute()
            CommandAction.BRIGHTNESS_UP -> systemControl.adjustBrightness(+15)
            CommandAction.BRIGHTNESS_DOWN -> systemControl.adjustBrightness(-15)
            CommandAction.SET_BRIGHTNESS -> systemControl.setBrightnessPercent(parsed.numericValue ?: 50)

            CommandAction.HOME -> requireAccessibility(accessibility) { it.performHome() }
            CommandAction.BACK -> requireAccessibility(accessibility) { it.performBack() }
            CommandAction.RECENTS -> requireAccessibility(accessibility) { it.performRecents() }
            CommandAction.NOTIFICATIONS -> requireAccessibility(accessibility) { it.performNotifications() }
            CommandAction.QUICK_SETTINGS -> requireAccessibility(accessibility) { it.performQuickSettings() }
            CommandAction.LOCK_SCREEN -> requireAccessibility(accessibility) { it.performLockScreen() }

            CommandAction.SWIPE_LEFT -> requireAccessibilitySuspend(accessibility) {
                it.performSwipe(VoiceAccessibilityService.SwipeDirection.LEFT, settings)
            }
            CommandAction.SWIPE_RIGHT -> requireAccessibilitySuspend(accessibility) {
                it.performSwipe(VoiceAccessibilityService.SwipeDirection.RIGHT, settings)
            }
            CommandAction.SCROLL_UP -> requireAccessibilitySuspend(accessibility) {
                it.performSwipe(VoiceAccessibilityService.SwipeDirection.SCROLL_UP, settings)
            }
            CommandAction.SCROLL_DOWN -> requireAccessibilitySuspend(accessibility) {
                it.performSwipe(VoiceAccessibilityService.SwipeDirection.SCROLL_DOWN, settings)
            }

            CommandAction.OPEN -> {
                val target = parsed.target.orEmpty()
                if (accessibility != null) {
                    val screenResult = accessibility.searchAndInteract(target, settings)
                    if (screenResult.succeeded) {
                        screenResult
                    } else if (settings.launchInstalledAppsFallback) {
                        systemControl.tryLaunchInstalledApp(target) ?: screenResult
                    } else {
                        screenResult
                    }
                } else if (settings.launchInstalledAppsFallback) {
                    systemControl.tryLaunchInstalledApp(target)
                        ?: ActionOutcome(false, "Accessibility service is disabled. Enable it in Settings.")
                } else {
                    ActionOutcome(false, "Accessibility service is disabled. Enable it in Settings.")
                }
            }

            CommandAction.CLICK -> {
                val target = parsed.target.orEmpty()
                requireAccessibilitySuspend(accessibility) {
                    it.searchAndInteract(target, settings)
                }
            }

            CommandAction.NEXT -> requireAccessibility(accessibility) { it.selectNext(settings) }
            CommandAction.PREVIOUS -> requireAccessibility(accessibility) { it.selectPrevious(settings) }
            CommandAction.CONFIRM_SELECTION -> requireAccessibilitySuspend(accessibility) {
                it.confirmSelectedMatch(settings)
            }
            CommandAction.CANCEL_SELECTION -> requireAccessibility(accessibility) {
                it.clearSelection("Selection cancelled")
            }

            CommandAction.CONFIRM_ACTION,
            CommandAction.CANCEL_ACTION,
            CommandAction.UNKNOWN -> ActionOutcome(false, "Command not recognised")
        }
    }

    private fun requireAccessibility(
        service: VoiceAccessibilityService?,
        block: (VoiceAccessibilityService) -> ActionOutcome
    ): ActionOutcome {
        return if (service == null) {
            ActionOutcome(false, "Accessibility service is disabled. Please enable VoiceControl in Accessibility Settings.")
        } else {
            block(service)
        }
    }

    private suspend fun requireAccessibilitySuspend(
        service: VoiceAccessibilityService?,
        block: suspend (VoiceAccessibilityService) -> ActionOutcome
    ): ActionOutcome {
        return if (service == null) {
            ActionOutcome(false, "Accessibility service is disabled. Please enable VoiceControl in Accessibility Settings.")
        } else {
            block(service)
        }
    }

    private fun buildConfirmationPrompt(command: ParsedCommand): String {
        return when (command.action) {
            CommandAction.LOCK_SCREEN -> "Confirm locking the phone. Say confirm or cancel."
            else -> "Confirm ${command.action.displayName.lowercase()} on ${command.target}. Say confirm or cancel."
        }
    }

    private fun publishSummary(summary: CommandExecutionSummary, speak: Boolean) {
        VoiceControlRuntime.update {
            it.copy(
                lastCommand = summary,
                statusMessage = summary.feedback
            )
        }
        if (speak && summary.action != CommandAction.STOP_LISTENING) {
            ttsFeedback.speak(summary.feedback, enabled = true)
        }
    }

    companion object {
        private const val CONFIRMATION_TIMEOUT_MS = 15_000L
    }
}
