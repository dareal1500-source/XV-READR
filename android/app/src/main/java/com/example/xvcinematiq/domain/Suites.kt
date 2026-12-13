package com.example.xvcinematiq.domain

/**
 * XV Video Suite: one big button per workflow so a creator picks what they want to make in one tap.
 * Every workflow carries a success goal, so each run starts with a measurable target.
 */
enum class VideoWorkflow(
    val label: String,
    val tagline: String,
    val successGoal: String,
    val steps: List<String>,
    val paidOnly: Boolean = false,
) {
    SHORT_FORM(
        "Short Form", "9:16 clip for TikTok, Reels and Shorts",
        "Hook in the first second, 70%+ watch-through, one clear call to action",
        listOf("Pick one topic", "Write a 1-second hook", "Script 15-45 seconds", "Render 9:16 with captions", "Add the call to action"),
    ),
    LONG_FORM(
        "Long Form", "16:9 video for YouTube, 8-18 minutes",
        "Re-hook every 60 seconds, end screen pointing to your next video",
        listOf("Title + thumbnail idea first", "Outline with chapters", "Script with a re-hook each minute", "Render 16:9", "End screen + pinned comment"),
    ),
    MUSIC_VIDEO(
        "Music Video", "Your track with visuals cut to the beat",
        "Beat-synced cuts, artist and song credited, streaming links in the caption",
        listOf("Upload or pick your track", "Choose the visual style", "Cut to the beat", "Add lyrics or captions", "Link streaming + merch"),
    ),
    USE_THIS_SOUND(
        "Use This Sound", "Make a video on a trending or owned sound",
        "Join the trend within 72 hours, credit the sound, add your own twist",
        listOf("Pick the sound", "Watch the top 3 videos on it", "Plan your twist", "Shoot or render 9:16", "Post while the sound is rising"),
    ),
    MAKE_A_SERIES(
        "Make a Series", "Episodes that bring viewers back",
        "Open loop at the end of every episode, part numbers, one playlist",
        listOf("Series name + premise", "Plan 5 episodes", "End each with a cliffhanger", "Number the parts", "Post on a fixed schedule"),
    ),
    MAKE_A_MOVIE(
        "Make a Movie", "Feature film, 90-120 minutes",
        "Trailer first, premiere date set, sponsor and merch slots planned",
        listOf("Logline + characters", "Act outline", "Full script", "Render scenes", "Trailer, premiere and distribution plan"),
        paidOnly = true,
    ),
    AI_EDIT_POST_PRO(
        "AI Edit & Post Pro", "Upload footage; it gets cut, captioned and posted",
        "Best moments only, captions on, posted at your best hours on every platform",
        listOf("Upload long video", "AI picks the best moments", "Review the clips", "Captions + credit", "Schedule to every platform"),
    ),
    ;

    fun availableFor(tier: LicenseTier) = !paidOnly || tier.isPaid
}

// ---------------- XV Monetize Max ----------------

enum class Horizon(val label: String) { NOW("Now"), SHORT_TERM("Next 30 days"), LONG_TERM("6-12 months") }

data class MonetizeAction(val horizon: Horizon, val text: String)

/** What the creator tells Monetize Max about the piece before it can be deployed. */
data class MonetizeInput(
    val workflow: VideoWorkflow,
    val title: String,
    val hasHook: Boolean,
    val hasCallToAction: Boolean,
    val hasProductLink: Boolean,
    val hasMerchTieIn: Boolean,
    val madeWithAi: Boolean,
    val aiDisclosed: Boolean,
    val usesOthersFootage: Boolean,
    val creditsSource: Boolean,
    val platforms: Set<Platform>,
)

data class MonetizeReport(
    val score: Int,
    val blockers: List<String>,
    val revenue: List<MonetizeAction>,
    val partnerships: List<MonetizeAction>,
) {
    val readyToDeploy: Boolean get() = blockers.isEmpty()
}

