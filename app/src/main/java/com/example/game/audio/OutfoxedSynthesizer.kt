package com.example.game.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    UI_TAP,
    DICE_ROLL,
    DICE_MATCH,
    PAWN_STEP,
    CLUE_PICKUP,
    DECODER_MATCH,
    DECODER_MISS,
    SUSPECT_FLIP,
    RULE_OUT,
    FOX_ADVANCE,
    ACHIEVEMENT_UNLOCK,
    GAME_WIN,
    GAME_LOSE,
}

/**
 * Pure-Kotlin procedural audio synthesizer producing a cozy storybook mystery
 * theme loop and tactile board-game sound effects as 16-bit mono PCM buffers.
 * Requires zero external audio assets or runtime permissions.
 */
object OutfoxedSynthesizer {
    const val SAMPLE_RATE = 22_050

    // Note frequencies (Hz)
    private const val D3 = 146.83
    private const val E3 = 164.81
    private const val F3 = 174.61
    private const val G3 = 196.00
    private const val A3 = 220.00
    private const val Bb3 = 233.08
    private const val B3 = 246.94
    private const val C4 = 261.63
    private const val Cs4 = 277.18
    private const val D4 = 293.66
    private const val E4 = 329.63
    private const val F4 = 349.23
    private const val Fs4 = 369.99
    private const val G4 = 392.00
    private const val A4 = 440.00
    private const val Bb4 = 466.16
    private const val C5 = 523.25
    private const val Cs5 = 554.37
    private const val D5 = 587.33
    private const val E5 = 659.25
    private const val F5 = 698.46
    private const val Fs5 = 739.99
    private const val G5 = 783.99
    private const val A5 = 880.00
    private const val Bb5 = 932.33
    private const val C6 = 1046.50
    private const val D6 = 1174.66

    /**
     * Synthesizes a seamlessly looping 16-bar cozy detective parlor waltz/capers theme
     * in D minor (~16 seconds at 120 BPM, 8th-note grid of 64 steps).
     */
    fun buildThemeSongLoop(): ShortArray {
        val stepSeconds = 0.25 // 8th note at 120 BPM
        val totalSteps = 64    // 8 bars of 4/4 (16 seconds total)
        val totalSamples = (SAMPLE_RATE * totalSteps * stepSeconds).toInt()
        val mix = FloatArray(totalSamples)

        // Sneaky, whimsical pizzicato melody (step -> Pair(frequency, durationInSteps))
        val melody: List<Triple<Int, Double, Double>> = listOf(
            // Phrase 1: Dm sneaky tiptoe
            Triple(0, D5, 1.0), Triple(2, F5, 1.0), Triple(4, A5, 1.5), Triple(6, G5, 1.0),
            Triple(8, F5, 1.0), Triple(10, E5, 1.0), Triple(12, D5, 2.0), Triple(15, A4, 0.8),
            // Phrase 2: Gm curiosity
            Triple(16, Bb4, 1.0), Triple(18, D5, 1.0), Triple(20, G5, 1.5), Triple(22, F5, 1.0),
            Triple(24, E5, 1.0), Triple(26, D5, 1.0), Triple(28, Cs5, 2.0), Triple(30, A4, 1.0),
            // Phrase 3: Dm -> F playful clue chase
            Triple(32, D5, 0.9), Triple(33, E5, 0.9), Triple(34, F5, 1.0), Triple(36, A5, 1.2),
            Triple(38, Bb5, 0.9), Triple(40, A5, 1.0), Triple(42, G5, 1.0), Triple(44, F5, 1.5),
            Triple(46, E5, 1.0),
            // Phrase 4: Bb -> A7 -> Dm cadence back to top
            Triple(48, D5, 1.0), Triple(50, F5, 1.0), Triple(52, E5, 1.0), Triple(54, Cs5, 1.0),
            Triple(56, D5, 1.5), Triple(58, A4, 1.0), Triple(60, D5, 2.5),
        )

        melody.forEach { (step, freq, durSteps) ->
            addPizzicatoNote(
                buffer = mix,
                startSample = (step * stepSeconds * SAMPLE_RATE).toInt(),
                freq = freq,
                durationSec = durSteps * stepSeconds * 1.4,
                gain = 0.24f,
                brightness = 0.28f,
            )
        }

        // Upright walking pizzicato bass
        val bass: List<Pair<Int, Double>> = listOf(
            0 to D3, 2 to A3, 4 to F3, 6 to A3,
            8 to D3, 10 to A3, 12 to F3, 14 to E3,
            16 to G3, 18 to D3, 20 to Bb3, 22 to D3,
            24 to A3, 26 to E3, 28 to Cs4, 30 to A3,
            32 to D3, 34 to A3, 36 to F3, 38 to A3,
            40 to C4, 42 to G3, 44 to F3, 46 to G3,
            48 to Bb3, 50 to F3, 52 to A3, 54 to E3,
            56 to D3, 58 to A3, 60 to D3, 62 to A3,
        )
        bass.forEach { (step, freq) ->
            addBassPluck(
                buffer = mix,
                startSample = (step * stepSeconds * SAMPLE_RATE).toInt(),
                freq = freq,
                durationSec = stepSeconds * 1.9,
                gain = 0.19f,
            )
        }

        // Light off-beat parlor music-box chords (gentle harp shimmer on beats 2 & 4)
        val chords: List<Pair<Int, List<Double>>> = listOf(
            2 to listOf(F4, A4), 6 to listOf(F4, A4),
            10 to listOf(F4, A4), 14 to listOf(E4, A4),
            18 to listOf(G4, Bb4), 22 to listOf(G4, Bb4),
            26 to listOf(E4, A4), 30 to listOf(Cs4, E4),
            34 to listOf(F4, A4), 38 to listOf(F4, A4),
            42 to listOf(E4, G4), 46 to listOf(F4, A4),
            50 to listOf(F4, Bb4), 54 to listOf(E4, A4),
            58 to listOf(F4, A4), 62 to listOf(F4, A4),
        )
        chords.forEach { (step, notes) ->
            val start = (step * stepSeconds * SAMPLE_RATE).toInt()
            notes.forEach { freq ->
                addPizzicatoNote(
                    buffer = mix,
                    startSample = start,
                    freq = freq,
                    durationSec = stepSeconds * 1.15,
                    gain = 0.055f,
                    brightness = 0.12f,
                )
            }
        }

        // Gentle boundary fade for click-free looping
        val fadeSamples = (SAMPLE_RATE * 0.02).toInt()
        for (i in 0 until fadeSamples) {
            val factor = i.toFloat() / fadeSamples
            mix[i] *= factor
            mix[totalSamples - 1 - i] *= factor
        }

        return floatToPcm16(mix, targetPeak = 0.42f)
    }

