package com.example.xvcinematiq.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.example.xvcinematiq.domain.AudioPhase
import com.example.xvcinematiq.domain.MusicTrack

/**
 * Streams one Mi$ta1500 song at a time with Android's MediaPlayer. It asks for audio focus,
 * pauses when another app (a call, a video) takes the speaker, and reports what it is really
 * doing through [onPhase]. All calls are made on the main thread.
 */
class MistaAudio(
    context: Context,
    private val onPhase: (AudioPhase) -> Unit,
    private val onTrackEnded: () -> Unit,
    private val onTrackFailed: () -> Unit,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val main = Handler(Looper.getMainLooper())
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var player: MediaPlayer? = null
    private var loadedUrl: String? = null
    private var prepared = false
    private var wantPlaying = false
    private var focusLost = false
    private var released = false
    private var muted = false
    private var ducked = false

    private fun volume(): Float = if (muted) 0f else if (ducked) 0.25f else 1f
    private fun applyVolume() { val v = volume(); player?.setVolume(v, v) }

    /** Pro mute: sound off, playback keeps going. */
    fun setMuted(on: Boolean) { muted = on; applyVolume() }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        main.post {
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    focusLost = true
                    player?.takeIf { prepared && it.isPlaying }?.pause()
                    if (wantPlaying) onPhase(AudioPhase.PAUSED_BACKGROUND)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> { ducked = true; applyVolume() }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focusLost = false
                    ducked = false
                    applyVolume()
                    if (wantPlaying && prepared) { player?.start(); onPhase(AudioPhase.PLAYING) }
                }
            }
        }
    }
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener(focusListener, main)
        .setWillPauseWhenDucked(false)
        .build()

    /** Plays [track] (loading it first if it isn't the current one). */
    fun play(track: MusicTrack) {
        if (released) return
        wantPlaying = true
        if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusLost = true
            onPhase(AudioPhase.PAUSED_BACKGROUND)
            if (loadedUrl != track.url) load(track, startWhenReady = false)
            return
        }
        focusLost = false
        if (loadedUrl == track.url && player != null) {
            if (prepared) { player?.start(); onPhase(AudioPhase.PLAYING) } else onPhase(AudioPhase.BUFFERING)
            return
        }
        load(track, startWhenReady = true)
    }

    /** Pauses and keeps the song loaded so it resumes where it stopped. */
    fun pause(phase: AudioPhase) {
        wantPlaying = false
        player?.takeIf { prepared && it.isPlaying }?.pause()
        audioManager.abandonAudioFocusRequest(focusRequest)
        onPhase(phase)
    }

    fun release() {
        released = true
        wantPlaying = false
        audioManager.abandonAudioFocusRequest(focusRequest)
        player?.release()
        player = null
        loadedUrl = null
    }

    private fun load(track: MusicTrack, startWhenReady: Boolean) {
        player?.release()
        prepared = false
        loadedUrl = track.url
        onPhase(AudioPhase.BUFFERING)
        val mp = MediaPlayer()
        player = mp
        mp.setAudioAttributes(attributes)
        volume().let { mp.setVolume(it, it) }
        mp.setOnPreparedListener {
            if (player !== mp) return@setOnPreparedListener
            prepared = true
            if (wantPlaying && startWhenReady && !focusLost) { mp.start(); onPhase(AudioPhase.PLAYING) }
        }
        mp.setOnCompletionListener { if (player === mp) onTrackEnded() }
        mp.setOnErrorListener { _, _, _ ->
            if (player === mp) {
                prepared = false
                loadedUrl = null
                onTrackFailed()
            }
            true
        }
        try {
            mp.setDataSource(track.url)
            mp.prepareAsync()
        } catch (e: Exception) {
            loadedUrl = null
            onTrackFailed()
        }
    }
}
