package com.example.xvcinematiq.domain

import java.security.MessageDigest

enum class ScriptFormat(val label: String, val paidOnly: Boolean) {
    LONGFORM_16_9("16:9 Longform (15-18 min)", false),
    SHORTFORM_9_16("9:16 Shortform", false),
    MUSIC_VIDEO("Music Video (3-5 min)", false),
    DUAL_MASTER("Dual Master", false),
    FEATURE_FILM("Feature Film (90-120 min)", true),
}

val VIVID_LANDSCAPES = listOf(
    "Gilded Metropolis at Dusk", "Royal Blue Coastline", "Neon Desert Highway",
    "Velvet Jazz Lounge 1972", "Crowned Elephant Sanctuary", "Midnight Penthouse Skyline",
)

val CAMERA_MOVES = listOf("Low-Angle 35mm Tracking", "Vertigo Dolly Zoom", "Anamorphic Crane Sweep", "360 Orbit")

/** Algorithm Dominance Optimizer inputs, each 0..100. */
data class DominanceInputs(val hook0to3s: Int, val reHook15s: Int, val cliffhanger: Int, val seoKeywords: Int)

object DominanceOptimizer {
    /** Weighted score out of 99. The 0-3s hook matters most. */
    fun score(i: DominanceInputs): Int {
        listOf(i.hook0to3s, i.reHook15s, i.cliffhanger, i.seoKeywords).forEach { require(it in 0..100) }
        val weighted = i.hook0to3s * 40 + i.reHook15s * 25 + i.cliffhanger * 20 + i.seoKeywords * 15
        return (weighted * 99 / 10_000)
    }

    /** Predicted % of viewers still watching at each tenth of the video (11 points, 0%..100% of runtime). */
    fun retentionCurve(i: DominanceInputs): List<Int> = List(11) { step ->
        val base = 100.0 - step * (9.0 - i.hook0to3s / 20.0)
        val reHook = if (step >= 2) i.reHook15s / 10.0 else 0.0
        val end = if (step == 10) i.cliffhanger / 8.0 else 0.0
        (base + reHook + end).coerceIn(0.0, 100.0).toInt()
    }

    fun seoMetadata(title: String, keywords: List<String>): Map<String, String> = mapOf(
        "title" to title.take(70),
        "description" to "$title | ${keywords.joinToString(" • ")} | Made with XV Cinematiq".take(300),
        "hashtags" to keywords.joinToString(" ") { "#" + it.replace(Regex("[^A-Za-z0-9]"), "") },
    )
}

object Studio {
    fun allowedFormats(tier: LicenseTier) = ScriptFormat.values().filter { !it.paidOnly || tier.isPaid }

    fun featureFilmMinutes(tier: LicenseTier): Int? = Tiers.capabilities(tier).featureFilmMinutes

    /** Compiles a simple Fountain-format script skeleton for the chosen format. */
    fun compileFountain(title: String, logline: String, format: ScriptFormat, tier: LicenseTier, landscape: String?): String {
        require(format in allowedFormats(tier)) { "${format.label} needs a paid tier" }
        if (format == ScriptFormat.MUSIC_VIDEO) return compileMusicVideo(title, logline)
        val scenes = when (format) {
            ScriptFormat.MUSIC_VIDEO -> MUSIC_VIDEO_SECTIONS.size
            ScriptFormat.SHORTFORM_9_16 -> 3
            ScriptFormat.LONGFORM_16_9 -> 8
            ScriptFormat.DUAL_MASTER -> 8
            ScriptFormat.FEATURE_FILM -> 40
        }
        val place = if (format == ScriptFormat.FEATURE_FILM && landscape != null) landscape.uppercase() else "XV STUDIO"
        return buildString {
            appendLine("Title: $title")
            appendLine("Credit: Written with XV Cinematiq")
            appendLine("Format: ${format.label}")
            appendLine()
            appendLine("FADE IN:")
            appendLine()
            for (s in 1..scenes) {
                appendLine("INT. $place - SCENE $s")
                appendLine()
                appendLine(if (s == 1) "HOOK (0-3s): $logline" else if (s == scenes) "CLIFFHANGER." else "Beat $s.")
                appendLine()
            }
            appendLine("FADE OUT.")
        }
    }

