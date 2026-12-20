package com.rounik.voicecontrol

import android.app.Application
import com.rounik.voicecontrol.command.CommandCoordinator
import com.rounik.voicecontrol.data.SettingsStore
import com.rounik.voicecontrol.data.VoiceControlDatabase
import com.rounik.voicecontrol.speech.TtsFeedbackManager
import com.rounik.voicecontrol.system.SystemControlManager

class VoiceControlApp : Application() {

    lateinit var settingsStore: SettingsStore
        private set
    lateinit var database: VoiceControlDatabase
        private set
    lateinit var systemControlManager: SystemControlManager
        private set
    lateinit var ttsFeedbackManager: TtsFeedbackManager
        private set
    lateinit var commandCoordinator: CommandCoordinator
        private set

    @Volatile
    private var ttsPauseHandler: ((Boolean) -> Unit)? = null

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        database = VoiceControlDatabase.getInstance(this)
        systemControlManager = SystemControlManager(this)
        ttsFeedbackManager = TtsFeedbackManager(this) { isSpeaking ->
            ttsPauseHandler?.invoke(isSpeaking)
        }
        commandCoordinator = CommandCoordinator(
            settingsStore = settingsStore,
            aliasDao = database.commandAliasDao(),
            historyDao = database.commandHistoryDao(),
            systemControl = systemControlManager,
            ttsFeedback = ttsFeedbackManager
        )
    }

    fun setTtsPauseHandler(handler: ((Boolean) -> Unit)?) {
        ttsPauseHandler = handler
    }

    override fun onTerminate() {
        ttsFeedbackManager.shutdown()
        super.onTerminate()
    }
}
