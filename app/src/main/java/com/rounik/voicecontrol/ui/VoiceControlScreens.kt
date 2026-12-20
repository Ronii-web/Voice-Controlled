package com.rounik.voicecontrol.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rounik.voicecontrol.command.CommandAction
import com.rounik.voicecontrol.command.CommandCategory
import com.rounik.voicecontrol.data.AppSettings
import com.rounik.voicecontrol.data.CommandAliasEntity
import com.rounik.voicecontrol.data.CommandHistoryEntity
import com.rounik.voicecontrol.state.VoiceRuntimeUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceControlRootScreen(
    runtime: VoiceRuntimeUiState,
    settings: AppSettings,
    permissions: PermissionStatusSnapshot,
    aliases: List<CommandAliasEntity>,
    history: List<CommandHistoryEntity>,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onTogglePause: () -> Unit,
    onApplyEngineSettings: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onSimulateCommand: (String) -> Unit,
    onAddCustomAlias: (String, CommandAction, String?) -> Unit,
    onDeleteAlias: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "VoiceControl",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = runtime.engineName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    if (runtime.serviceRunning) {
                        Button(
                            onClick = onStopListening,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = "Control") },
                    label = { Text("Control") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Commands") },
                    label = { Text("Commands") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> DashboardTab(
                modifier = Modifier.padding(innerPadding),
                runtime = runtime,
                settings = settings,
                permissions = permissions,
                onStartListening = onStartListening,
                onStopListening = onStopListening,
                onTogglePause = onTogglePause,
                onRequestMicPermission = onRequestMicPermission,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenWriteSettings = onOpenWriteSettings,
                onSimulateCommand = onSimulateCommand
            )

            1 -> CommandsTab(
                modifier = Modifier.padding(innerPadding),
                aliases = aliases,
                history = history,
                onAddCustomAlias = onAddCustomAlias,
                onDeleteAlias = onDeleteAlias,
                onClearHistory = onClearHistory
            )

            2 -> SettingsTab(
                modifier = Modifier.padding(innerPadding),
                runtime = runtime,
                settings = settings,
                onUpdateSettings = onUpdateSettings,
                onApplyEngineSettings = onApplyEngineSettings
            )
        }
    }
}

