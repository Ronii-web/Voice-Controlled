package com.rounik.voicecontrol.command

import kotlin.math.abs
import kotlin.math.min

data class WakeWordCheckResult(
    val wakeDetected: Boolean,
    val remainderText: String
)

class CommandEngine {

    private data class PhraseRule(
        val phrase: String,
        val action: CommandAction,
        val requiresTarget: Boolean = false
    )

    // Proven Whisper / ASR phonetic variants when a user says "Roni"
    private val roniStandaloneVariants = setOf(
        "roni", "ronnie", "rony", "ronny", "ronni", "rani", "rooney",
        "rouni", "rounik", "rohini", "roney", "rhoni", "ronni", "rohnny"
    )
    private val roniLeadingVariants = roniStandaloneVariants + setOf(
        "ron", "bonnie", "honey", "runny"
    )

    private val wakeGreetings = setOf("hey", "hi", "hello", "ok", "okay")

    private val exactBuiltInRules: List<PhraseRule> = listOf(
        // Emergency / stop listening
        PhraseRule("stop listening", CommandAction.STOP_LISTENING),
        PhraseRule("pause listening", CommandAction.STOP_LISTENING),
        PhraseRule("disable voice control", CommandAction.STOP_LISTENING),
        PhraseRule("turn off voice control", CommandAction.STOP_LISTENING),
        PhraseRule("stop voice control", CommandAction.STOP_LISTENING),

        // System panels & lock (checked before generic "open <target>")
        PhraseRule("open quick settings", CommandAction.QUICK_SETTINGS),
        PhraseRule("show quick settings", CommandAction.QUICK_SETTINGS),
        PhraseRule("quick settings", CommandAction.QUICK_SETTINGS),
        PhraseRule("control center", CommandAction.QUICK_SETTINGS),
        PhraseRule("open notifications", CommandAction.NOTIFICATIONS),
        PhraseRule("show notifications", CommandAction.NOTIFICATIONS),
        PhraseRule("pull down notifications", CommandAction.NOTIFICATIONS),
        PhraseRule("notification shade", CommandAction.NOTIFICATIONS),
        PhraseRule("notification bar", CommandAction.NOTIFICATIONS),
        PhraseRule("notifications", CommandAction.NOTIFICATIONS),
        PhraseRule("lock phone", CommandAction.LOCK_SCREEN),
        PhraseRule("lock screen", CommandAction.LOCK_SCREEN),
        PhraseRule("lock device", CommandAction.LOCK_SCREEN),
        PhraseRule("lock my phone", CommandAction.LOCK_SCREEN),

        // Navigation
        PhraseRule("return home", CommandAction.HOME),
        PhraseRule("go home", CommandAction.HOME),
        PhraseRule("home screen", CommandAction.HOME),
        PhraseRule("home page", CommandAction.HOME),
        PhraseRule("go to home", CommandAction.HOME),
        PhraseRule("main screen", CommandAction.HOME),
        PhraseRule("home", CommandAction.HOME),

        PhraseRule("go back", CommandAction.BACK),
        PhraseRule("move back", CommandAction.BACK),
        PhraseRule("step back", CommandAction.BACK),
        PhraseRule("come back", CommandAction.BACK),
        PhraseRule("press back", CommandAction.BACK),
        PhraseRule("navigate back", CommandAction.BACK),
        PhraseRule("back button", CommandAction.BACK),
        PhraseRule("previous page", CommandAction.BACK),
        PhraseRule("return", CommandAction.BACK),
        PhraseRule("back", CommandAction.BACK),

        PhraseRule("show recent apps", CommandAction.RECENTS),
        PhraseRule("open recent apps", CommandAction.RECENTS),
        PhraseRule("recent apps", CommandAction.RECENTS),
        PhraseRule("recent app", CommandAction.RECENTS),
        PhraseRule("recents", CommandAction.RECENTS),
        PhraseRule("switch apps", CommandAction.RECENTS),
        PhraseRule("switch app", CommandAction.RECENTS),
        PhraseRule("app switcher", CommandAction.RECENTS),
        PhraseRule("overview", CommandAction.RECENTS),

        // Gestures
        PhraseRule("swipe left", CommandAction.SWIPE_LEFT),
        PhraseRule("slide left", CommandAction.SWIPE_LEFT),
        PhraseRule("go left", CommandAction.SWIPE_LEFT),
        PhraseRule("move left", CommandAction.SWIPE_LEFT),
        PhraseRule("left", CommandAction.SWIPE_LEFT),

        PhraseRule("swipe right", CommandAction.SWIPE_RIGHT),
        PhraseRule("slide right", CommandAction.SWIPE_RIGHT),
        PhraseRule("go right", CommandAction.SWIPE_RIGHT),
        PhraseRule("move right", CommandAction.SWIPE_RIGHT),
        PhraseRule("right", CommandAction.SWIPE_RIGHT),

        PhraseRule("scroll up", CommandAction.SCROLL_UP),
        PhraseRule("swipe up", CommandAction.SCROLL_UP),
        PhraseRule("roll up", CommandAction.SCROLL_UP),
        PhraseRule("roll it up", CommandAction.SCROLL_UP),
        PhraseRule("move up", CommandAction.SCROLL_UP),
        PhraseRule("go up", CommandAction.SCROLL_UP),
        PhraseRule("page up", CommandAction.SCROLL_UP),
        PhraseRule("up", CommandAction.SCROLL_UP),

        PhraseRule("scroll down", CommandAction.SCROLL_DOWN),
        PhraseRule("swipe down", CommandAction.SCROLL_DOWN),
        PhraseRule("roll down", CommandAction.SCROLL_DOWN),
        PhraseRule("roll it down", CommandAction.SCROLL_DOWN),
        PhraseRule("pull down", CommandAction.SCROLL_DOWN),
        PhraseRule("move down", CommandAction.SCROLL_DOWN),
        PhraseRule("go down", CommandAction.SCROLL_DOWN),
        PhraseRule("page down", CommandAction.SCROLL_DOWN),
        PhraseRule("down", CommandAction.SCROLL_DOWN),

        // Volume & Brightness
        PhraseRule("increase volume", CommandAction.VOLUME_UP),
        PhraseRule("volume up", CommandAction.VOLUME_UP),
        PhraseRule("turn up volume", CommandAction.VOLUME_UP),
        PhraseRule("turn volume up", CommandAction.VOLUME_UP),
        PhraseRule("sound up", CommandAction.VOLUME_UP),
        PhraseRule("louder", CommandAction.VOLUME_UP),

        PhraseRule("decrease volume", CommandAction.VOLUME_DOWN),
        PhraseRule("volume down", CommandAction.VOLUME_DOWN),
        PhraseRule("turn down volume", CommandAction.VOLUME_DOWN),
        PhraseRule("turn volume down", CommandAction.VOLUME_DOWN),
        PhraseRule("lower volume", CommandAction.VOLUME_DOWN),
        PhraseRule("sound down", CommandAction.VOLUME_DOWN),
        PhraseRule("quieter", CommandAction.VOLUME_DOWN),

        PhraseRule("mute volume", CommandAction.VOLUME_MUTE),
        PhraseRule("unmute volume", CommandAction.VOLUME_MUTE),
        PhraseRule("mute", CommandAction.VOLUME_MUTE),
        PhraseRule("unmute", CommandAction.VOLUME_MUTE),

        PhraseRule("increase brightness", CommandAction.BRIGHTNESS_UP),
        PhraseRule("brightness up", CommandAction.BRIGHTNESS_UP),
        PhraseRule("turn up brightness", CommandAction.BRIGHTNESS_UP),
        PhraseRule("brighter", CommandAction.BRIGHTNESS_UP),

        PhraseRule("decrease brightness", CommandAction.BRIGHTNESS_DOWN),
        PhraseRule("brightness down", CommandAction.BRIGHTNESS_DOWN),
        PhraseRule("turn down brightness", CommandAction.BRIGHTNESS_DOWN),
        PhraseRule("dimmer", CommandAction.BRIGHTNESS_DOWN),

        // Duplicate selection navigation
        PhraseRule("next result", CommandAction.NEXT),
        PhraseRule("next match", CommandAction.NEXT),
        PhraseRule("next item", CommandAction.NEXT),
        PhraseRule("next", CommandAction.NEXT),

        PhraseRule("previous result", CommandAction.PREVIOUS),
        PhraseRule("previous match", CommandAction.PREVIOUS),
        PhraseRule("previous item", CommandAction.PREVIOUS),
        PhraseRule("previous", CommandAction.PREVIOUS),
        PhraseRule("prev", CommandAction.PREVIOUS),

        PhraseRule("click next", CommandAction.CONFIRM_SELECTION),
        PhraseRule("click selected", CommandAction.CONFIRM_SELECTION),
        PhraseRule("cancel selection", CommandAction.CANCEL_SELECTION)
    ).sortedByDescending { it.phrase.length }

