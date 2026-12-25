package com.example.xvcinematiq.domain

/** Private Stealth Mode: the app boots private and stages everything until the owner taps GO PUBLIC. */
data class ReleaseState(val isPublicReleaseEnabled: Boolean = false) {
    val badge: String get() = if (isPublicReleaseEnabled) "PUBLIC LIVE" else "PRIVATE STEALTH MODE • LAUNCHES DEC 31, 2026"

    fun daysUntilLaunch(today: java.time.LocalDate): Long =
        java.time.temporal.ChronoUnit.DAYS.between(today, LAUNCH_DATE).coerceAtLeast(0)

    companion object {
        /** Planned public launch. Going public still needs the owner to tap GO PUBLIC and confirm. */
        val LAUNCH_DATE: java.time.LocalDate = java.time.LocalDate.of(2026, 12, 31)

        /** Launch moment: midnight US Central on LAUNCH_DATE (the server uses the same rule for renders). */
        val LAUNCH_INSTANT: java.time.Instant = LAUNCH_DATE.atTime(6, 0).toInstant(java.time.ZoneOffset.UTC)

        fun isLaunched(now: java.time.Instant = java.time.Instant.now()): Boolean = !now.isBefore(LAUNCH_INSTANT)
    }
    fun goPublic(confirmed: Boolean) = if (confirmed) copy(isPublicReleaseEnabled = true) else this
    fun lockPrivate() = copy(isPublicReleaseEnabled = false)

    /** Network dispatch is allowed only when public. Otherwise the payload is staged locally. */
    val mayDispatch: Boolean get() = isPublicReleaseEnabled
}

/**
 * Memory sync policy for the in-app Claude console: flush every 2 prompts or 20 seconds,
 * plus a restore checkpoint every 30 seconds.
 */
object MemorySyncPolicy {
    const val NAME = "CONTINUOUS_30S_SUPERMEMORY_RESTORE_AND_2_PROMPTS"
    const val FLUSH_EVERY_PROMPTS = 2
    const val FLUSH_EVERY_SECONDS = 20
    const val RESTORE_EVERY_SECONDS = 30
    val VAULTS = listOf("xv-cinematiq-scripts-vault", "xv-cinematiq-audio-vault", "xv-cinematiq-video-vault")
}

class MemoryHeartbeat(startEpochSec: Long) {
    var promptsSinceFlush = 0; private set
    var lastFlushSec = startEpochSec; private set
    var lastRestoreSec = startEpochSec; private set
    val checkpoints = mutableListOf<Pair<Long, String>>()

    fun onPrompt(nowSec: Long): Boolean {
        promptsSinceFlush++
        return maybeFlush(nowSec)
    }

    /** Called on a timer tick. Returns the actions taken ("flush", "restore"). */
    fun tick(nowSec: Long): List<String> {
        val actions = mutableListOf<String>()
        if (maybeFlush(nowSec)) actions += "flush"
        if (nowSec - lastRestoreSec >= MemorySyncPolicy.RESTORE_EVERY_SECONDS) {
            lastRestoreSec = nowSec
            checkpoints += nowSec to "restore"
            actions += "restore"
        }
        return actions
    }

    fun secondsUntilRestore(nowSec: Long): Long =
        (MemorySyncPolicy.RESTORE_EVERY_SECONDS - (nowSec - lastRestoreSec)).coerceAtLeast(0)

    private fun maybeFlush(nowSec: Long): Boolean {
        val due = promptsSinceFlush >= MemorySyncPolicy.FLUSH_EVERY_PROMPTS ||
            (promptsSinceFlush > 0 && nowSec - lastFlushSec >= MemorySyncPolicy.FLUSH_EVERY_SECONDS)
        if (due) {
            promptsSinceFlush = 0
            lastFlushSec = nowSec
            checkpoints += nowSec to "flush"
        }
        return due
    }
}

/** One Mi$ta1500 song from the server playlist (the owner manages it in the admin console). */
data class MusicTrack(val id: Long, val title: String, val artist: String, val url: String)