/**
 * XV Monetize Max: the last step before any content is deployed. It checks the piece is
 * ready to earn and lays out revenue and partnership moves for now, the next 30 days and the long term.
 * It suggests honest moves only; it never promises income.
 */
object MonetizeMax {
    fun review(i: MonetizeInput): MonetizeReport {
        val blockers = buildList {
            if (i.title.isBlank()) add("Give it a title.")
            if (i.platforms.isEmpty()) add("Pick at least one platform.")
            if (!i.hasCallToAction) add("Add a call to action (follow, shop, comment).")
            if (i.madeWithAi && !i.aiDisclosed) add("Turn on the 'Made with AI' label; the platforms require it.")
            if (i.usesOthersFootage && !i.creditsSource) add("Credit the original creator in the caption.")
        }
        var score = 0
        if (i.hasHook) score += 25
        if (i.hasCallToAction) score += 20
        if (i.hasProductLink) score += 20
        if (i.hasMerchTieIn) score += 15
        score += minOf(i.platforms.size, 4) * 5
        if (blockers.isNotEmpty()) score = minOf(score, 59)

        val revenue = buildList {
            if (!i.hasHook) add(MonetizeAction(Horizon.NOW, "Rewrite the first second as a hook; it decides reach and every dollar after it."))
            if (!i.hasProductLink) add(MonetizeAction(Horizon.NOW, "Tag a matching product from your store (Shopify / TikTok Shop) in the caption."))
            add(MonetizeAction(Horizon.NOW, "Post at your best hour and pin a comment with the link and a question to start replies."))
            if (!i.hasMerchTieIn) add(MonetizeAction(Horizon.SHORT_TERM, "Turn the best line into a merch drop in Treasury."))
            addAll(workflowRevenue(i.workflow))
            add(MonetizeAction(Horizon.LONG_TERM, "Keep the raw files: re-cut the winners into new clips, compilations and ads."))
        }
        val partnerships = buildList {
            addAll(workflowPartners(i.workflow))
            if (i.usesOthersFootage) add(MonetizeAction(Horizon.SHORT_TERM, "Check if the original creator runs a paid clipping program and join it."))
            add(MonetizeAction(Horizon.LONG_TERM, "Once a format wins 3 times, pitch it to a brand as a sponsored series."))
        }
        return MonetizeReport(score.coerceIn(0, 100), blockers, revenue, partnerships)
    }

    private fun workflowRevenue(w: VideoWorkflow) = when (w) {
        VideoWorkflow.SHORT_FORM -> listOf(
            MonetizeAction(Horizon.SHORT_TERM, "Enter it in creator reward programs (TikTok Creator Rewards needs 1 min+; YouTube Shorts revenue share)."),
        )
        VideoWorkflow.LONG_FORM -> listOf(
            MonetizeAction(Horizon.NOW, "Place mid-roll ad breaks at natural pauses (8+ minutes)."),
            MonetizeAction(Horizon.SHORT_TERM, "Cut 3-5 Shorts from it that point back to the full video."),
        )
        VideoWorkflow.MUSIC_VIDEO -> listOf(
            MonetizeAction(Horizon.NOW, "Link Spotify / Apple Music and register the song with your PRO for royalties."),
            MonetizeAction(Horizon.LONG_TERM, "Pitch the track for sync licensing (TV, ads, games)."),
        )
        VideoWorkflow.USE_THIS_SOUND -> listOf(
            MonetizeAction(Horizon.NOW, "Post fast while the sound is rising, then pin a product or merch comment."),
        )
        VideoWorkflow.MAKE_A_SERIES -> listOf(
            MonetizeAction(Horizon.SHORT_TERM, "Put episodes in one playlist; offer early episodes to members or subscribers."),
            MonetizeAction(Horizon.LONG_TERM, "Bundle the season as a paid download or streaming pitch."),
        )
        VideoWorkflow.MAKE_A_MOVIE -> listOf(
            MonetizeAction(Horizon.NOW, "Release the trailer first and collect premiere sign-ups."),
            MonetizeAction(Horizon.SHORT_TERM, "Sell sponsor slots and product placement before release."),
            MonetizeAction(Horizon.LONG_TERM, "Submit to festivals and pitch streaming / VOD distributors."),
        )
        VideoWorkflow.AI_EDIT_POST_PRO -> listOf(
            MonetizeAction(Horizon.NOW, "Post the top clips first; queue the rest so every platform gets a steady flow."),
        )
    }

