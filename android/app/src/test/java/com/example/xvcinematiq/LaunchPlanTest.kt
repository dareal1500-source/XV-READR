package com.example.xvcinematiq

import com.example.xvcinematiq.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class LaunchPlanTest {
    private fun at(s: String) = Instant.parse(s)

    @Test fun phasesFollowTheDec31Plan() {
        assertEquals(LaunchPhase.STEALTH_TESTING, LaunchPlan.phase(at("2026-12-20T12:00:00Z")))
        assertEquals(LaunchPhase.VIP_WAITLIST, LaunchPlan.phase(at("2026-12-21T06:00:00Z")))
        assertEquals(LaunchPhase.VIP_WAITLIST, LaunchPlan.phase(at("2026-12-29T23:00:00Z")))
        assertEquals(LaunchPhase.WARNING_24H, LaunchPlan.phase(at("2026-12-30T12:00:00Z")))
        assertEquals(LaunchPhase.GO_LIVE_DAY, LaunchPlan.phase(at("2026-12-31T20:00:00Z")))
        assertEquals(LaunchPhase.LIVE, LaunchPlan.phase(at("2027-01-01T01:00:00Z")))
    }

    @Test fun countdownToSevenPmCentral() {
        val c = LaunchPlan.countdown(at("2026-12-30T00:30:00Z"))
        assertEquals(Countdown(2, 0, 30, false), c)
        assertTrue(LaunchPlan.countdown(at("2027-01-02T00:00:00Z")).over)
    }

    @Test fun checklistTogglesAndKeepsOrder() {
        assertEquals(8, LaunchPlan.CHECKLIST.size)
        var csv = LaunchPlan.toggle("", "credits")
        csv = LaunchPlan.toggle(csv, "play_account")
        assertEquals("play_account,credits", csv)
        assertEquals(setOf("credits"), LaunchPlan.doneSet(LaunchPlan.toggle(csv, "play_account")))
    }

    @Test fun messagesCarryTheRightLink() {
        assertTrue(LaunchPlan.inviteReply("").contains(LaunchPlan.DEFAULT_WAITLIST_URL))
        assertTrue(LaunchPlan.goLive("https://play.google.com/store/apps/details?id=com.xvindustries.cinematiq", "").contains("details?id=com.xvindustries.cinematiq"))
        assertTrue(LaunchPlan.goLive("", "").contains("Add the Play Store link"))
        assertTrue(LaunchPlan.warning24h("https://x.example/vip").contains("https://x.example/vip"))
    }
}
