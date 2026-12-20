package com.example.xvcinematiq.domain

import java.time.Duration
import java.time.Instant

/** The owner's Dec 31 launch plan: phases, countdown, checklist, promo schedule and ready-to-send messages. */
enum class LaunchPhase(val badge: String) {
    STEALTH_TESTING("STEALTH TESTING"),
    VIP_WAITLIST("DEC 21-29 • VIP WAITLIST"),
    WARNING_24H("DEC 30 • 24-HOUR WARNING"),
    GO_LIVE_DAY("DEC 31 • GO-LIVE DAY"),
    LIVE("LIVE"),
}

data class ChecklistItem(val id: String, val title: String, val howTo: String)
data class PromoSlot(val whenCt: String, val what: String, val status: String)
data class Countdown(val days: Long, val hours: Long, val minutes: Long, val over: Boolean)

object LaunchPlan {
    /** Public drop: Dec 31, 2026, 7 PM US Central (CST, UTC-6). */
    val DROP: Instant = Instant.parse("2027-01-01T01:00:00Z")
    private val VIP_START: Instant = Instant.parse("2026-12-21T06:00:00Z")
    private val WARNING_START: Instant = Instant.parse("2026-12-30T06:00:00Z")
    private val GO_LIVE_START: Instant = Instant.parse("2026-12-31T06:00:00Z")

    const val DEFAULT_WAITLIST_URL = "https://xvdrippstation15.myshopify.com/pages/cinematiq-vip"
    const val SHOPIFY_WAITLIST_ADMIN = "https://admin.shopify.com/store/knpmpj-a5/customers?query=tag%3Acinematiq-vip"
    const val PLAY_CONSOLE = "https://play.google.com/console"

    fun phase(now: Instant): LaunchPhase = when {
        !now.isBefore(DROP) -> LaunchPhase.LIVE
        !now.isBefore(GO_LIVE_START) -> LaunchPhase.GO_LIVE_DAY
        !now.isBefore(WARNING_START) -> LaunchPhase.WARNING_24H
        !now.isBefore(VIP_START) -> LaunchPhase.VIP_WAITLIST
        else -> LaunchPhase.STEALTH_TESTING
    }

    fun countdown(now: Instant): Countdown {
        val d = Duration.between(now, DROP)
        if (d.isNegative || d.isZero) return Countdown(0, 0, 0, over = true)
        return Countdown(d.toDays(), d.toHours() % 24, d.toMinutes() % 60, over = false)
    }

    val CHECKLIST = listOf(
        ChecklistItem("play_account", "Google Play business account", "Play Console with XV Industries LLC (needs a D-U-N-S number). Business accounts skip the 14-day, 12-tester rule."),
        ChecklistItem("upload_key", "Upload key + signed bundle", "Android Studio > Build > Generate Signed Bundle. Keep the key safe; Claude signs nothing without it."),
        ChecklistItem("closed_testing", "Closed testing track", "Play Console > Testing > Closed testing. Add tester emails or a Google Group. No public link."),
        ChecklistItem("managed_publishing", "Managed publishing ON", "Publishing overview > Managed publishing, so Google approves early and nothing goes live until you press Publish."),
        ChecklistItem("data_safety", "Data Safety + listing", "Paste the answers in docs/PLAY_DATA_SAFETY.md. Privacy URL: the XV Cinematiq API /privacy page."),
        ChecklistItem("credits", "Anthropic credits for Lil XV", "console.anthropic.com > Settings > Billing. About \$25 to start, plus a spend limit."),
        ChecklistItem("bio_links", "Waitlist link in every bio", "Put the VIP waitlist link in your TikTok, Instagram, YouTube and X bios now; swap to the Play link on Dec 31."),
        ChecklistItem("teasers", "Teaser recordings (Dec 22-28)", "3-5 phone screen recordings of the app making something, 15 seconds each, customer screens only."),
    )

    val PROMO = listOf(
        PromoSlot("Dec 20-30 • 12:00 PM", "Instagram Story countdown (daily, approved promos)", "Scheduled"),
        PromoSlot("Dec 21 • 12:30 PM", "\"10 days out, comment INVITE\" teaser: IG Reel + TikTok", "Scheduled"),
        PromoSlot("Dec 22-28", "Behind-the-curtain teasers from your screen recordings", "Needs recordings"),
        PromoSlot("Dec 30 • 11:00 AM", "24-hour warning email to the waitlist (draft for your OK)", "Reminder set"),
        PromoSlot("Dec 31 • 4:00 PM", "Go-live checklist from Claude", "Reminder set"),
        PromoSlot("Dec 31 • 7:00 PM", "Press Publish in Play Console + official launch video everywhere", "You + Claude"),
    )

    fun inviteReply(waitlistUrl: String) =
        "You're in! Grab your VIP spot for XV Cinematiq before the public drop on Dec 31: ${waitlistUrl.ifBlank { DEFAULT_WAITLIST_URL }}"

    fun warning24h(waitlistUrl: String) =
        "24 hours left. XV Cinematiq drops tomorrow, Dec 31 at 7 PM CT. Be ready to download, rate and share. VIP list: ${waitlistUrl.ifBlank { DEFAULT_WAITLIST_URL }}"

    fun goLive(playUrl: String, waitlistUrl: String) =
        if (playUrl.isNotBlank()) "XV Cinematiq is LIVE. Download it now and meet Lil XV: $playUrl"
        else "XV Cinematiq is LIVE tonight. Add the Play Store link here before posting. VIP list: ${waitlistUrl.ifBlank { DEFAULT_WAITLIST_URL }}"

    fun doneSet(csv: String): Set<String> = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    fun toggle(csv: String, id: String): String {
        val s = doneSet(csv).toMutableSet()
        if (!s.add(id)) s.remove(id)
        return CHECKLIST.map { it.id }.filter { it in s }.joinToString(",")
    }
}
