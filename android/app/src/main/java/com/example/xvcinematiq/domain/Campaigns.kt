package com.example.xvcinematiq.domain

enum class Platform(val label: String) {
    TIKTOK("TikTok"),
    YOUTUBE("YouTube & YouTube Shorts"),
    INSTAGRAM("Instagram Reels"),
    FACEBOOK("Facebook Reels"),
    SNAPCHAT("Snapchat"),
}

data class PromoReel(
    val id: Int,
    val title: String,
    val bpm: Int,
    val voiceover: String,
    val highlights: List<String>,
) {
    init {
        require(bpm in 82..98) { "Promo soundscapes run 82-98 BPM" }
    }
}

/** The 5 opulent XV DYNO promo reels. Presenters are AI and labeled as such; no invented earnings claims. */
object PromoReels {
    const val CLOSING_LINE = "Let XV Cinematiq take you to the next level!"
    const val LAUNCH_LINE = "XV Cinematiq launches December 31st."
    const val AI_DISCLOSURE = "Made with AI. Presenters are AI avatars. Results vary."
    const val WAVE_INTERVAL_HOURS = 36
    val PLATFORMS: List<Platform> = Platform.values().toList()

    val reels: List<PromoReel> = listOf(
        PromoReel(1, "Your Shop Runs While You Sleep", 92,
            "Turn every catchphrase into merch. XV Cinematiq builds your zero-inventory TikTok Shop drops and posts them for you. $CLOSING_LINE",
            listOf("TikTok Shop automation", "Zero inventory", "Catchphrase merch")),
        PromoReel(2, "Pure Gold Voice. Pure Gold You.", 86,
            "Clone your own voice and your own face once. Your digital twin records every episode in your style. $CLOSING_LINE",
            listOf("Pure Gold voice cloning", "Avatar twin")),
        PromoReel(3, "One Episode. Sixteen Clips.", 98,
            "Drop one episode and the Hyper-Clipper cuts up to sixteen vertical clips with hooks and captions, ready to post everywhere. $CLOSING_LINE",
            listOf("16-clip hyper-batching", "Auto captions")),
        PromoReel(4, "Feature Film Mode", 82,
            "Write it, voice it, render it. Paid tiers unlock 90 to 120 minute feature films with Vivid AI Landscapes. $CLOSING_LINE",
            listOf("Feature films", "Vivid AI Landscapes", "Up to 8K masters")),
        PromoReel(5, "Speak to the World", 95,
            "Dub your content into up to 32 languages with lip-sync and grow on every platform at once. $CLOSING_LINE",
            listOf("32-language dubbing", "Multi-platform posting")),
    )

    /** Wave offsets in hours: +0, +36, +72, +108, +144. */
    fun waveOffsetsHours(waves: Int = reels.size): List<Int> = List(waves) { it * WAVE_INTERVAL_HOURS }

    /** Reel i goes out at wave i; every wave posts to all 5 platforms. */
    fun schedule(startEpochMillis: Long): List<Triple<PromoReel, Platform, Long>> =
        reels.flatMapIndexed { i, reel ->
            PLATFORMS.map { p -> Triple(reel, p, startEpochMillis + waveOffsetsHours()[i] * 3_600_000L) }
        }
}

data class ReelStats(
    val reelId: Int,
    val views: Long,
    val clicks: Long,
    val conversions: Long,
    val revenue: Cents,
    val wavesDispatched: Int,
) {
    val ctrPercent: Double get() = if (views == 0L) 0.0 else clicks * 100.0 / views
}

object Leaderboard {
    /** Ranks by attributed revenue, then conversions, then CTR. The first entry gets the #1 badge. */
    fun rank(stats: List<ReelStats>): List<ReelStats> = stats.sortedWith(
        compareByDescending<ReelStats> { it.revenue.value }.thenByDescending { it.conversions }.thenByDescending { it.ctrPercent },
    )

    fun winner(stats: List<ReelStats>): ReelStats? = rank(stats).firstOrNull()?.takeIf { it.views > 0 }
}

/** XV GAMEPLAN 4-wave posting schedule after content is made. */
object GameplanSchedule {
    val WAVES = listOf("Day 1 Launch" to 0, "Day 2 Clip Push" to 1, "Day 3 Collab Spotlight" to 2, "Day 5 Encore" to 4)
}
