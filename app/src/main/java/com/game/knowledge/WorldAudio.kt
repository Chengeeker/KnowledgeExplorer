package com.game.knowledge

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log

/**
 * Original Math Planet music/effects reused in Knowledge Explorer.
 * Keeps playback on the main looper; pauses background music for speech and app background.
 */
internal object WorldMusicLevels {
    fun gain(musicEnabled:Boolean,volumePercent:Int,foreground:Boolean,speaking:Boolean):Float {
        if(!foreground || !musicEnabled) return 0f
        // PA2373 A/B/A tests: a concurrent, merely ducked MediaPlayer track
        // stretches ~3s AudioTrack speech to ~4.2s. Stop the second stream.
        if(speaking) return 0f
        return (.35f * volumePercent.coerceIn(0,100)/100f).coerceIn(0f,1f)
    }
}

internal object MusicContinuityPolicy {
    /** Do not pause BGM during orientation/configuration changes; only when truly backgrounded. */
    fun shouldPauseForLifecycle(isChangingConfigurations: Boolean): Boolean =
        !isChangingConfigurations

    /** Restore saved position only if the platform reset playback back to 0 on resume. */
    fun shouldRestorePosition(currentPositionMs: Int, savedPositionMs: Int): Boolean =
        savedPositionMs > 250 && currentPositionMs == 0
}

enum class KnowledgeCue(val rawName: String, val volume: Float) {
    REVEAL("cue_reveal", 0.55f),
    BADGE("cue_badge", 0.65f),
    STEP("cue_step", 0.42f),
    COIN("cue_coin", 0.58f),
    VICTORY("cue_victory", 0.68f),
    BOOKMARK("cue_bookmark", 0.48f)
}

class WorldAudio(context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var disposed = false
    private var configured = false
    private var foreground = false
    private var musicEnabled = true
    private var effectsEnabled = true
    private var volumePercent = 55
    private var narratorSpeaking = false
    private var fadeSerial = 0
    private var currentVolume = 0f
    private var pausedMusicPositionMs = 0
    private var lastClickAt = 0L

    private val player = runCatching {
        MediaPlayer.create(context, R.raw.adventure_loop)?.apply {
            isLooping = true
            setVolume(0f, 0f)
            setOnErrorListener { _, what, extra ->
                Log.w("KnowledgeMusic", "MediaPlayer error $what/$extra")
                true
            }
        }
    }.onFailure { Log.w("KnowledgeMusic", "Background music unavailable", it) }.getOrNull()

    private val soundPool = runCatching {
        SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
    }.getOrNull()
    private val tapId = soundPool?.load(context, R.raw.tap, 1) ?: 0
    private val successId = soundPool?.load(context, R.raw.success, 1) ?: 0
    private val retryId = soundPool?.load(context, R.raw.retry, 1) ?: 0
    private val cueIds: Map<KnowledgeCue, Int> = KnowledgeCue.entries.associateWith { cue ->
        val resId = context.resources.getIdentifier(cue.rawName, "raw", context.packageName)
        if (resId != 0) soundPool?.load(context, resId, 1) ?: 0 else 0
    }

    fun configure(music: Boolean, percent: Int, effects: Boolean) {
        if (disposed) return
        val clamped = percent.coerceIn(0, 100)
        if (configured && musicEnabled == music && volumePercent == clamped && effectsEnabled == effects) {
            return
        }
        configured = true
        musicEnabled = music
        volumePercent = clamped
        effectsEnabled = effects
        refresh()
    }

    fun setForeground(active: Boolean) {
        if (disposed || foreground == active) return
        foreground = active
        refresh()
    }

    fun setNarrating(active: Boolean) {
        if (disposed || narratorSpeaking == active) return
        narratorSpeaking = active
        refresh()
    }

    private fun refresh() {
        val p = player ?: return
        val target = WorldMusicLevels.gain(
            musicEnabled,volumePercent,foreground,narratorSpeaking)
        val play = target > .001f
        if (!play) {
            // Speech needs the audio mixer to itself. Zero volume alone does
            // NOT remove the active MediaPlayer track from AudioFlinger.
            fadeSerial++
            currentVolume = 0f
            runCatching {
                p.setVolume(0f, 0f)
                if (p.isPlaying) {
                    pausedMusicPositionMs = runCatching { p.currentPosition }.getOrDefault(pausedMusicPositionMs)
                    p.pause()
                    if (narratorSpeaking)
                        Log.i("KnowledgeMusic", "BGM paused before speech")
                }
            }.onFailure { Log.w("KnowledgeMusic", "Pause failed", it) }
            return
        }
        runCatching {
            if (!p.isPlaying) {
                currentVolume = 0f
                p.setVolume(0f, 0f)
                val currentPos = runCatching { p.currentPosition }.getOrDefault(0)
                if (MusicContinuityPolicy.shouldRestorePosition(currentPos, pausedMusicPositionMs)) {
                    runCatching { p.seekTo(pausedMusicPositionMs) }
                }
                p.start()
                Log.i("KnowledgeMusic", "BGM resumed between speech requests")
            }
            fadeTo(target, 220L)
        }.onFailure { Log.w("KnowledgeMusic", "Start failed", it) }
    }

    private fun fadeTo(target: Float, durationMs: Long) {
        fadeSerial++
        val serial = fadeSerial
        val initial = currentVolume
        val start = SystemClock.uptimeMillis()
        main.post(object : Runnable {
            override fun run() {
                if (disposed || serial != fadeSerial || !foreground || !musicEnabled) return
                val fraction = ((SystemClock.uptimeMillis() - start).toFloat() / durationMs)
                    .coerceIn(0f, 1f)
                val next = initial + (target - initial) * fraction
                currentVolume = next
                runCatching {player?.setVolume(next, next)}
                if (fraction < 1f) main.postDelayed(this, 16L)
            }
        })
    }

    fun tap() {
        val now = SystemClock.elapsedRealtime()
        if (disposed || !foreground || !effectsEnabled || narratorSpeaking ||
            now - lastClickAt < 170L) return
        lastClickAt = now
        runCatching {soundPool?.play(tapId, .30f, .30f, 1, 0, 1f)}
    }

    fun success() {
        if (disposed || !foreground || !effectsEnabled || narratorSpeaking) return
        runCatching {soundPool?.play(successId, .70f, .70f, 1, 0, 1f)}
    }

    fun retry() {
        if (disposed || !foreground || !effectsEnabled || narratorSpeaking) return
        runCatching {soundPool?.play(retryId, .53f, .53f, 1, 0, 1f)}
    }

    fun playCue(cue: KnowledgeCue) {
        if (disposed || !foreground || !effectsEnabled || narratorSpeaking) return
        val id = cueIds[cue] ?: 0
        if (id != 0) runCatching { soundPool?.play(id, cue.volume, cue.volume, 1, 0, 1f) }
    }

    fun close() {
        disposed = true
        fadeSerial++
        pausedMusicPositionMs = 0
        runCatching {
            player?.stop()
            player?.release()
            soundPool?.release()
        }
    }
}
