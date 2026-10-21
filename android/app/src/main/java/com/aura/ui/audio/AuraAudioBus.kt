package com.aura.ui.audio

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A short rolling history of *real* audio levels (0..1), written from any thread by the
 * existing audio layer and read by the waveform on the UI thread.
 *
 * Nothing here is synthetic. If no data arrives, [copyLatest] decays to a flat line.
 *
 * Pick whichever `submit*` matches what your audio layer already has:
 *  - AudioRecord PCM            -> [submitPcm16] / [submitFloat]
 *  - MediaRecorder              -> [submitMaxAmplitude]
 *  - SpeechRecognizer           -> [submitRecognizerRmsDb]  (RecognitionListener.onRmsChanged)
 *  - android.media.audiofx.Visualizer (TTS / media output) -> [submitVisualizerWaveform]
 *  - you already computed RMS   -> [submitAmplitude]
 */
class AuraLevelTrack(val capacity: Int = 128) {
    private val lock = Any()
    private val ring = FloatArray(capacity)
    private var head = 0
    private var smoothed = 0f

    @Volatile
    private var lastSubmitNanos = 0L

    /** PCM is sliced into windows of this many samples (~20 ms at 16 kHz) so bars stay lively. */
    @Volatile
    var segmentSamples: Int = 320

    /** True once any data has arrived since the last [reset]. */
    val hasData: Boolean get() = lastSubmitNanos != 0L

    /** 16-bit PCM from AudioRecord. [count] = number of valid shorts (the value returned by read()). */
    fun submitPcm16(samples: ShortArray, count: Int = samples.size) {
        val seg = max(64, segmentSamples)
        val n = min(count, samples.size)
        var i = 0
        while (i < n) {
            val end = min(n, i + seg)
            var sum = 0.0
            for (j in i until end) {
                val s = samples[j].toDouble()
                sum += s * s
            }
            pushLinear((sqrt(sum / (end - i)) / 32768.0).toFloat())
            i = end
        }
    }

    /** Float PCM in -1..1 (ENCODING_PCM_FLOAT). */
    fun submitFloat(samples: FloatArray, count: Int = samples.size) {
        val seg = max(64, segmentSamples)
        val n = min(count, samples.size)
        var i = 0
        while (i < n) {
            val end = min(n, i + seg)
            var sum = 0.0
            for (j in i until end) {
                val s = samples[j].toDouble()
                sum += s * s
            }
            pushLinear(sqrt(sum / (end - i)).toFloat())
            i = end
        }
    }

    /** Linear RMS in 0..1 that you computed yourself. Typical speech is roughly 0.02 to 0.15. */
    fun submitAmplitude(linearRms: Float) = pushLinear(linearRms)

    /** MediaRecorder.getMaxAmplitude() (peak, 0..32767). Scaled down because peak > RMS. */
    fun submitMaxAmplitude(maxAmplitude: Int) = pushLinear(maxAmplitude / 32767f * 0.4f)

    /** SpeechRecognizer onRmsChanged(rmsdB). The platform range is about -2..10 dB. */
    fun submitRecognizerRmsDb(rmsdB: Float) =
        pushNormalized(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))

    /** Visualizer.getWaveForm / OnDataCaptureListener bytes (8-bit unsigned, 128 = silence). */
    fun submitVisualizerWaveform(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        var sum = 0.0
        for (b in bytes) {
            val s = ((b.toInt() and 0xFF) - 128) / 128.0
            sum += s * s
        }
        pushLinear(sqrt(sum / bytes.size).toFloat())
    }

    /** Call at the start of each utterance / listening session. */
    fun reset() {
        synchronized(lock) {
            ring.fill(0f)
            head = 0
            smoothed = 0f
        }
        lastSubmitNanos = 0L
    }

    /**
     * Fills [out] with the most recent levels, oldest first, newest at the last index.
     * Output fades to zero if the producer has gone quiet for more than ~250 ms.
     */
    fun copyLatest(out: FloatArray) {
        val n = out.size
        val last = lastSubmitNanos
        val ageMs = (System.nanoTime() - last) / 1_000_000f
        val gain = when {
            last == 0L -> 0f
            ageMs < 250f -> 1f
            ageMs > 700f -> 0f
            else -> 1f - (ageMs - 250f) / 450f
        }
        synchronized(lock) {
            for (i in 0 until n) {
                val back = n - 1 - i
                out[i] = if (back < capacity) {
                    val idx = (((head - 1 - back) % capacity) + capacity) % capacity
                    ring[idx] * gain
                } else 0f
            }
        }
    }

    private fun pushLinear(rms: Float) {
        val db = 20f * log10(max(rms, 1e-5f))
        // -56 dBFS (near silence) .. -10 dBFS (loud) maps to 0..1
        pushNormalized(((db + 56f) / 46f).coerceIn(0f, 1f))
    }

    private fun pushNormalized(v: Float) {
        synchronized(lock) {
            val k = if (v > smoothed) 0.65f else 0.22f // fast attack, gentle release
            smoothed += (v - smoothed) * k
            ring[head] = smoothed
            head = (head + 1) % capacity
        }
        lastSubmitNanos = System.nanoTime()
    }
}

/** One track for the microphone (LISTENING) and one for Aura's voice output (SPEAKING). */
class AuraAudioBus {
    val mic = AuraLevelTrack()
    val tts = AuraLevelTrack()

    fun resetAll() {
        mic.reset()
        tts.reset()
    }
}

internal fun shouldPollMicrophoneSamples(capturesMic: Boolean, hotwordEnabled: Boolean): Boolean =
    capturesMic || hotwordEnabled