    fun buildSoundEffect(effect: SoundEffect): ShortArray {
        val rng = Random(effect.ordinal * 997 + 42)
        return when (effect) {
            SoundEffect.UI_TAP -> {
                val buf = FloatArray((SAMPLE_RATE * 0.06).toInt())
                addWoodTap(buf, 0, freq = 640.0, durationSec = 0.045, gain = 0.35f)
                floatToPcm16(buf, 0.38f)
            }

            SoundEffect.DICE_ROLL -> {
                val buf = FloatArray((SAMPLE_RATE * 0.42).toInt())
                val hits = listOf(0.00 to 520.0, 0.09 to 670.0, 0.19 to 590.0, 0.28 to 760.0)
                hits.forEachIndexed { idx, (timeSec, freq) ->
                    val start = (timeSec * SAMPLE_RATE).toInt()
                    val gain = 0.32f - idx * 0.04f
                    addWoodTap(buf, start, freq = freq, durationSec = 0.065, gain = gain)
                    addFilteredNoiseBurst(buf, start, durationSec = 0.025, gain = gain * 0.45f, rng = rng)
                }
                floatToPcm16(buf, 0.65f)
            }

            SoundEffect.DICE_MATCH -> {
                val buf = FloatArray((SAMPLE_RATE * 0.55).toInt())
                addPizzicatoNote(buf, 0, D5, 0.28, 0.32f, 0.35f)
                addPizzicatoNote(buf, (0.09 * SAMPLE_RATE).toInt(), Fs5, 0.30, 0.34f, 0.35f)
                addPizzicatoNote(buf, (0.18 * SAMPLE_RATE).toInt(), A5, 0.36, 0.38f, 0.40f)
                floatToPcm16(buf, 0.68f)
            }

            SoundEffect.PAWN_STEP -> {
                val buf = FloatArray((SAMPLE_RATE * 0.14).toInt())
                addWoodTap(buf, 0, freq = 340.0, durationSec = 0.09, gain = 0.45f)
                addWoodTap(buf, (0.03 * SAMPLE_RATE).toInt(), freq = 510.0, durationSec = 0.06, gain = 0.20f)
                floatToPcm16(buf, 0.55f)
            }

            SoundEffect.CLUE_PICKUP -> {
                val buf = FloatArray((SAMPLE_RATE * 0.42).toInt())
                addBellNote(buf, 0, G5, 0.24, 0.28f)
                addBellNote(buf, (0.10 * SAMPLE_RATE).toInt(), D6, 0.30, 0.32f)
                floatToPcm16(buf, 0.60f)
            }

            SoundEffect.DECODER_MATCH -> {
                val buf = FloatArray((SAMPLE_RATE * 0.72).toInt())
                addBellNote(buf, 0, C5, 0.30, 0.28f)
                addBellNote(buf, (0.08 * SAMPLE_RATE).toInt(), E5, 0.32, 0.30f)
                addBellNote(buf, (0.16 * SAMPLE_RATE).toInt(), G5, 0.36, 0.32f)
                addBellNote(buf, (0.24 * SAMPLE_RATE).toInt(), C6, 0.46, 0.36f)
                floatToPcm16(buf, 0.68f)
            }

            SoundEffect.DECODER_MISS -> {
                val buf = FloatArray((SAMPLE_RATE * 0.46).toInt())
                addPizzicatoNote(buf, 0, E4, 0.22, 0.34f, 0.18f)
                addPizzicatoNote(buf, (0.14 * SAMPLE_RATE).toInt(), C4, 0.28, 0.34f, 0.12f)
                floatToPcm16(buf, 0.58f)
            }

            SoundEffect.SUSPECT_FLIP -> {
                val buf = FloatArray((SAMPLE_RATE * 0.16).toInt())
                addFilteredNoiseBurst(buf, 0, durationSec = 0.09, gain = 0.34f, rng = rng)
                addWoodTap(buf, (0.04 * SAMPLE_RATE).toInt(), freq = 720.0, durationSec = 0.05, gain = 0.20f)
                floatToPcm16(buf, 0.50f)
            }

            SoundEffect.RULE_OUT -> {
                val buf = FloatArray((SAMPLE_RATE * 0.18).toInt())
                addWoodTap(buf, 0, freq = 220.0, durationSec = 0.11, gain = 0.42f)
                addFilteredNoiseBurst(buf, 0, durationSec = 0.04, gain = 0.22f, rng = rng)
                floatToPcm16(buf, 0.55f)
            }

            SoundEffect.FOX_ADVANCE -> {
                val buf = FloatArray((SAMPLE_RATE * 0.68).toInt())
                val notes = listOf(0.00 to F3, 0.13 to E3, 0.26 to D3, 0.40 to 116.54)
                notes.forEach { (t, f) ->
                    addBassPluck(buf, (t * SAMPLE_RATE).toInt(), f, 0.22, 0.42f)
                }
                floatToPcm16(buf, 0.65f)
            }

            SoundEffect.ACHIEVEMENT_UNLOCK -> {
                val buf = FloatArray((SAMPLE_RATE * 0.95).toInt())
                addBellNote(buf, 0, A4, 0.36, 0.26f)
                addBellNote(buf, (0.10 * SAMPLE_RATE).toInt(), Cs5, 0.38, 0.28f)
                addBellNote(buf, (0.20 * SAMPLE_RATE).toInt(), E5, 0.42, 0.32f)
                addBellNote(buf, (0.30 * SAMPLE_RATE).toInt(), A5, 0.62, 0.36f)
                floatToPcm16(buf, 0.72f)
            }

            SoundEffect.GAME_WIN -> {
                val buf = FloatArray((SAMPLE_RATE * 1.35).toInt())
                addPizzicatoNote(buf, 0, D4, 0.32, 0.26f, 0.32f)
                addPizzicatoNote(buf, (0.12 * SAMPLE_RATE).toInt(), Fs4, 0.34, 0.28f, 0.32f)
                addPizzicatoNote(buf, (0.24 * SAMPLE_RATE).toInt(), A4, 0.38, 0.30f, 0.34f)
                // Celebratory chord sustain
                val chordStart = (0.36 * SAMPLE_RATE).toInt()
                addBellNote(buf, chordStart, D5, 0.92, 0.28f)
                addBellNote(buf, chordStart, Fs5, 0.92, 0.22f)
                addBellNote(buf, chordStart, A5, 0.92, 0.24f)
                addBassPluck(buf, chordStart, D3, 0.92, 0.24f)
                floatToPcm16(buf, 0.78f)
            }

            SoundEffect.GAME_LOSE -> {
                val buf = FloatArray((SAMPLE_RATE * 1.25).toInt())
                addPizzicatoNote(buf, 0, D4, 0.28, 0.30f, 0.16f)
                addPizzicatoNote(buf, (0.20 * SAMPLE_RATE).toInt(), C4, 0.28, 0.28f, 0.14f)
                addPizzicatoNote(buf, (0.40 * SAMPLE_RATE).toInt(), Bb3, 0.32, 0.28f, 0.12f)
                addBassPluck(buf, (0.62 * SAMPLE_RATE).toInt(), A3, 0.58, 0.36f)
                addPizzicatoNote(buf, (0.62 * SAMPLE_RATE).toInt(), E4, 0.54, 0.18f, 0.10f)
                floatToPcm16(buf, 0.68f)
            }
        }
    }

