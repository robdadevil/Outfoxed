package com.example.game.audio

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class AudioSettingsState(
    val musicMuted: Boolean = false,
    val sfxMuted: Boolean = false,
) {
    val allMuted: Boolean
        get() = musicMuted && sfxMuted
}

/**
 * Lifecycle-aware audio manager for Outfoxed's looping parlor theme song
 * and crisp board-game sound effects, with persistent mute toggles.
 */
class SoundManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _settings = MutableStateFlow(
        AudioSettingsState(
            musicMuted = prefs.getBoolean(KEY_MUSIC_MUTED, false),
            sfxMuted = prefs.getBoolean(KEY_SFX_MUTED, false),
        )
    )
    val settings: StateFlow<AudioSettingsState> = _settings.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val sfxCache = ConcurrentHashMap<SoundEffect, ShortArray>()
    private var musicTrack: AudioTrack? = null
    private var musicBuffer: ShortArray? = null

    @Volatile
    private var isForeground: Boolean = true

    @Volatile
    private var isReleased: Boolean = false

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val sfxAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    init {
        scope.launch {
            prepareMusicAndSfx()
            updateMusicPlayback()
        }
    }

    private fun prepareMusicAndSfx() {
        if (isReleased) return
        try {
            val theme = OutfoxedSynthesizer.buildThemeSongLoop()
            musicBuffer = theme
            SoundEffect.entries.forEach { effect ->
                if (!isReleased) {
                    sfxCache.putIfAbsent(effect, OutfoxedSynthesizer.buildSoundEffect(effect))
                }
            }
            if (!isReleased) {
                createMusicTrackIfNeeded(theme)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio preparation skipped: ${e.message}")
        } finally {
            _isReady.value = true
        }
    }

    private fun createMusicTrackIfNeeded(samples: ShortArray) {
        if (musicTrack != null || isReleased) return
        val bytesCount = samples.size * 2
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(OutfoxedSynthesizer.SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bytesCount)
                .build()

            track.write(samples, 0, samples.size)
            track.setLoopPoints(0, samples.size, -1)
            track.setVolume(MUSIC_VOLUME)
            musicTrack = track
        } catch (e: Exception) {
            Log.w(TAG, "Music AudioTrack unavailable: ${e.message}")
        }
    }

    fun onForegroundChanged(foreground: Boolean) {
        isForeground = foreground
        updateMusicPlayback()
    }

    fun toggleMuteAll() {
        val current = _settings.value
        val nextMuted = !current.allMuted
        prefs.edit()
            .putBoolean(KEY_MUSIC_MUTED, nextMuted)
            .putBoolean(KEY_SFX_MUTED, nextMuted)
            .apply()
        _settings.update { it.copy(musicMuted = nextMuted, sfxMuted = nextMuted) }
        updateMusicPlayback()
        if (!nextMuted) {
            playSfx(SoundEffect.UI_TAP)
        }
    }

    fun toggleMusicMute() {
        val next = !_settings.value.musicMuted
        prefs.edit().putBoolean(KEY_MUSIC_MUTED, next).apply()
        _settings.update { it.copy(musicMuted = next) }
        updateMusicPlayback()
    }

    fun toggleSfxMute() {
        val next = !_settings.value.sfxMuted
        prefs.edit().putBoolean(KEY_SFX_MUTED, next).apply()
        _settings.update { it.copy(sfxMuted = next) }
        if (!next) {
            playSfx(SoundEffect.UI_TAP)
        }
    }

    @Synchronized
    private fun updateMusicPlayback() {
        if (isReleased) return
        val shouldPlay = isForeground && !_settings.value.musicMuted
        val track = musicTrack ?: run {
            val buf = musicBuffer
            if (shouldPlay && buf != null) {
                createMusicTrackIfNeeded(buf)
                musicTrack
            } else null
        } ?: return

        try {
            if (shouldPlay) {
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    track.play()
                }
            } else {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Music playback toggle failed: ${e.message}")
        }
    }

    fun playSfx(effect: SoundEffect) {
        if (isReleased || !isForeground || _settings.value.sfxMuted) return
        scope.launch {
            try {
                val samples = sfxCache.getOrPut(effect) {
                    OutfoxedSynthesizer.buildSoundEffect(effect)
                }
                if (isReleased || _settings.value.sfxMuted) return@launch

                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(OutfoxedSynthesizer.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val track = AudioTrack.Builder()
                    .setAudioAttributes(sfxAudioAttributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()

                track.write(samples, 0, samples.size)
                track.setVolume(SFX_VOLUME)
                track.play()

                val durationMs = (samples.size * 1000L / OutfoxedSynthesizer.SAMPLE_RATE) + 120L
                kotlinx.coroutines.delay(durationMs)
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
            } catch (e: Exception) {
                Log.w(TAG, "SFX playback skipped for $effect: ${e.message}")
            }
        }
    }

    @Synchronized
    fun release() {
        isReleased = true
        try {
            musicTrack?.pause()
            musicTrack?.flush()
            musicTrack?.release()
        } catch (_: Exception) {
        }
        musicTrack = null
        scope.cancel()
    }

    companion object {
        private const val TAG = "SoundManager"
        private const val PREFS_NAME = "outfoxed_audio_prefs"
        private const val KEY_MUSIC_MUTED = "music_muted"
        private const val KEY_SFX_MUTED = "sfx_muted"
        private const val MUSIC_VOLUME = 0.55f
        private const val SFX_VOLUME = 0.90f
    }
}
