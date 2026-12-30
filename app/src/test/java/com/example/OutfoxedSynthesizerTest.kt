package com.example

import com.example.game.audio.OutfoxedSynthesizer
import com.example.game.audio.SoundEffect
import org.junit.Assert.assertTrue
import org.junit.Test

class OutfoxedSynthesizerTest {

    @Test
    fun themeSongLoopGeneratesNonSilentBoundedAudio() {
        val pcm = OutfoxedSynthesizer.buildThemeSongLoop()
        assertTrue("Theme song should be longer than 10 seconds", pcm.size > OutfoxedSynthesizer.SAMPLE_RATE * 10)
        assertTrue("Theme song must contain audible signal", pcm.any { kotlin.math.abs(it.toInt()) > 500 })
        // Check gentle loop boundary
        assertTrue("Loop start should fade in quietly", kotlin.math.abs(pcm.first().toInt()) < 200)
        assertTrue("Loop end should fade out quietly", kotlin.math.abs(pcm.last().toInt()) < 200)
    }

    @Test
    fun allSoundEffectsGenerateValidAudibleBuffers() {
        SoundEffect.entries.forEach { effect ->
            val pcm = OutfoxedSynthesizer.buildSoundEffect(effect)
            assertTrue("$effect buffer should be non-empty", pcm.isNotEmpty())
            assertTrue("$effect should contain audible signal", pcm.any { kotlin.math.abs(it.toInt()) > 500 })
        }
    }
}
