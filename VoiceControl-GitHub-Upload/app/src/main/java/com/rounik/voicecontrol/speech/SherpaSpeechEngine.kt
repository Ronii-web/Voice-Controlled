package com.rounik.voicecontrol.speech

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Open-source offline speech recognition engine tuned for LOW / SOFT voices:
 * - Uses raw AudioSource.MIC (avoids OEM noise suppression that deletes quiet speech)
 * - Hardware AutomaticGainControl (when available) + adaptive SoftVoiceAudioProcessor (up to 12x boost)
 * - Silero VAD (MIT) with low-voice threshold + per-segment peak normalization
 * - OpenAI Whisper base.en INT8 (MIT) via Sherpa-ONNX v2.0.4 (Apache-2.0)
 */
class SherpaSpeechEngine(
    private val context: Context,
    private val lowVoiceBoostGain: Float,
    private val vadThreshold: Float,
    private val minSilenceSeconds: Float,
    private val onMicLevel: (level: Float, speechDetected: Boolean) -> Unit,
    private val onTranscribingChanged: (Boolean) -> Unit,
    private val onTranscript: (String) -> Unit,
    private val onError: (String) -> Unit
) {

    private var vad: Vad? = null
    private var recognizer: OfflineRecognizer? = null
    private var audioRecord: AudioRecord? = null
    private var hardwareAgc: AutomaticGainControl? = null
    private var echoCanceler: AcousticEchoCanceler? = null

    private val audioProcessor = SoftVoiceAudioProcessor(maxBoostGain = lowVoiceBoostGain)
    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private var captureThread: Thread? = null

    fun initialize(): Result<Unit> = runCatching {
        val vadConfig = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = "vad/silero_vad.onnx",
                threshold = vadThreshold.coerceIn(0.10f, 0.80f),
                minSilenceDuration = minSilenceSeconds.coerceIn(0.20f, 1.00f),
                minSpeechDuration = 0.10f,
                windowSize = VAD_WINDOW_SIZE,
                maxSpeechDuration = 7.0f
            ),
            sampleRate = SAMPLE_RATE,
            numThreads = 1,
            provider = "cpu",
            debug = false
        )
        vad = Vad(assetManager = context.assets, config = vadConfig)

        val cpuThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val whisperConfig = OfflineWhisperModelConfig(
            encoder = "whisper-base-en/base.en-encoder.int8.onnx",
            decoder = "whisper-base-en/base.en-decoder.int8.onnx",
            language = "en",
            task = "transcribe",
            tailPaddings = -1
        )
        val modelConfig = OfflineModelConfig(
            whisper = whisperConfig,
            tokens = "whisper-base-en/base.en-tokens.txt",
            numThreads = cpuThreads,
            provider = "cpu",
            debug = false
        )
        recognizer = OfflineRecognizer(
            assetManager = context.assets,
            config = OfflineRecognizerConfig(modelConfig = modelConfig)
        )
    }

    @SuppressLint("MissingPermission")
    fun start(): Result<Unit> = runCatching {
        if (isRunning.get()) return@runCatching
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = maxOf(minBuf * 2, VAD_WINDOW_SIZE * 2 * 4)

        val record = createAudioRecord(bufferSize)
            ?: throw IllegalStateException("Unable to initialize Android AudioRecord")

        // Enable hardware AutomaticGainControl if supported (helps soft speech on many phones).
        // Intentionally DO NOT attach NoiseSuppressor — Android NoiseSuppressor erases low/whisper voices!
        if (AutomaticGainControl.isAvailable()) {
            hardwareAgc = runCatching {
                AutomaticGainControl.create(record.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        audioProcessor.reset()
        audioRecord = record
        isRunning.set(true)
        record.startRecording()

        captureThread = Thread({ captureLoop(record) }, "SherpaVoiceCapture").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
    }

    fun setPaused(paused: Boolean) {
        val prev = isPaused.getAndSet(paused)
        if (paused && !prev) {
            try {
                vad?.clear()
                vad?.reset()
            } catch (_: Throwable) {
            }
            onMicLevel(0f, false)
        }
    }

    fun stopAndRelease() {
        isRunning.set(false)
        try {
            audioRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            captureThread?.join(1000L)
        } catch (_: Throwable) {
        }
        captureThread = null

        try {
            hardwareAgc?.release()
        } catch (_: Throwable) {
        }
        hardwareAgc = null

        try {
            echoCanceler?.release()
        } catch (_: Throwable) {
        }
        echoCanceler = null

        try {
            audioRecord?.release()
        } catch (_: Throwable) {
        }
        audioRecord = null

        try {
            vad?.release()
        } catch (_: Throwable) {
        }
        vad = null

        try {
            recognizer?.release()
        } catch (_: Throwable) {
        }
        recognizer = null
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSize: Int): AudioRecord? {
        // Prefer raw MIC first so OEM voice-recognition noise gates do not wipe out soft/low voices
        val sources = listOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            candidate?.release()
        }
        return null
    }

    private fun captureLoop(record: AudioRecord) {
        val pcmBuffer = ShortArray(VAD_WINDOW_SIZE)
        val floatBuffer = FloatArray(VAD_WINDOW_SIZE)
        var levelTick = 0

        try {
            while (isRunning.get()) {
                val read = record.read(pcmBuffer, 0, VAD_WINDOW_SIZE)
                if (read <= 0) continue

                if (isPaused.get()) {
                    continue
                }

                for (i in 0 until read) {
                    floatBuffer[i] = pcmBuffer[i] / 32768.0f
                }
                if (read < VAD_WINDOW_SIZE) {
                    for (i in read until VAD_WINDOW_SIZE) {
                        floatBuffer[i] = 0f
                    }
                }

                // Apply high-pass filter + adaptive soft-voice AGC BEFORE Silero VAD
                val boostedRms = audioProcessor.processFrameInPlace(floatBuffer, VAD_WINDOW_SIZE)

                val currentVad = vad ?: break
                currentVad.acceptWaveform(floatBuffer)

                levelTick++
                if (levelTick % 3 == 0) {
                    val normalizedLevel = (boostedRms * 4.0f).coerceIn(0f, 1f)
                    onMicLevel(normalizedLevel, currentVad.isSpeechDetected())
                }

                while (!currentVad.empty() && isRunning.get()) {
                    val segment = currentVad.front()
                    currentVad.pop()

                    if (isPaused.get()) continue
                    val rawSamples = segment.samples
                    if (rawSamples.size < MIN_DECODE_SAMPLES) continue

                    // Normalize speech segment to clean full-scale amplitude before Whisper decode
                    val normalizedSamples = SoftVoiceAudioProcessor.normalizeSegmentForAsr(rawSamples)
                    val text = decodeSamples(normalizedSamples)
                    if (text.isNotBlank()) {
                        onTranscript(text)
                    }
                }
            }
        } catch (e: Throwable) {
            if (isRunning.get()) {
                onError(e.message ?: "Audio capture error")
            }
        }
    }

    private fun decodeSamples(samples: FloatArray): String {
        val rec = recognizer ?: return ""
        onTranscribingChanged(true)
        return try {
            val stream = rec.createStream()
            try {
                stream.acceptWaveform(samples, SAMPLE_RATE)
                rec.decode(stream)
                rec.getResult(stream).text.trim()
            } finally {
                stream.release()
            }
        } catch (_: Throwable) {
            ""
        } finally {
            onTranscribingChanged(false)
        }
    }

    companion object {
        const val SAMPLE_RATE = 16000
        private const val VAD_WINDOW_SIZE = 512
        private const val MIN_DECODE_SAMPLES = 2400
    }
}