    private val prefixBuiltInRules: List<PhraseRule> = listOf(
        PhraseRule("set brightness to", CommandAction.SET_BRIGHTNESS, requiresTarget = true),
        PhraseRule("set brightness", CommandAction.SET_BRIGHTNESS, requiresTarget = true),
        PhraseRule("brightness to", CommandAction.SET_BRIGHTNESS, requiresTarget = true),
        PhraseRule("brightness", CommandAction.SET_BRIGHTNESS, requiresTarget = true),

        PhraseRule("click on", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("tap on", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("press on", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("touch on", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("select", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("click", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("tap", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("press", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("touch", CommandAction.CLICK, requiresTarget = true),
        PhraseRule("hit", CommandAction.CLICK, requiresTarget = true),

        PhraseRule("open up", CommandAction.OPEN, requiresTarget = true),
        PhraseRule("go to", CommandAction.OPEN, requiresTarget = true),
        PhraseRule("open", CommandAction.OPEN, requiresTarget = true),
        PhraseRule("launch", CommandAction.OPEN, requiresTarget = true),
        PhraseRule("start", CommandAction.OPEN, requiresTarget = true)
    ).sortedByDescending { it.phrase.length }

    private val phoneticCorrections = mapOf(
        "go bag" to "go back",
        "go black" to "go back",
        "go pack" to "go back",
        "go whom" to "go home",
        "go foam" to "go home",
        "go ohm" to "go home",
        "stroll down" to "scroll down",
        "school down" to "scroll down",
        "crawl down" to "scroll down",
        "roll it down" to "scroll down",
        "roll down" to "scroll down",
        "stroll up" to "scroll up",
        "school up" to "scroll up",
        "crawl up" to "scroll up",
        "roll it up" to "scroll up",
        "roll up" to "scroll up",
        "swipe write" to "swipe right",
        "wife right" to "swipe right",
        "swipe light" to "swipe right",
        "wife left" to "swipe left",
        "white left" to "swipe left",
        "clock phone" to "lock phone",
        "log phone" to "lock phone",
        "rock phone" to "lock phone",
        "reason apps" to "recent apps",
        "resent apps" to "recent apps"
    )

    private val leadingWrappers = listOf(
        "hey ", "hi ", "hello ", "ok ", "okay ", "please ", "can you ",
        "could you ", "just ", "now ", "uh ", "um ", "ah ", "the ", "phone "
    )

    private val trailingWrappers = listOf(
        " please", " now", " for me", " button", " icon"
    )

    private val confirmationYesPhrases = setOf(
        "confirm", "yes", "yes confirm", "proceed", "do it", "okay", "ok", "sure"
    )

    private val confirmationNoPhrases = setOf(
        "cancel", "no", "abort", "never mind", "nevermind", "dismiss", "stop"
    )

    private val selectionConfirmPhrases = setOf(
        "click", "tap", "press", "select", "activate", "open", "confirm", "ok", "okay", "this one"
    )

    private val selectionCancelPhrases = setOf(
        "cancel", "cancel selection", "clear", "dismiss", "never mind", "nevermind", "exit selection"
    )

    private val destructiveKeywords = listOf(
        "delete", "uninstall", "erase", "factory reset", "reset phone",
        "format", "clear data", "wipe", "remove account", "sign out"
    )

    private val spokenNumbers = mapOf(
        "zero" to 0, "ten" to 10, "twenty" to 20, "twenty five" to 25,
        "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60,
        "seventy" to 70, "seventy five" to 75, "eighty" to 80,
        "ninety" to 90, "hundred" to 100, "one hundred" to 100,
        "max" to 100, "maximum" to 100, "full" to 100,
        "min" to 5, "minimum" to 5, "low" to 20, "medium" to 50, "half" to 50, "high" to 85
    )

    fun normalize(raw: String): String {
        val base = raw
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return phoneticCorrections[base] ?: base
    }

    /**
     * Checks whether raw speech starts with the wake word (default "roni") or a close phonetic variant.
     * Supports:
     *   - "Roni" / "Hey Ronnie" -> WakeWordCheckResult(true, "")
     *   - "Roni, open YouTube" -> WakeWordCheckResult(true, "open youtube")
     *   - "something else" -> WakeWordCheckResult(false, normalized)
     */
    fun extractAfterWakeWord(rawSpeech: String, wakeWord: String = "roni"): WakeWordCheckResult {
        val cleanWake = normalize(wakeWord).ifBlank { "roni" }
        val normalized = normalize(rawSpeech)
        if (normalized.isBlank()) return WakeWordCheckResult(false, "")

        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        var idx = 0
        while (idx < tokens.size && tokens[idx] in wakeGreetings) {
            idx++
        }
        if (idx >= tokens.size) return WakeWordCheckResult(false, normalized)

        val candidate = tokens[idx]
        val isStandalone = (tokens.size - idx) == 1
        val matched = if (cleanWake == "roni") {
            if (isStandalone) candidate in roniStandaloneVariants else candidate in roniLeadingVariants
        } else {
            candidate == cleanWake ||
                (cleanWake.length >= 4 && levenshtein(candidate, cleanWake) <= 1)
        }

        return if (matched) {
            val remainder = tokens.drop(idx + 1).joinToString(" ").trim()
            WakeWordCheckResult(true, remainder)
        } else {
            WakeWordCheckResult(false, normalized)
        }
    }

    /**
     * Splits multi-sentence utterances like "Scroll down. Open YouTube." into individual clauses.
     */
    fun splitIntoClauses(rawSpeech: String): List<String> {
        val parts = rawSpeech
            .split(Regex("[.!?;]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return if (parts.isEmpty()) listOf(rawSpeech) else parts
    }

    private fun stripConversationalWrappers(normalized: String): String {
        var text = normalized
        var changed = true
        while (changed) {
            changed = false
            for (prefix in leadingWrappers) {
                if (text.startsWith(prefix) && text.length > prefix.length) {
                    text = text.removePrefix(prefix).trim()
                    changed = true
                }
            }
            for (suffix in trailingWrappers) {
                if (text.endsWith(suffix) && text.length > suffix.length) {
                    text = text.removeSuffix(suffix).trim()
                    changed = true
                }
            }
        }
        return phoneticCorrections[text] ?: text
    }

    fun isDestructiveAction(command: ParsedCommand): Boolean {
        if (command.action == CommandAction.LOCK_SCREEN) return true
        val target = command.target?.lowercase() ?: return false
        return destructiveKeywords.any { keyword -> target.contains(keyword) }
    }

    fun parse(
        rawSpeech: String,
        confidence: Float = 1.0f,
        context: ParserContext = ParserContext(),
        customAliases: List<CustomAliasRule> = emptyList()
    ): ParsedCommand {
        val rawNormalized = normalize(rawSpeech)
        if (rawNormalized.isBlank()) {
            return ParsedCommand(
                action = CommandAction.UNKNOWN,
                rawText = rawSpeech,
                normalizedText = rawNormalized,
                confidence = confidence
            )
        }

        val normalized = stripConversationalWrappers(rawNormalized)

        // 1. Emergency stop always takes top precedence
        if (normalized == "stop listening" || normalized == "pause listening" ||
            normalized == "disable voice control" || normalized == "stop voice control"
        ) {
            return ParsedCommand(
                action = CommandAction.STOP_LISTENING,
                rawText = rawSpeech,
                normalizedText = normalized,
                confidence = confidence,
                matchedPhrase = normalized
            )
        }

        // 2. Pending confirmation mode
        if (context.awaitingConfirmation) {
            if (normalized in confirmationYesPhrases) {
                return ParsedCommand(
                    action = CommandAction.CONFIRM_ACTION,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = normalized
                )
            }
            if (normalized in confirmationNoPhrases) {
                return ParsedCommand(
                    action = CommandAction.CANCEL_ACTION,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = normalized
                )
            }
        }

        // 3. Duplicate selection mode shortcuts
        if (context.inSelectionMode) {
            if (normalized in selectionConfirmPhrases) {
                return ParsedCommand(
                    action = CommandAction.CONFIRM_SELECTION,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = normalized
                )
            }
            if (normalized in selectionCancelPhrases) {
                return ParsedCommand(
                    action = CommandAction.CANCEL_SELECTION,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = normalized
                )
            }
        }

        // 4. Custom user aliases (longest phrase first)
        val sortedCustom = customAliases
            .map { it.copy(phrase = normalize(it.phrase)) }
            .filter { it.phrase.isNotBlank() }
            .sortedByDescending { it.phrase.length }

        for (alias in sortedCustom) {
            if (normalized == alias.phrase) {
                return ParsedCommand(
                    action = alias.action,
                    target = alias.defaultTarget,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = alias.phrase
                )
            }
            if (alias.action.supportsTarget && normalized.startsWith("${alias.phrase} ")) {
                val remainder = cleanTarget(normalized.removePrefix("${alias.phrase} "))
                if (remainder.isNotBlank()) {
                    return buildTargetCommand(
                        action = alias.action,
                        target = remainder,
                        rawSpeech = rawSpeech,
                        normalized = normalized,
                        confidence = confidence,
                        matchedPhrase = alias.phrase
                    )
                }
            }
        }

        // 5. Built-in exact rules
        for (rule in exactBuiltInRules) {
            if (normalized == rule.phrase) {
                return ParsedCommand(
                    action = rule.action,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = rule.phrase
                )
            }
        }

        // 6. Built-in prefix rules with target text
        for (rule in prefixBuiltInRules) {
            if (normalized.startsWith("${rule.phrase} ")) {
                val remainder = cleanTarget(normalized.removePrefix("${rule.phrase} "))
                if (remainder.isNotBlank()) {
                    return buildTargetCommand(
                        action = rule.action,
                        target = remainder,
                        rawSpeech = rawSpeech,
                        normalized = normalized,
                        confidence = confidence,
                        matchedPhrase = rule.phrase
                    )
                }
            }
        }

        // 7. Embedded command phrase match
        val padded = " $normalized "
        for (rule in exactBuiltInRules) {
            if (rule.phrase.contains(" ") && padded.contains(" ${rule.phrase} ")) {
                return ParsedCommand(
                    action = rule.action,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = rule.phrase
                )
            }
        }

        // 8. Fuzzy Levenshtein fallback for short 1–3 word command phrases
        val wordCount = normalized.split(" ").size
        if (wordCount <= 3 && normalized.length >= 4) {
            var bestRule: PhraseRule? = null
            var bestDist = Int.MAX_VALUE
            for (rule in exactBuiltInRules) {
                val maxAllowed = when {
                    rule.phrase.length <= 4 -> 1
                    rule.phrase.length <= 8 -> 1
                    else -> 2
                }
                if (abs(rule.phrase.length - normalized.length) > maxAllowed) continue
                val dist = levenshtein(normalized, rule.phrase)
                if (dist <= maxAllowed && dist < bestDist) {
                    bestDist = dist
                    bestRule = rule
                }
            }
            if (bestRule != null) {
                return ParsedCommand(
                    action = bestRule.action,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence,
                    matchedPhrase = bestRule.phrase
                )
            }
        }

        return ParsedCommand(
            action = CommandAction.UNKNOWN,
            rawText = rawSpeech,
            normalizedText = normalized,
            confidence = confidence
        )
    }

    private fun buildTargetCommand(
        action: CommandAction,
        target: String,
        rawSpeech: String,
        normalized: String,
        confidence: Float,
        matchedPhrase: String
    ): ParsedCommand {
        if (action == CommandAction.SET_BRIGHTNESS) {
            val numeric = parsePercentValue(target)
            if (numeric == null) {
                return ParsedCommand(
                    action = CommandAction.UNKNOWN,
                    rawText = rawSpeech,
                    normalizedText = normalized,
                    confidence = confidence
                )
            }
            return ParsedCommand(
                action = action,
                target = "$numeric%",
                numericValue = numeric,
                rawText = rawSpeech,
                normalizedText = normalized,
                confidence = confidence,
                matchedPhrase = matchedPhrase
            )
        }
        return ParsedCommand(
            action = action,
            target = target,
            rawText = rawSpeech,
            normalizedText = normalized,
            confidence = confidence,
            matchedPhrase = matchedPhrase
        )
    }

    private fun cleanTarget(rawTarget: String): String {
        var cleaned = rawTarget.trim()
        val leadingFillers = listOf("on ", "the ", "app ")
        for (filler in leadingFillers) {
            if (cleaned.startsWith(filler) && cleaned.length > filler.length) {
                cleaned = cleaned.removePrefix(filler).trim()
            }
        }
        val trailingFillers = listOf(" app", " icon", " button")
        for (filler in trailingFillers) {
            if (cleaned.endsWith(filler) && cleaned.length > filler.length) {
                cleaned = cleaned.removeSuffix(filler).trim()
            }
        }
        return cleaned
    }

    private fun parsePercentValue(text: String): Int? {
        val cleaned = text.replace("percent", "").trim()
        cleaned.toIntOrNull()?.let { return it.coerceIn(0, 100) }
        spokenNumbers[cleaned]?.let { return it.coerceIn(0, 100) }
        val digits = Regex("\\d+").find(cleaned)?.value?.toIntOrNull()
        return digits?.coerceIn(0, 100)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
