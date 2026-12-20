package com.rounik.voicecontrol.speech

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class SoftVoiceAudioProcessorTest {

    @Test
    fun boostsQuietLowVoiceWithoutClippingLoudVoice() {
        val processor = SoftVoiceAudioProcessor(maxBoostGain = 8.0f)

        // Feed a few frames of very quiet 400 Hz tone (simulating a soft whisper, amp = 0.012)
        var lastRms = 0f
        for (frameIdx in 0 until 12) {
            val quietFrame = FloatArray(512) { i ->
                (0.012f * sin(2.0 * PI * 400.0 * (frameIdx * 512 + i) / 16000.0)).toFloat()
            }
            lastRms = processor.processFrameInPlace(quietFrame)
        }
        // Raw RMS of 0.012 sine wave is ~0.0085; boosted RMS should be much higher (> 0.04)
        assertTrue("Expected soft voice RMS to be boosted, got $lastRms", lastRms > 0.04f)

        // Loud frame should remain cleanly bounded within [-1, 1]
        val loudFrame = FloatArray(512) { i ->
            (0.6f * sin(2.0 * PI * 400.0 * i / 16000.0)).toFloat()
        }
        processor.processFrameInPlace(loudFrame)
        val maxAbs = loudFrame.maxOf { abs(it) }
        assertTrue("Loud frame must stay softly limited <= 1.0, got $maxAbs", maxAbs <= 1.0f)
    }

    @Test
    fun normalizesWhisperedSegmentBeforeAsr() {
        val whispered = FloatArray(1600) { i ->
            (0.05f * sin(2.0 * PI * 300.0 * i / 16000.0)).toFloat()
        }
        val normalized = SoftVoiceAudioProcessor.normalizeSegmentForAsr(whispered)
        val newPeak = normalized.maxOf { abs(it) }
        assertTrue("Expected peak >= 0.45 after normalization, got $newPeak", newPeak >= 0.45f)
        assertTrue("Expected peak <= 1.0 after normalization, got $newPeak", newPeak <= 1.0f)
    }
}
