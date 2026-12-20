package com.rounik.voicecontrol.speech

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure-Kotlin real-time audio preprocessor engineered specifically for soft / low-volume voices:
 * 1. 85 Hz 1-pole high-pass filter removes DC offset, AC hum, and handling rumble.
 * 2. Adaptive noise-floor tracker prevents amplifying dead room silence into false VAD triggers.
 * 3. Smooth Automatic Gain Control (AGC) boosts quiet speech up to 12x with tanh soft-limiting.
 * 4. Per-segment peak normalization ensures Whisper always receives full-scale audio even from whispers.
 */
class SoftVoiceAudioProcessor(
    private val maxBoostGain: Float = 6.0f,
    private val targetRms: Float = 0.14f
) {
    private var prevIn = 0f
    private var prevOut = 0f
    private var noiseFloor = 0.003f
    private var currentGain = 2.0f

    fun reset() {
        prevIn = 0f
        prevOut = 0f
        noiseFloor = 0.003f
        currentGain = 2.0f.coerceAtMost(maxBoostGain)
    }

    /**
     * Processes a 512-sample (32 ms @ 16 kHz) frame in-place and returns the boosted RMS level.
     */
    fun processFrameInPlace(frame: FloatArray, length: Int = frame.size): Float {
        if (length <= 0) return 0f

        // 1. High-pass filter (~85 Hz at 16 kHz) to remove rumble/hum/DC
        var sumSq = 0.0
        for (i in 0 until length) {
            val x = frame[i]
            val y = HPF_ALPHA * (prevOut + x - prevIn)
            prevIn = x
            prevOut = y
            frame[i] = y
            sumSq += y * y
        }

        val rawRms = sqrt(sumSq / length).toFloat()

        // 2. Adaptive noise floor estimation (tracks quietest background smoothly)
        if (rawRms < noiseFloor) {
            noiseFloor = noiseFloor * 0.85f + rawRms * 0.15f
        } else if (rawRms < noiseFloor * 2.0f) {
            noiseFloor = noiseFloor * 0.992f + rawRms * 0.008f
        }
        noiseFloor = noiseFloor.coerceIn(0.0005f, 0.025f)

        // 3. Decide target gain: boost soft speech aggressively, keep pure silence calm
        val speechGate = max(0.0016f, noiseFloor * 1.35f)
        val clampedMax = maxBoostGain.coerceIn(1.0f, 12.0f)
        val desiredGain = if (rawRms > speechGate) {
            (targetRms / rawRms).coerceIn(1.0f, clampedMax)
        } else {
            minOf(1.8f, clampedMax)
        }

        // Fast attack for instant soft-voice boost, smooth release
        val alpha = if (desiredGain > currentGain) 0.35f else 0.12f
        currentGain = currentGain * (1f - alpha) + desiredGain * alpha

        // 4. Apply gain with smooth soft-clipping (tanh) so loud voices never distort
        var boostedSumSq = 0.0
        for (i in 0 until length) {
            val scaled = frame[i] * currentGain
            val limited = if (abs(scaled) > 0.70f) tanh(scaled.toDouble()).toFloat() else scaled
            frame[i] = limited
            boostedSumSq += limited * limited
        }
        return sqrt(boostedSumSq / length).toFloat()
    }

    companion object {
        private const val HPF_ALPHA = 0.967f

        /**
         * Normalizes a VAD-captured speech segment right before Whisper decoding
         * so whispered commands reach clean full-scale amplitude without blowing up silence.
         */
        fun normalizeSegmentForAsr(samples: FloatArray, targetPeak: Float = 0.78f, maxGain: Float = 10.0f): FloatArray {
            if (samples.isEmpty()) return samples
            var peak = 0f
            for (s in samples) {
                val a = abs(s)
                if (a > peak) peak = a
            }
            if (peak < 0.004f || peak >= targetPeak) return samples

            val gain = (targetPeak / peak).coerceIn(1.0f, maxGain)
            val out = FloatArray(samples.size)
            for (i in samples.indices) {
                val v = samples[i] * gain
                out[i] = if (abs(v) > 0.85f) tanh(v.toDouble()).toFloat() else v
            }
            return out
        }
    }
}