    private fun workflowPartners(w: VideoWorkflow) = when (w) {
        VideoWorkflow.MUSIC_VIDEO -> listOf(MonetizeAction(Horizon.SHORT_TERM, "Feature another artist or dancer and cross-post."))
        VideoWorkflow.USE_THIS_SOUND -> listOf(MonetizeAction(Horizon.NOW, "Duet or stitch the sound's creator to ride their audience."))
        VideoWorkflow.MAKE_A_MOVIE, VideoWorkflow.MAKE_A_SERIES ->
            listOf(MonetizeAction(Horizon.SHORT_TERM, "Bring in a co-producer or brand partner; log it in Collabs."))
        else -> listOf(MonetizeAction(Horizon.SHORT_TERM, "Collab with a creator in your niche and split the audience."))
    }
}

// ---------------- XV Dropship Suite ----------------

data class DropshipLesson(val title: String, val body: String, val inApp: String)

/** Short instructor video + lessons explaining dropshipping, tied to what the app already does. */
object DropshipAcademy {
    /** ElevenLabs library voice "Frankie - Friendly Instructor" (American female, educational). */
    const val INSTRUCTOR_VOICE_ID = "7li2FesTkwg1glJviKzT"
    const val INSTRUCTOR_VOICE_NAME = "Frankie - Friendly Instructor"
    /** Set to a free HeyGen public female presenter avatar id before rendering; empty = not rendered yet. */
    const val INSTRUCTOR_AVATAR_ID = ""
    /** Hosted instructor video; empty until rendered. The screen shows the script until then. */
    const val INSTRUCTOR_VIDEO_URL = ""

    val SCRIPT = """
        Hey, welcome to the XV Dropship Suite. Let's keep it simple.
        Dropshipping means you sell products online without buying stock first.
        A customer orders from your store, your supplier ships it straight to them, and you keep the difference.
        No warehouse. No boxes in your living room.
        Done right, it can be a profitable business, because your main costs are the product, shipping and marketing, and you only buy after you sell.
        Doing it right means three things.
        One: pick products people already want, and price them for a real margin.
        Two: use suppliers with fast, tracked shipping, so customers come back.
        Three: drive traffic with content, because attention is what sells.
        That's where this app comes in. Make the video in the Video Suite, tag the product, and Monetize Max checks it's ready to earn before it posts.
        Results vary and nothing is guaranteed, but with real effort and smart choices, this model works. Let's build.
    """.trimIndent()

    val LESSONS = listOf(
        DropshipLesson("What dropshipping is", "You list products; the supplier stores and ships them when an order comes in. You never hold inventory.", "Your store is connected to the supplier, so orders flow automatically."),
        DropshipLesson("Where the profit comes from", "Profit = your price minus product cost, shipping, fees and ads. Aim for at least 2.5x product cost.", "Treasury tracks revenue and costs per drop."),
        DropshipLesson("Picking winning products", "Choose items people already search for and share: problem-solvers, trends, gifts.", "Gameplan shows what's trending so you can match products to it."),
        DropshipLesson("Shipping and trust", "Use tracked shipping and honest delivery times. Happy customers buy again.", "Every order gets tracking automatically."),
        DropshipLesson("Content sells the product", "Short videos showing the product in use drive most sales.", "Make it in the Video Suite; Monetize Max adds the product link before it posts."),
        DropshipLesson("Avoid the traps", "No brand knockoffs, no fake reviews, no fake 'limited time' timers, no medical claims.", "Monetize Max flags missing disclosures before anything goes live."),
    )
}