    private fun addPizzicatoNote(
        buffer: FloatArray,
        startSample: Int,
        freq: Double,
        durationSec: Double,
        gain: Float,
        brightness: Float,
    ) {
        val len = (SAMPLE_RATE * durationSec).toInt()
        val end = minOf(buffer.size, startSample + len)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val attack = (t / 0.008).coerceAtMost(1.0)
            val env = attack * exp(-t * 5.6)
            val phase = 2.0 * PI * freq * t
            val wave = sin(phase) + brightness * sin(2.0 * phase) + (brightness * 0.25) * sin(3.0 * phase)
            buffer[i] += (wave * env * gain).toFloat()
        }
    }

    private fun addBassPluck(
        buffer: FloatArray,
        startSample: Int,
        freq: Double,
        durationSec: Double,
        gain: Float,
    ) {
        val len = (SAMPLE_RATE * durationSec).toInt()
        val end = minOf(buffer.size, startSample + len)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val attack = (t / 0.012).coerceAtMost(1.0)
            val env = attack * exp(-t * 4.2)
            val phase = 2.0 * PI * freq * t
            val wave = sin(phase) + 0.22 * sin(2.0 * phase)
            buffer[i] += (wave * env * gain).toFloat()
        }
    }

    private fun addBellNote(
        buffer: FloatArray,
        startSample: Int,
        freq: Double,
        durationSec: Double,
        gain: Float,
    ) {
        val len = (SAMPLE_RATE * durationSec).toInt()
        val end = minOf(buffer.size, startSample + len)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val attack = (t / 0.005).coerceAtMost(1.0)
            val env = attack * exp(-t * 4.8)
            val phase = 2.0 * PI * freq * t
            val wave = sin(phase) + 0.30 * sin(2.0 * phase) + 0.14 * sin(3.98 * phase)
            buffer[i] += (wave * env * gain).toFloat()
        }
    }

    private fun addWoodTap(
        buffer: FloatArray,
        startSample: Int,
        freq: Double,
        durationSec: Double,
        gain: Float,
    ) {
        val len = (SAMPLE_RATE * durationSec).toInt()
        val end = minOf(buffer.size, startSample + len)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val env = exp(-t * 48.0)
            val pitchDrop = freq * (1.0 + 0.18 * exp(-t * 60.0))
            val phase = 2.0 * PI * pitchDrop * t
            buffer[i] += (sin(phase) * env * gain).toFloat()
        }
    }

    private fun addFilteredNoiseBurst(
        buffer: FloatArray,
        startSample: Int,
        durationSec: Double,
        gain: Float,
        rng: Random,
    ) {
        val len = (SAMPLE_RATE * durationSec).toInt()
        val end = minOf(buffer.size, startSample + len)
        var prev = 0f
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val env = exp(-t * 36.0).toFloat()
            val raw = (rng.nextFloat() * 2f - 1f)
            // Simple smoothing filter to soften harsh hiss
            val smooth = prev * 0.55f + raw * 0.45f
            prev = smooth
            buffer[i] += smooth * env * gain
        }
    }

    private fun floatToPcm16(samples: FloatArray, targetPeak: Float): ShortArray {
        var maxAbs = 0f
        for (s in samples) {
            val a = kotlin.math.abs(s)
            if (a > maxAbs) maxAbs = a
        }
        val scale = if (maxAbs > 0.0001f) (targetPeak / maxAbs).coerceAtMost(1.5f) else 1f
        return ShortArray(samples.size) { idx ->
            val v = (samples[idx] * scale).coerceIn(-1f, 1f)
            (v * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
