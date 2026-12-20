package com.rounik.voicecontrol.accessibility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchOrderingTest {

    @Test
    fun matchesSplitWordsAndFuzzySpellingVariants() {
        assertTrue(MatchOrdering.scoreTextMatch("YouTube", "you tube") >= 3)
        assertTrue(MatchOrdering.scoreTextMatch("WhatsApp", "whats app") >= 3)
        assertTrue(MatchOrdering.scoreTextMatch("Roni", "Ronnie") >= 1)
        assertEquals(0, MatchOrdering.scoreTextMatch("Calculator", "YouTube"))
    }

    @Test
    fun sortsMatchesTopToBottomThenLeftToRightWithinRowBand() {
        val bottom = ScreenTextMatch(
            label = "Roni",
            bounds = SimpleBounds(100, 900, 300, 960),
            clickBounds = SimpleBounds(100, 900, 300, 960),
            source = MatchSource.ACCESSIBILITY_TEXT,
            textMatchQuality = 4,
            isDirectlyClickable = true
        )
        val topRight = ScreenTextMatch(
            label = "Roni",
            bounds = SimpleBounds(520, 210, 720, 270),
            clickBounds = SimpleBounds(520, 210, 720, 270),
            source = MatchSource.ACCESSIBILITY_TEXT,
            textMatchQuality = 4,
            isDirectlyClickable = true
        )
        val topLeft = ScreenTextMatch(
            label = "Roni",
            bounds = SimpleBounds(80, 200, 280, 260),
            clickBounds = SimpleBounds(80, 200, 280, 260),
            source = MatchSource.ACCESSIBILITY_TEXT,
            textMatchQuality = 4,
            isDirectlyClickable = true
        )

        val sorted = MatchOrdering.mergeAndSort(listOf(bottom, topRight, topLeft))
        assertEquals(3, sorted.size)
        assertEquals(topLeft.bounds, sorted[0].bounds)
        assertEquals(topRight.bounds, sorted[1].bounds)
        assertEquals(bottom.bounds, sorted[2].bounds)
    }

    @Test
    fun mergesOverlappingOcrIntoAccessibilityMatch() {
        val a11y = ScreenTextMatch(
            label = "Settings",
            bounds = SimpleBounds(100, 300, 320, 380),
            clickBounds = SimpleBounds(80, 290, 340, 390),
            source = MatchSource.ACCESSIBILITY_TEXT,
            textMatchQuality = 4,
            isDirectlyClickable = true
        )
        val ocrDuplicate = ScreenTextMatch(
            label = "Settings",
            bounds = SimpleBounds(106, 305, 315, 376),
            clickBounds = SimpleBounds(106, 305, 315, 376),
            source = MatchSource.OCR,
            textMatchQuality = 4,
            isDirectlyClickable = false
        )

        val merged = MatchOrdering.mergeAndSort(listOf(ocrDuplicate, a11y))
        assertEquals(1, merged.size)
        assertEquals(MatchSource.ACCESSIBILITY_TEXT, merged.first().source)
    }

    @Test
    fun revalidationRejectsStaleMovedTargets() {
        val original = ScreenTextMatch(
            label = "Roni",
            bounds = SimpleBounds(100, 300, 300, 360),
            clickBounds = SimpleBounds(100, 300, 300, 360),
            source = MatchSource.ACCESSIBILITY_TEXT,
            textMatchQuality = 4,
            isDirectlyClickable = true
        )
        val slightlyShifted = original.copy(bounds = SimpleBounds(110, 315, 310, 375))
        val farMoved = original.copy(bounds = SimpleBounds(100, 800, 300, 860))

        assertNotNull(MatchOrdering.findRevalidatedMatch(original, listOf(slightlyShifted)))
        assertNull(MatchOrdering.findRevalidatedMatch(original, listOf(farMoved)))
    }
}
