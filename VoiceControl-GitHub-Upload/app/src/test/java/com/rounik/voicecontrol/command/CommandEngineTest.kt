package com.rounik.voicecontrol.command

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandEngineTest {

    private val engine = CommandEngine()

    @Test
    fun detectsRoniWakeWordStandaloneAndWithInlineCommand() {
        val standalone1 = engine.extractAfterWakeWord("Roni")
        assertTrue(standalone1.wakeDetected)
        assertEquals("", standalone1.remainderText)

        val standalone2 = engine.extractAfterWakeWord("Ronnie.")
        assertTrue(standalone2.wakeDetected)
        assertEquals("", standalone2.remainderText)

        val standalone3 = engine.extractAfterWakeWord("Hey Rony!")
        assertTrue(standalone3.wakeDetected)
        assertEquals("", standalone3.remainderText)

        val oneBreath = engine.extractAfterWakeWord("Roni, open YouTube.")
        assertTrue(oneBreath.wakeDetected)
        assertEquals("open youtube", oneBreath.remainderText)

        val clickRoni = engine.extractAfterWakeWord("Roni click on Roni")
        assertTrue(clickRoni.wakeDetected)
        assertEquals("click on roni", clickRoni.remainderText)

        val randomTalk = engine.extractAfterWakeWord("hello how are you today")
        assertFalse(randomTalk.wakeDetected)
    }

    @Test
    fun splitsMultiSentenceUtterancesCleanly() {
        val clauses = engine.splitIntoClauses("Scroll down. Open YouTube!")
        assertEquals(listOf("Scroll down", "Open YouTube"), clauses)
        assertEquals(CommandAction.SCROLL_DOWN, engine.parse(clauses[0]).action)
        assertEquals(CommandAction.OPEN, engine.parse(clauses[1]).action)
        assertEquals("youtube", engine.parse(clauses[1]).target)
    }

    @Test
    fun parsesNavigationAndGestureCommands() {
        assertEquals(CommandAction.HOME, engine.parse("Go home.").action)
        assertEquals(CommandAction.HOME, engine.parse("Return home!").action)
        assertEquals(CommandAction.BACK, engine.parse("Press back").action)
        assertEquals(CommandAction.BACK, engine.parse("Move back.").action)
        assertEquals(CommandAction.RECENTS, engine.parse("Show recent apps").action)
        assertEquals(CommandAction.SWIPE_LEFT, engine.parse("Swipe left").action)
        assertEquals(CommandAction.SWIPE_RIGHT, engine.parse("Swipe right").action)
        assertEquals(CommandAction.SCROLL_UP, engine.parse("Scroll up").action)
        assertEquals(CommandAction.SCROLL_DOWN, engine.parse("Scroll down").action)
        assertEquals(CommandAction.SCROLL_DOWN, engine.parse("Roll it down.").action)
    }

    @Test
    fun handlesNaturalWrappersPhoneticsAndFuzzyTypos() {
        assertEquals(CommandAction.HOME, engine.parse("Hey please go home now").action)
        assertEquals(CommandAction.BACK, engine.parse("go bag").action)
        assertEquals(CommandAction.SCROLL_DOWN, engine.parse("stroll down").action)
        assertEquals(CommandAction.SCROLL_DOWN, engine.parse("can you scroll down a bit").action)
        assertEquals(CommandAction.SWIPE_RIGHT, engine.parse("swipe write").action)
        assertEquals(CommandAction.OPEN, engine.parse("Ok open YouTube please").action)
        assertEquals("youtube", engine.parse("Ok open YouTube please").target)
    }

    @Test
    fun parsesScreenInteractionTargetsAndStripsFillers() {
        val openYt = engine.parse("Open YouTube app")
        assertEquals(CommandAction.OPEN, openYt.action)
        assertEquals("youtube", openYt.target)

        val clickRoni = engine.parse("Click on Roni")
        assertEquals(CommandAction.CLICK, clickRoni.action)
        assertEquals("roni", clickRoni.target)

        val tapSettings = engine.parse("Tap the Settings icon")
        assertEquals(CommandAction.CLICK, tapSettings.action)
        assertEquals("settings", tapSettings.target)
    }

    @Test
    fun exactSystemCommandsBeatGenericOpenPrefix() {
        assertEquals(CommandAction.NOTIFICATIONS, engine.parse("Open notifications").action)
        assertEquals(CommandAction.QUICK_SETTINGS, engine.parse("Open quick settings").action)
        assertEquals(CommandAction.LOCK_SCREEN, engine.parse("Lock phone").action)
        assertEquals(CommandAction.VOLUME_UP, engine.parse("Increase volume").action)
        assertEquals(CommandAction.VOLUME_DOWN, engine.parse("Decrease volume").action)
    }

    @Test
    fun parsesBrightnessNumericAndSpokenNumbers() {
        val numeric = engine.parse("Set brightness 75")
        assertEquals(CommandAction.SET_BRIGHTNESS, numeric.action)
        assertEquals(75, numeric.numericValue)

        val spoken = engine.parse("Set brightness to fifty")
        assertEquals(CommandAction.SET_BRIGHTNESS, spoken.action)
        assertEquals(50, spoken.numericValue)
    }

    @Test
    fun handlesDuplicateSelectionAndConfirmationContexts() {
        val selCtx = ParserContext(inSelectionMode = true)
        assertEquals(CommandAction.NEXT, engine.parse("Next", context = selCtx).action)
        assertEquals(CommandAction.PREVIOUS, engine.parse("Previous", context = selCtx).action)
        assertEquals(CommandAction.CONFIRM_SELECTION, engine.parse("Click", context = selCtx).action)
        assertEquals(CommandAction.CANCEL_SELECTION, engine.parse("Cancel", context = selCtx).action)

        val confirmCtx = ParserContext(awaitingConfirmation = true)
        assertEquals(CommandAction.CONFIRM_ACTION, engine.parse("Confirm", context = confirmCtx).action)
        assertEquals(CommandAction.CANCEL_ACTION, engine.parse("No", context = confirmCtx).action)
        assertEquals(CommandAction.STOP_LISTENING, engine.parse("Stop listening", context = confirmCtx).action)
    }

    @Test
    fun appliesCustomAliasesAndFlagsDestructiveActions() {
        val aliases = listOf(
            CustomAliasRule("next page", CommandAction.SWIPE_LEFT),
            CustomAliasRule("music app", CommandAction.OPEN, "Spotify")
        )
        assertEquals(CommandAction.SWIPE_LEFT, engine.parse("Next page", customAliases = aliases).action)
        val music = engine.parse("Music app", customAliases = aliases)
        assertEquals(CommandAction.OPEN, music.action)
        assertEquals("Spotify", music.target)

        assertTrue(engine.isDestructiveAction(engine.parse("Lock phone")))
        assertTrue(engine.isDestructiveAction(engine.parse("Click on Uninstall")))
        assertFalse(engine.isDestructiveAction(engine.parse("Click on Roni")))
    }
}
