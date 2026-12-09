package com.example.xvcinematiq.domain

/** The three escalating XV Cinematiq license tiers. */
enum class LicenseTier(
    val displayName: String,
    val badge: String,
    val speedMultiplier: Int,
    val priceUsd: Int,
) {
    LITE_FREE("Cinematiq Lite (\$0)", "LITE 1X", 1, 0),
    CREATOR_SUPREME_500("Creator Supreme (\$500 Perpetual)", "SUPREME 4X", 4, 500),
    ENTERPRISE_2500("Enterprise Empire (\$2,500 Agency)", "APEX 16X", 16, 2_500);

    val isPaid: Boolean get() = this != LITE_FREE
}

/** What each tier unlocks. Numbers are limits the app enforces; real output depends on connected providers. */
data class TierCapabilities(
    val exportResolution: String,
    val watermarked: Boolean,
    val renderLanes: Int,
    val clipsPerBatch: Int,
    val voiceCloneSlots: Int?, // null = unlimited
    val voiceSampleRateHz: Int,
    val voiceLanguages: Int,
    val avatarFidelity: String,
    val featureFilmMinutes: Int?, // null = not available
    val vividLandscapes: Boolean,
    val gameplanProcurement: Boolean,
    val apiProcurement: Boolean,
    val audioMuteAllowed: Boolean,
    val priorityClearinghouse: Boolean,
)

object Tiers {
    const val WATERMARK_ASSET = "image_ESqkKR.png"

    fun capabilities(tier: LicenseTier): TierCapabilities = when (tier) {
        LicenseTier.LITE_FREE -> TierCapabilities(
            exportResolution = "720p", watermarked = true, renderLanes = 1, clipsPerBatch = 3,
            voiceCloneSlots = 1, voiceSampleRateHz = 24_000, voiceLanguages = 1, avatarFidelity = "720p bust",
            featureFilmMinutes = null, vividLandscapes = false, gameplanProcurement = false,
            apiProcurement = false, audioMuteAllowed = false, priorityClearinghouse = false,
        )
        LicenseTier.CREATOR_SUPREME_500 -> TierCapabilities(
            exportResolution = "4K + 9:16 face-track", watermarked = false, renderLanes = 4, clipsPerBatch = 8,
            voiceCloneSlots = 8, voiceSampleRateHz = 44_100, voiceLanguages = 5, avatarFidelity = "4K twin",
            featureFilmMinutes = 90, vividLandscapes = true, gameplanProcurement = true,
            apiProcurement = true, audioMuteAllowed = true, priorityClearinghouse = false,
        )
        LicenseTier.ENTERPRISE_2500 -> TierCapabilities(
            exportResolution = "8K anamorphic RAW + fleet 9:16", watermarked = false, renderLanes = 16, clipsPerBatch = 16,
            voiceCloneSlots = null, voiceSampleRateHz = 48_000, voiceLanguages = 32, avatarFidelity = "8K photoreal ensemble",
            featureFilmMinutes = 120, vividLandscapes = true, gameplanProcurement = true,
            apiProcurement = true, audioMuteAllowed = true, priorityClearinghouse = true,
        )
    }
}
