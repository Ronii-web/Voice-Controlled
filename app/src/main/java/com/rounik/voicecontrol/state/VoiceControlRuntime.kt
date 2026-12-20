package com.rounik.voicecontrol.state

import com.rounik.voicecontrol.command.CommandAction
import com.rounik.voicecontrol.command.ParsedCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface ModelLoadState {
    data object NotInstalled : ModelLoadState
    data class Loading(val modelId: String) : ModelLoadState
    data class Ready(val modelId: String) : ModelLoadState
    data class Error(val message: String) : ModelLoadState
}

data class CommandExecutionSummary(
    val timestampMs: Long = System.currentTimeMillis(),
    val rawSpeech: String,
    val action: CommandAction,
    val target: String?,
    val confidence: Float,
    val succeeded: Boolean,
    val feedback: String
)

data class DuplicateSelectionSummary(
    val targetQuery: String,
    val totalMatches: Int,
    val selectedIndex: Int,
    val selectedLabel: String,
    val source: String
)

data class PendingConfirmation(
    val command: ParsedCommand,
    val prompt: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class VoiceRuntimeUiState(
    val serviceRunning: Boolean = false,
    val isListening: Boolean = false,
    val isWakeActive: Boolean = false,
    val isSpeechActive: Boolean = false,
    val isTranscribing: Boolean = false,
    val micLevel: Float = 0f,
    val isPausedForTts: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val modelState: ModelLoadState = ModelLoadState.Ready("whisper-base-en-int8"),
    val engineName: String = "Sherpa-ONNX · Whisper base.en + Silero VAD",
    val lastHeardText: String = "",
    val lastCommand: CommandExecutionSummary? = null,
    val selection: DuplicateSelectionSummary? = null,
    val pendingConfirmation: PendingConfirmation? = null,
    val statusMessage: String = "Ready — Say 'Roni' followed by your task"
)

object VoiceControlRuntime {
    private val _uiState = MutableStateFlow(VoiceRuntimeUiState())
    val uiState: StateFlow<VoiceRuntimeUiState> = _uiState.asStateFlow()

    val current: VoiceRuntimeUiState
        get() = _uiState.value

    fun update(transform: (VoiceRuntimeUiState) -> VoiceRuntimeUiState) {
        _uiState.update(transform)
    }
}