    /** Song sections a music video is cut to, in order. */
    val MUSIC_VIDEO_SECTIONS = listOf("INTRO", "VERSE 1", "HOOK / CHORUS", "VERSE 2", "HOOK / CHORUS", "BRIDGE", "FINAL CHORUS", "OUTRO")

    /** Beat-synced music video treatment: one scene per song section, artist and song credited. */
    fun compileMusicVideo(title: String, logline: String): String = buildString {
        appendLine("Title: $title")
        appendLine("Credit: Written with XV Cinematiq")
        appendLine("Format: ${ScriptFormat.MUSIC_VIDEO.label}")
        appendLine("Notes: Cut every shot on the beat. Credit the artist and song on screen and in the caption.")
        appendLine()
        appendLine("FADE IN:")
        appendLine()
        MUSIC_VIDEO_SECTIONS.forEachIndexed { i, section ->
            appendLine("INT. XV STUDIO - $section")
            appendLine()
            appendLine(
                when {
                    i == 0 -> "HOOK (0-3s): $logline"
                    section.contains("CHORUS") -> "Performance shot, cuts on every beat, lyric captions on screen."
                    section == "BRIDGE" -> "Change of look: new location or lighting, slower cuts."
                    section == "OUTRO" -> "Artist and song credit, streaming links."
                    else -> "Story shots that match the lyrics."
                },
            )
            appendLine()
        }
        appendLine("FADE OUT.")
    }
}

data class MinedClip(val index: Int, val startSec: Int, val endSec: Int, val captionStyle: String, val hook: String)

object HyperClipper {
    val CAPTION_STYLES = listOf("Bold Gold Pop", "Royal Subtitle", "Karaoke Bounce", "Minimal White")

    /** Mines up to the tier's clip count from a script, one clip per strongest beat, 15-45s each. */
    fun mine(script: String, tier: LicenseTier, runtimeSec: Int): List<MinedClip> {
        val count = Tiers.capabilities(tier).clipsPerBatch
        val beats = script.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("INT.") && !it.contains(":") }
            .ifEmpty { listOf("Highlight") }
        val step = (runtimeSec / count).coerceAtLeast(15)
        return List(count) { i ->
            val start = (i * step).coerceAtMost((runtimeSec - 15).coerceAtLeast(0))
            MinedClip(i + 1, start, (start + minOf(45, step)).coerceAtMost(runtimeSec.coerceAtLeast(15)),
                CAPTION_STYLES[i % CAPTION_STYLES.size], beats[i % beats.size].take(60))
        }
    }
}

data class CloneSpec(val sampleRateHz: Int, val languages: Int, val avatarFidelity: String, val slots: Int?)

object PureGoldCloning {
    fun spec(tier: LicenseTier): CloneSpec = Tiers.capabilities(tier).let {
        CloneSpec(it.voiceSampleRateHz, it.voiceLanguages, it.avatarFidelity, it.voiceCloneSlots)
    }

    /** Cloning is only allowed for the customer's own voice/face, with recorded consent. */
    fun canMint(existingClones: Int, tier: LicenseTier, ownLikenessConfirmed: Boolean): Boolean {
        val slots = spec(tier).slots
        return ownLikenessConfirmed && (slots == null || existingClones < slots)
    }
}

object RightsStamp {
    /** Deterministic stamp id + JSON embedded in exports and the certificate. */
    fun stamp(projectId: String, title: String, tier: LicenseTier, creatorEmail: String, issuedAtIso: String): Pair<String, String> {
        val split = Royalties.ownershipSplit(tier)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$projectId|$title|${tier.name}|$creatorEmail|$issuedAtIso".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val id = "XV-STAMP-" + digest.take(16).uppercase()
        val json = """{"stamp":"$id","project":"${projectId.esc()}","title":"${title.esc()}","tier":"${tier.name}",""" +
            """"creator_percent":${split.creatorPercent},"owner_percent":${split.ownerPercent},""" +
            """"application_percent":${split.applicationPercent},"issued_at":"$issuedAtIso","sha256":"$digest"}"""
        return id to json
    }

    private fun String.esc() = replace("\\", "\\\\").replace("\"", "\\\"")
}