@Composable
private fun DashboardTab(
    modifier: Modifier,
    runtime: VoiceRuntimeUiState,
    settings: AppSettings,
    permissions: PermissionStatusSnapshot,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onTogglePause: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onSimulateCommand: (String) -> Unit
) {
    var simulatedInput by remember { mutableStateOf("") }
    val wakeLabel = settings.wakeWord.replaceFirstChar { it.uppercase() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        // Primary listening status, live mic meter, and master toggle card
        item {
            val activeColor = when {
                runtime.isWakeActive -> Color(0xFF22C55E)
                runtime.isSpeechActive -> Color(0xFF38BDF8)
                runtime.isListening -> MaterialTheme.colorScheme.secondary
                runtime.serviceRunning -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.8.dp, activeColor),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = when {
                                runtime.isWakeActive || runtime.isSpeechActive -> Icons.Default.GraphicEq
                                runtime.isListening -> Icons.Default.Mic
                                else -> Icons.Default.MicOff
                            },
                            contentDescription = null,
                            tint = activeColor,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = when {
                                    runtime.isPausedForTts -> "Speaking Feedback (Mic Muted)"
                                    runtime.isTranscribing -> "Transcribing with Whisper..."
                                    runtime.isWakeActive -> "$wakeLabel AWAKE — Speak Command!"
                                    runtime.isSpeechActive -> "Hearing Voice..."
                                    runtime.isListening && settings.wakeWordEnabled -> "Sleeping — Say \"$wakeLabel\""
                                    runtime.isListening -> "Listening Offline (Direct)"
                                    runtime.serviceRunning -> "Service Active (Paused)"
                                    else -> "Voice Control Off"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = runtime.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (runtime.isListening) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (runtime.isSpeechActive) "Mic level · Speech detected" else "Mic level · Waiting for voice",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (runtime.isSpeechActive) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(runtime.micLevel * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { runtime.micLevel.coerceIn(0f, 1f) },
                            color = activeColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }

                    if (runtime.lastHeardText.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Last heard: \"${runtime.lastHeardText}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!runtime.serviceRunning) {
                            Button(
                                onClick = onStartListening,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Start Listening")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onTogglePause,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    if (runtime.isListening) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (runtime.isListening) "Pause" else "Resume")
                            }
                            Button(
                                onClick = onStopListening,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Emergency Stop")
                            }
                        }
                    }
                }
            }
        }

        // Pending destructive confirmation banner
        runtime.pendingConfirmation?.let { pending ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Confirmation Required",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = pending.prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onSimulateCommand("confirm") }) { Text("Confirm") }
                            OutlinedButton(onClick = { onSimulateCommand("cancel") }) { Text("Cancel") }
                        }
                    }
                }
            }
        }

        // Active duplicate selection banner
        runtime.selection?.let { sel ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Duplicate Selection (${sel.selectedIndex + 1} of ${sel.totalMatches})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Selected: \"${sel.selectedLabel}\" (${sel.source})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onSimulateCommand("previous") }) { Text("Prev") }
                            OutlinedButton(onClick = { onSimulateCommand("next") }) { Text("Next") }
                            Button(onClick = { onSimulateCommand("click") }) { Text("Click") }
                            TextButton(onClick = { onSimulateCommand("cancel") }) { Text("Cancel") }
                        }
                    }
                }
            }
        }

        // Last recognised command card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Last Executed Command",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    val last = runtime.lastCommand
                    if (last == null) {
                        Text(
                            text = "Speak clearly and pause briefly after each command — e.g. \"Go home\", \"Scroll down\", \"Open YouTube\", \"Click on Settings\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "\"${last.rawSpeech}\"",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Action: ${last.action.name}" +
                                (last.target?.let { " · Target: $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = last.feedback,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (last.succeeded) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Command Simulator card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Test Command Input",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = simulatedInput,
                            onValueChange = { simulatedInput = it },
                            placeholder = { Text("e.g. click on settings, go home") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (simulatedInput.isNotBlank()) {
                                    onSimulateCommand(simulatedInput)
                                    simulatedInput = ""
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Run command",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Permissions & Setup Checklist
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Permissions & Offline Readiness",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    PermissionRow(
                        title = "Microphone Access",
                        subtitle = "Required for offline Sherpa-ONNX speech recognition",
                        granted = permissions.hasMicrophone,
                        actionLabel = "Grant",
                        onAction = onRequestMicPermission
                    )
                    PermissionRow(
                        title = "Accessibility Service",
                        subtitle = "Required for Home, Back, gestures, and clicking screen text",
                        granted = permissions.accessibilityEnabled,
                        actionLabel = "Enable",
                        onAction = onOpenAccessibilitySettings
                    )
                    PermissionRow(
                        title = "Notification Permission",
                        subtitle = "Displays ongoing microphone indicator and Stop control",
                        granted = permissions.hasNotifications,
                        actionLabel = "Grant",
                        onAction = onRequestNotificationPermission
                    )
                    PermissionRow(
                        title = "Offline Neural Speech Engine",
                        subtitle = "Sherpa-ONNX · Silero VAD + OpenAI Whisper base.en bundled in APK",
                        granted = true,
                        actionLabel = "Ready",
                        onAction = {}
                    )
                    PermissionRow(
                        title = "Modify System Settings (Optional)",
                        subtitle = "Needed only for voice brightness controls",
                        granted = permissions.canWriteSettings,
                        actionLabel = "Configure",
                        onAction = onOpenWriteSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!granted) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommandsTab(
    modifier: Modifier,
    aliases: List<CommandAliasEntity>,
    history: List<CommandHistoryEntity>,
    onAddCustomAlias: (String, CommandAction, String?) -> Unit,
    onDeleteAlias: (Long) -> Unit,
    onClearHistory: () -> Unit
) {
    var phraseInput by remember { mutableStateOf("") }
    var targetInput by remember { mutableStateOf("") }
    val selectableActions = remember {
        CommandAction.entries.filter {
            it != CommandAction.UNKNOWN &&
                it != CommandAction.CONFIRM_ACTION &&
                it != CommandAction.CANCEL_ACTION
        }
    }
    var selectedAction by remember { mutableStateOf(CommandAction.HOME) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add Custom Voice Alias",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = phraseInput,
                        onValueChange = { phraseInput = it },
                        label = { Text("Spoken phrase (e.g. 'next page')") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = "${selectedAction.displayName} (${selectedAction.name})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Mapped Action") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            selectableActions.forEach { action ->
                                DropdownMenuItem(
                                    text = { Text("${action.displayName} — e.g. \"${action.examplePhrase}\"") },
                                    onClick = {
                                        selectedAction = action
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    if (selectedAction.supportsTarget) {
                        OutlinedTextField(
                            value = targetInput,
                            onValueChange = { targetInput = it },
                            label = { Text("Optional default target (e.g. 'YouTube')") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            if (phraseInput.isNotBlank()) {
                                onAddCustomAlias(
                                    phraseInput.trim(),
                                    selectedAction,
                                    targetInput.trim().ifBlank { null }
                                )
                                phraseInput = ""
                                targetInput = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Custom Alias")
                    }
                }
            }
        }

        if (aliases.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Custom Aliases",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(aliases, key = { it.id }) { alias ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "\"${alias.phrase}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "-> ${alias.actionName}" +
                                    (alias.defaultTarget?.let { " ($it)" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteAlias(alias.id) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete alias",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Built-in Voice Commands",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        items(CommandCategory.entries) { category ->
            val actions = CommandAction.entries.filter {
                it.category == category && it.examplePhrase.isNotBlank()
            }
            if (actions.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        actions.forEach { action ->
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(action.displayName, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "\"${action.examplePhrase}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Recent Command Log",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) { Text("Clear") }
                }
            }
        }
        if (history.isEmpty()) {
            item {
                Text(
                    text = "No command history recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(history.take(25), key = { it.id }) { entry ->
                val timeStr = remember(entry.timestampMs) {
                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMs))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "\"${entry.rawSpeech}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = timeStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${entry.actionName} -> ${entry.feedbackMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (entry.succeeded) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    modifier: Modifier,
    runtime: VoiceRuntimeUiState,
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onApplyEngineSettings: () -> Unit
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Open-Source Offline Speech Engine",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Powered by Sherpa-ONNX v2.0.4 (Apache-2.0) + Silero VAD (MIT) + OpenAI Whisper base.en INT8 (MIT). Runs 100% locally on-device with no internet required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            var wakeWordDraft by remember(settings.wakeWord) { mutableStateOf(settings.wakeWord) }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Wake Word Activation (\"Roni\")",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    SettingToggleRow(
                        title = "Require Wake Word Before Commands",
                        subtitle = "Say 'Roni' then your task (or 'Roni open YouTube' in one breath)",
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(wakeWordEnabled = checked) }
                        }
                    )
                    if (settings.wakeWordEnabled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = wakeWordDraft,
                                onValueChange = { wakeWordDraft = it },
                                label = { Text("Wake Word") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val clean = wakeWordDraft.trim().lowercase().ifBlank { "roni" }
                                    onUpdateSettings { it.copy(wakeWord = clean) }
                                }
                            ) {
                                Text("Save")
                            }
                        }
                        Column {
                            Text(
                                text = "Awake Listening Window: ${settings.awakeWindowSeconds} seconds",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(
                                value = settings.awakeWindowSeconds.toFloat(),
                                onValueChange = { v -> onUpdateSettings { it.copy(awakeWindowSeconds = v.toInt()) } },
                                valueRange = 4f..15f
                            )
                        }
                        SettingToggleRow(
                            title = "Wake Beep Chime",
                            subtitle = "Play a quick confirmation tone when 'Roni' activates",
                            checked = settings.wakeChimeEnabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(wakeChimeEnabled = checked) }
                            }
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Voice Detection & Safety",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Column {
                        Text(
                            text = "Low-Voice Mic Boost (Soft-Voice AGC): ${"%.1f".format(settings.lowVoiceBoostGain)}x",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Amplifies soft/quiet voices automatically before VAD & Whisper without distorting loud speech.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.lowVoiceBoostGain,
                            onValueChange = { v -> onUpdateSettings { it.copy(lowVoiceBoostGain = v) } },
                            valueRange = 1.0f..12.0f
                        )
                    }

                    Column {
                        Text(
                            text = "Silero VAD Sensitivity Threshold: ${(settings.vadThreshold * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Lower = picks up softer/whispered speech; Higher = ignores more background noise.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.vadThreshold,
                            onValueChange = { v -> onUpdateSettings { it.copy(vadThreshold = v) } },
                            valueRange = 0.10f..0.80f
                        )
                    }

                    Column {
                        Text(
                            text = "End-of-Command Pause: ${(settings.minSilenceSeconds * 1000).toInt()} ms",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "How long to wait after you stop talking before running the command.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.minSilenceSeconds,
                            onValueChange = { v -> onUpdateSettings { it.copy(minSilenceSeconds = v) } },
                            valueRange = 0.20f..1.00f
                        )
                    }

                    if (runtime.serviceRunning) {
                        OutlinedButton(
                            onClick = onApplyEngineSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Mic & VAD Sensitivity Now")
                        }
                    }

                    SettingToggleRow(
                        title = "Spoken Voice Feedback (TTS)",
                        subtitle = "Announces matches & actions; automatically mutes mic while speaking",
                        checked = settings.voiceFeedbackEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(voiceFeedbackEnabled = checked) }
                        }
                    )

                    SettingToggleRow(
                        title = "Confirm Destructive Actions",
                        subtitle = "Asks for 'Confirm' before locking screen or clicking delete/uninstall",
                        checked = settings.confirmDestructiveActions,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(confirmDestructiveActions = checked) }
                        }
                    )

                    SettingToggleRow(
                        title = "App Launcher Fallback for 'Open'",
                        subtitle = "If an app name is not visible on screen, launch it directly by name",
                        checked = settings.launchInstalledAppsFallback,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(launchInstalledAppsFallback = checked) }
                        }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Screen Detection & Gestures",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    SettingToggleRow(
                        title = "Offline OCR Fallback (Android 11+)",
                        subtitle = "Uses bundled ML Kit OCR when text isn't in the Accessibility tree",
                        checked = settings.ocrFallbackEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(ocrFallbackEnabled = checked) }
                        }
                    )

                    SettingToggleRow(
                        title = "Highlight Overlay for Duplicate Matches",
                        subtitle = "Draws a box around the active selection during Next / Previous",
                        checked = settings.highlightOverlayEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(highlightOverlayEnabled = checked) }
                        }
                    )

                    Column {
                        Text(
                            text = "Swipe / Scroll Distance: ${(settings.swipeDistancePercent * 100).toInt()}% of screen",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = settings.swipeDistancePercent,
                            onValueChange = { v -> onUpdateSettings { it.copy(swipeDistancePercent = v) } },
                            valueRange = 0.25f..0.85f
                        )
                    }

                    Column {
                        Text(
                            text = "Gesture Duration: ${settings.swipeDurationMs} ms",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = settings.swipeDurationMs.toFloat(),
                            onValueChange = { v -> onUpdateSettings { it.copy(swipeDurationMs = v.toLong()) } },
                            valueRange = 120f..800f
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