/** What the speaker is really doing, so the pill never claims music is playing when it isn't. */
enum class AudioPhase { LOADING, NO_TRACKS, BUFFERING, PLAYING, PAUSED_BY_USER, PAUSED_BACKGROUND, ERROR }

/**
 * Mi$ta1500 artist-locked player rules. XV Player shuffles the songs and never stops while the app is open.
 * Lite: always on with sound. Pro (paid tiers): may mute; muting turns the sound down, the music keeps playing.
 * The songs come from the server playlist; nothing is hard-coded.
 */
data class Mista1500Player(
    val tier: LicenseTier,
    val isUserMuted: Boolean = false,
    val currentTrackIndex: Int = 0,
) {
    val artistLocked = "Mi\$ta1500"
    /** Lite can't mute, whatever is saved on the phone. */
    val wantsSound: Boolean get() = !tier.isPaid || !isUserMuted

    fun toggleMute(): Mista1500Player = if (tier.isPaid) copy(isUserMuted = !isUserMuted) else copy(isUserMuted = false)

    /** Index of the song to play, kept inside the playlist. */
    fun indexIn(size: Int): Int = if (size <= 0) 0 else Math.floorMod(currentTrackIndex, size)

    /** Next song in playlist order (wraps around). */
    fun next(size: Int): Mista1500Player = if (size <= 1) copy(currentTrackIndex = 0) else copy(currentTrackIndex = (indexIn(size) + 1) % size)

    /** A different random song. */
    fun shuffle(size: Int, random: java.util.Random = java.util.Random()): Mista1500Player {
        if (size < 2) return copy(currentTrackIndex = 0)
        val now = indexIn(size)
        var i: Int
        do { i = random.nextInt(size) } while (i == now)
        return copy(currentTrackIndex = i)
    }

    /** Muting only turns the sound down: the music never stops while the app is open. */
    val volume: Float get() = if (wantsSound) 1f else 0f

    /** Should the player be running right now? Muted or not, it keeps playing. */
    fun shouldPlay(foreground: Boolean, playlistSize: Int): Boolean = foreground && playlistSize > 0

    fun pillLabel(phase: AudioPhase, track: MusicTrack?): String = when (phase) {
        AudioPhase.LOADING -> "Mi\$ta1500 • Loading songs…"
        AudioPhase.NO_TRACKS -> "Mi\$ta1500 • No songs added yet"
        AudioPhase.BUFFERING -> "Mi\$ta1500 • Starting ${track?.title ?: ""}".trimEnd()
        AudioPhase.PLAYING -> "♪ ${track?.title ?: artistLocked}" + when { !tier.isPaid -> " • Lite"; !wantsSound -> " • Muted"; else -> "" }
        AudioPhase.PAUSED_BY_USER -> "Mi\$ta1500 • Paused"
        AudioPhase.PAUSED_BACKGROUND -> "Mi\$ta1500 • Paused"
        AudioPhase.ERROR -> "Mi\$ta1500 • Can't reach the music"
    }
}

object OwnerIntro {
    const val DEFAULT_AVATAR_ID = "c97bea51ec034a28a7ac347f83996373"
    const val DEFAULT_VOICE_ID = "yEf9bHTYZwVmU2tKh8yS"

    val SCRIPT = """
        Welcome to XV Cinematiq, powered by the XV DYNO Master Engine. I'm the owner of XV Industries.
        You start on Cinematiq Lite for free: 720p, one render lane, three clips per episode. On Lite, revenue from your content splits 40 percent to you, 50 percent to XV Industries, and 10 percent to the app.
        Creator Supreme is a one-time 500 dollars: 4K, four lanes, eight clips per episode, eight voice clones, feature films up to 90 minutes with Vivid AI Landscapes, and 100 percent commercial rights.
        Enterprise Empire, 2,500 dollars, is the top: up to 8K, sixteen clips per batch, unlimited voices in 32 languages, and 120-minute features.
        Pure Gold cloning gives you your own voice and face as a digital twin. XV Gameplan launches what you make, matches you with brands, and schedules your posts.
        Your work saves continuously, so nothing gets lost. Let XV Cinematiq take you to the next level.
    """.trimIndent()
}
