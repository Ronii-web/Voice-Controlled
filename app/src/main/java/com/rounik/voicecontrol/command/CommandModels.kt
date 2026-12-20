package com.rounik.voicecontrol.command

enum class CommandAction(
    val displayName: String,
    val category: CommandCategory,
    val examplePhrase: String,
    val supportsTarget: Boolean = false
) {
    HOME("Home", CommandCategory.NAVIGATION, "Go home"),
    BACK("Back", CommandCategory.NAVIGATION, "Go back"),
    RECENTS("Recent Apps", CommandCategory.NAVIGATION, "Show recent apps"),

    SWIPE_LEFT("Swipe Left", CommandCategory.GESTURES, "Swipe left"),
    SWIPE_RIGHT("Swipe Right", CommandCategory.GESTURES, "Swipe right"),
    SCROLL_UP("Scroll Up", CommandCategory.GESTURES, "Scroll up"),
    SCROLL_DOWN("Scroll Down", CommandCategory.GESTURES, "Scroll down"),

    OPEN("Open Target", CommandCategory.INTERACTION, "Open YouTube", supportsTarget = true),
    CLICK("Click Target", CommandCategory.INTERACTION, "Click on Roni", supportsTarget = true),

    NEXT("Next Match", CommandCategory.SELECTION, "Next"),
    PREVIOUS("Previous Match", CommandCategory.SELECTION, "Previous"),
    CONFIRM_SELECTION("Click Selected", CommandCategory.SELECTION, "Click"),
    CANCEL_SELECTION("Cancel Selection", CommandCategory.SELECTION, "Cancel"),

    CONFIRM_ACTION("Confirm Action", CommandCategory.SAFETY, "Confirm"),
    CANCEL_ACTION("Cancel Action", CommandCategory.SAFETY, "Cancel"),

    VOLUME_UP("Volume Up", CommandCategory.SYSTEM, "Increase volume"),
    VOLUME_DOWN("Volume Down", CommandCategory.SYSTEM, "Decrease volume"),
    VOLUME_MUTE("Toggle Mute", CommandCategory.SYSTEM, "Mute volume"),
    LOCK_SCREEN("Lock Screen", CommandCategory.SYSTEM, "Lock phone"),
    NOTIFICATIONS("Notifications", CommandCategory.SYSTEM, "Open notifications"),
    QUICK_SETTINGS("Quick Settings", CommandCategory.SYSTEM, "Open quick settings"),
    BRIGHTNESS_UP("Brightness Up", CommandCategory.SYSTEM, "Increase brightness"),
    BRIGHTNESS_DOWN("Brightness Down", CommandCategory.SYSTEM, "Decrease brightness"),
    SET_BRIGHTNESS("Set Brightness", CommandCategory.SYSTEM, "Set brightness 50", supportsTarget = true),
    STOP_LISTENING("Stop Listening", CommandCategory.SAFETY, "Stop listening"),

    UNKNOWN("Unrecognised", CommandCategory.SAFETY, "")
}

enum class CommandCategory(val title: String) {
    NAVIGATION("Navigation"),
    GESTURES("Screen Gestures"),
    INTERACTION("Screen Text Interaction"),
    SELECTION("Duplicate Match Selection"),
    SYSTEM("Phone Controls"),
    SAFETY("Safety & Control")
}

data class CustomAliasRule(
    val phrase: String,
    val action: CommandAction,
    val defaultTarget: String? = null
)

data class ParserContext(
    val inSelectionMode: Boolean = false,
    val awaitingConfirmation: Boolean = false
)

data class ParsedCommand(
    val action: CommandAction,
    val target: String? = null,
    val numericValue: Int? = null,
    val rawText: String,
    val normalizedText: String,
    val confidence: Float = 1.0f,
    val matchedPhrase: String? = null
)
