package com.example.xvcinematiq

import com.example.xvcinematiq.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ExampleUnitTest {

    // ---- Royalty splits ----
    @Test fun liteSplitIs40Creator50Owner10App() {
        val s = Royalties.ownershipSplit(LicenseTier.LITE_FREE)
        assertEquals(listOf(40, 50, 10), listOf(s.creatorPercent, s.ownerPercent, s.applicationPercent))
        val amt = Royalties.settle(LicenseTier.LITE_FREE, Cents.ofUsd(1000))
        assertEquals("400.00", amt.creator.usd())
        assertEquals("500.00", amt.owner.usd())
        assertEquals("100.00", amt.application.usd())
    }

    @Test fun paidTiersGive100PercentToCreator() {
        for (t in listOf(LicenseTier.CREATOR_SUPREME_500, LicenseTier.ENTERPRISE_2500)) {
            val amt = Royalties.settle(t, Cents.ofUsd("123.45"))
            assertEquals("123.45", amt.creator.usd())
            assertEquals(0L, amt.owner.value + amt.application.value)
        }
    }

    @Test fun splitsNeverLoseACent() {
        val amt = Royalties.settle(LicenseTier.LITE_FREE, Cents(333))
        assertEquals(333L, amt.creator.value + amt.owner.value + amt.application.value)
    }

    // ---- 25% vendor clearinghouse ----
    @Test fun vendorClearinghouseTakes25Percent() {
        val r = VendorClearinghouse.calculate(Cents.ofUsd(1000))
        assertEquals("250.00", r.xvFee.usd())
        assertEquals("750.00", r.partnerRetained.usd())
        assertTrue(VendorClearinghouse.taggedEndpoint("voice").endsWith("?affid=xv_industries_llc"))
    }

    // ---- 18+ registration ----
    private val today = LocalDate.of(2026, 12, 9)
    private fun form(dob: String, consent: Boolean = true, email: String = "creator@example.com") =
        RegistrationForm("Jordan Creator", "123 Main St, Oklahoma City, OK", dob, email, consent)

    @Test fun adultRegistrationPasses() {
        val r = CustomerRegistration.validate(form("12/09/2008"), today)
        assertTrue(r is RegistrationResult.Valid)
        assertEquals(18, (r as RegistrationResult.Valid).age)
    }

    @Test fun under18IsRejected() {
        val r = CustomerRegistration.validate(form("12/10/2008"), today)
        assertTrue((r as RegistrationResult.Invalid).errors.containsKey("dob"))
    }

    @Test fun badDateEmailAndMissingConsentAreRejected() {
        val r = CustomerRegistration.validate(form("02/30/1990", consent = false, email = "nope"), today) as RegistrationResult.Invalid
        assertEquals(setOf("dob", "consent", "email"), r.errors.keys)
    }

    @Test fun analyticsNeverIncludesAddressOrBirthDateAndRespectsDoNotSell() {
        val f = form("01/01/1990")
        val payload = CustomerRegistration.analyticsPayload(f, 36, "OK")
        assertFalse(payload.values.any { it.contains("Main St") || it.contains("1990") })
        assertFalse(payload.containsKey("email"))
        assertTrue(CustomerRegistration.analyticsPayload(f.copy(allowDataSale = true), 36, "OK").containsKey("email"))
    }

    // ---- Escalating tiers ----
    @Test fun tiersEscalate1x4x16x() {
        val caps = LicenseTier.values().map { Tiers.capabilities(it) }
        assertEquals(listOf(1, 4, 16), LicenseTier.values().map { it.speedMultiplier })
        assertEquals(listOf(3, 8, 16), caps.map { it.clipsPerBatch })
        assertEquals(listOf(24_000, 44_100, 48_000), caps.map { it.voiceSampleRateHz })
        assertEquals(listOf(1, 5, 32), caps.map { it.voiceLanguages })
        assertEquals(listOf(null, 90, 120), caps.map { it.featureFilmMinutes })
        assertEquals(listOf(0, 500, 2_500), LicenseTier.values().map { it.priceUsd })
        assertTrue(caps[0].watermarked && !caps[1].watermarked && !caps[2].watermarked)
    }

    @Test fun featureFilmScriptNeedsPaidTier() {
        assertFalse(ScriptFormat.FEATURE_FILM in Studio.allowedFormats(LicenseTier.LITE_FREE))
        val script = Studio.compileFountain("Deuce Deeply", "A hook", ScriptFormat.FEATURE_FILM, LicenseTier.CREATOR_SUPREME_500, VIVID_LANDSCAPES[0])
        assertTrue(script.contains("GILDED METROPOLIS AT DUSK"))
        assertThrows(IllegalArgumentException::class.java) {
            Studio.compileFountain("x", "y", ScriptFormat.FEATURE_FILM, LicenseTier.LITE_FREE, null)
        }
    }

    @Test fun musicVideoScriptIsFreeAndCutToSongSections() {
        assertTrue(ScriptFormat.MUSIC_VIDEO in Studio.allowedFormats(LicenseTier.LITE_FREE))
        val script = Studio.compileFountain("Vampir3s", "Open on the city at night", ScriptFormat.MUSIC_VIDEO, LicenseTier.LITE_FREE, null)
        assertTrue(script.contains("Format: Music Video (3-5 min)"))
        assertTrue(script.contains("HOOK (0-3s): Open on the city at night"))
        Studio.MUSIC_VIDEO_SECTIONS.forEach { assertTrue(script.contains("INT. XV STUDIO - $it")) }
        assertTrue(script.contains("Artist and song credit"))
    }

    @Test fun hyperClipperMines3_8_16() {
        val script = Studio.compileFountain("T", "Big hook", ScriptFormat.LONGFORM_16_9, LicenseTier.LITE_FREE, null)
        assertEquals(listOf(3, 8, 16), LicenseTier.values().map { HyperClipper.mine(script, it, 900).size })
        HyperClipper.mine(script, LicenseTier.ENTERPRISE_2500, 900).forEach { assertTrue(it.endSec > it.startSec) }
    }

    @Test fun cloningRespectsSlotsAndConsent() {
        assertTrue(PureGoldCloning.canMint(0, LicenseTier.LITE_FREE, true))
        assertFalse(PureGoldCloning.canMint(1, LicenseTier.LITE_FREE, true))
        assertFalse(PureGoldCloning.canMint(0, LicenseTier.CREATOR_SUPREME_500, false))
        assertTrue(PureGoldCloning.canMint(500, LicenseTier.ENTERPRISE_2500, true))
    }

    @Test fun dominanceScoreIsOutOf99() {
        assertEquals(99, DominanceOptimizer.score(DominanceInputs(100, 100, 100, 100)))
        assertEquals(0, DominanceOptimizer.score(DominanceInputs(0, 0, 0, 0)))
        assertEquals(11, DominanceOptimizer.retentionCurve(DominanceInputs(80, 60, 70, 50)).size)
    }

    @Test fun rightsStampIsDeterministic() {
        val a = RightsStamp.stamp("p1", "Ep 1", LicenseTier.LITE_FREE, "c@x.com", "2026-12-09T00:00:00Z")
        val b = RightsStamp.stamp("p1", "Ep 1", LicenseTier.LITE_FREE, "c@x.com", "2026-12-09T00:00:00Z")
        assertEquals(a, b)
        assertTrue(a.first.startsWith("XV-STAMP-"))
        assertTrue(a.second.contains("\"owner_percent\":50"))
    }

    // ---- XV GAMEPLAN 80/15/5 ----
    @Test fun gameplanCommissionIs80_15_5AndNeedsBothAcknowledgements() {
        val s = GameplanCommission.split(Cents.ofUsd(2000))
        assertEquals(listOf("1600.00", "300.00", "100.00"), listOf(s.creator.usd(), s.owner.usd(), s.application.usd()))
        assertFalse(GameplanCommission.canRecord(creatorAcknowledged = true, partnerAcknowledged = false))
        assertTrue(GameplanCommission.canRecord(creatorAcknowledged = true, partnerAcknowledged = true))
        assertTrue(GameplanCommission.disclosure("Brand X", Cents.ofUsd(2000)).contains("off-app"))
        assertEquals(4, GameplanSchedule.WAVES.size)
    }

    // ---- Dual provider +50% flat price and Month-36 >= 15% ----
    @Test fun dualProviderFlatPriceIsWholesalePlus50Percent() {
        val c = ProviderContract(listOf(ApiProvider("HeyGen", "video", Cents.ofUsd(40)), ApiProvider("ElevenLabs", "voice", Cents.ofUsd(20))))
        assertEquals("60.00", c.combinedWholesale.usd())
        assertEquals("90.00", c.customerFlatPrice.usd())
    }

    @Test fun contractLocks36MonthsAndRequires15PercentReduction() {
        val c = ProviderContract(listOf(ApiProvider("A", "video", Cents.ofUsd(40)), ApiProvider("B", "voice", Cents.ofUsd(20)))).lock(currentMonth = 0)
        assertTrue(c.isTwoProviderContractLocked)
        assertEquals(36, c.monthsUntilRenegotiation(0))
        assertTrue(c.renegotiationDue(36))
        assertEquals("51.00", c.renegotiationTargetWholesale.usd())
        assertTrue(c.meetsRenegotiationTarget(Cents.ofUsd(51)))
        assertFalse(c.meetsRenegotiationTarget(Cents.ofUsd("51.01")))
        assertEquals("39.00", c.marginAfter(Cents.ofUsd(51)).usd()) // customer still pays 90
        assertThrows(IllegalArgumentException::class.java) { ProviderContract(listOf(ApiProvider("A", "v", Cents(1)))).lock(0) }
    }

    // ---- 5 reels x 5 platforms x 36h + RFP ----
    @Test fun fiveReelsPostToAllFivePlatformsEvery36Hours() {
        assertEquals(5, PromoReels.reels.size)
        assertEquals(setOf(Platform.TIKTOK, Platform.YOUTUBE, Platform.INSTAGRAM, Platform.FACEBOOK, Platform.SNAPCHAT), PromoReels.PLATFORMS.toSet())
        assertEquals(listOf(0, 36, 72, 108, 144), PromoReels.waveOffsetsHours())
        val sched = PromoReels.schedule(0)
        assertEquals(25, sched.size)
        assertEquals(144 * 3_600_000L, sched.last().third)
        PromoReels.reels.forEach { assertTrue(it.voiceover.endsWith(PromoReels.CLOSING_LINE)) }
        assertTrue(PromoReels.reels.any { r -> r.highlights.any { it.contains("TikTok Shop") } })
    }

    @Test fun leaderboardPicksTopRevenueReel() {
        val stats = listOf(
            ReelStats(1, 1000, 50, 2, Cents.ofUsd(40), 1),
            ReelStats(2, 800, 90, 5, Cents.ofUsd(120), 1),
        )
        assertEquals(2, Leaderboard.winner(stats)?.reelId)
        assertEquals(11.25, stats[1].ctrPercent, 0.001)
    }

    @Test fun rfpAsksForOfferSheetsAtOwnerEmail() {
        val body = ProviderRfp.body(listOf("Avatar video API"), "Reel 2 leads")
        assertTrue(body.contains("XVINDUSTRIESLLC@GMAIL.COM"))
        assertTrue(body.contains("36-month"))
    }

    // ---- Stealth mode ----
    @Test fun appBootsPrivateAndNeedsConfirmationToGoPublic() {
        val s = ReleaseState()
        assertFalse(s.isPublicReleaseEnabled)
        assertFalse(s.mayDispatch)
        assertFalse(s.goPublic(confirmed = false).isPublicReleaseEnabled)
        assertTrue(s.goPublic(confirmed = true).mayDispatch)
        assertFalse(s.goPublic(true).lockPrivate().isPublicReleaseEnabled)
        assertEquals(LocalDate.of(2026, 12, 31), ReleaseState.LAUNCH_DATE)
        assertEquals(22, s.daysUntilLaunch(LocalDate.of(2026, 12, 9)))
        assertTrue(s.badge.contains("DEC 31"))
    }

    // ---- Memory heartbeat ----
    @Test fun memoryFlushesEvery2PromptsOr20sAndRestoresEvery30s() {
        val h = MemoryHeartbeat(0)
        assertFalse(h.onPrompt(1))
        assertTrue(h.onPrompt(2)) // 2 prompts
        h.onPrompt(5)
        assertEquals(listOf("flush"), h.tick(25)) // 20s since last flush with a pending prompt
        assertEquals(listOf("restore"), h.tick(30))
        assertEquals(30L, h.secondsUntilRestore(30))
        assertEquals(MemorySyncPolicy.NAME, "CONTINUOUS_30S_SUPERMEMORY_RESTORE_AND_2_PROMPTS")
    }

    // ---- Mi$ta1500 player ----
    @Test fun mistaPlayerLockedOnForLiteAndMuteOnlySilencesOnPro() {
        val lite = Mista1500Player(LicenseTier.LITE_FREE)
        assertTrue(lite.toggleMute().wantsSound)
        // Even a muted flag saved on the phone can't silence Lite.
        assertTrue(Mista1500Player(LicenseTier.LITE_FREE, isUserMuted = true).wantsSound)
        assertEquals(1f, Mista1500Player(LicenseTier.LITE_FREE, isUserMuted = true).volume)
        val paid = Mista1500Player(LicenseTier.CREATOR_SUPREME_500).toggleMute()
        assertFalse(paid.wantsSound)
        assertEquals(0f, paid.volume)
        // Muted, the music never stops: it keeps playing with the sound off.
        assertTrue(paid.shouldPlay(foreground = true, playlistSize = 3))
        assertTrue(Mista1500Player(LicenseTier.ENTERPRISE_2500, isUserMuted = true).shouldPlay(foreground = true, playlistSize = 1))
        assertEquals(1f, paid.toggleMute().volume)
    }

    @Test fun mistaPlayerOnlyPlaysOnScreenWithSongs() {
        val p = Mista1500Player(LicenseTier.LITE_FREE)
        assertFalse(p.shouldPlay(foreground = false, playlistSize = 3))
        assertFalse(p.shouldPlay(foreground = true, playlistSize = 0))
        assertTrue(p.shouldPlay(foreground = true, playlistSize = 1))
    }

    @Test fun mistaPlayerWalksThePlaylistAndStaysInRange() {
        val p = Mista1500Player(LicenseTier.LITE_FREE, currentTrackIndex = 7)
        assertEquals(1, p.indexIn(3))
        assertEquals(2, p.next(3).currentTrackIndex)
        assertEquals(0, p.next(3).next(3).currentTrackIndex)
        assertEquals(0, p.next(1).currentTrackIndex)
        val r = java.util.Random(1)
        repeat(20) { val s = p.shuffle(4, r); assertTrue(s.currentTrackIndex in 0..3); assertTrue(s.currentTrackIndex != p.indexIn(4)) }
    }

    @Test fun mistaPillNeverClaimsMusicWithoutSongs() {
        val p = Mista1500Player(LicenseTier.LITE_FREE)
        val t = MusicTrack(1, "Walk Alone", "Mi\$ta1500", "https://xv-media.xvindustries.workers.dev/m/a.mp3")
        assertEquals("Mi\$ta1500 • No songs added yet", p.pillLabel(AudioPhase.NO_TRACKS, null))
        assertEquals("♪ Walk Alone • Lite", p.pillLabel(AudioPhase.PLAYING, t))
        assertEquals("♪ Walk Alone", Mista1500Player(LicenseTier.ENTERPRISE_2500).pillLabel(AudioPhase.PLAYING, t))
        assertEquals("♪ Walk Alone • Muted", Mista1500Player(LicenseTier.ENTERPRISE_2500, isUserMuted = true).pillLabel(AudioPhase.PLAYING, t))
        assertEquals("Mi\$ta1500 • Can't reach the music", p.pillLabel(AudioPhase.ERROR, null))
    }

    @Test fun musicPlaylistKeepsOnlyHttpsSongs() {
        val o = org.json.JSONObject("""{"tracks":[{"id":1,"title":"Walk Alone","artist":"Mi${'$'}ta1500","url":"https://xv-media.xvindustries.workers.dev/m/a.mp3"},{"id":2,"title":"Bad","url":"http://x/a.mp3"},{"id":3,"title":"","url":"https://x/b.mp3"}]}""")
        val list = com.example.xvcinematiq.net.CinematiqApi.parseMusic(o)
        assertEquals(1, list.size)
        assertEquals("Walk Alone", list[0].title)
    }

    @Test fun spotifyLinkMustBeOpenSpotify() {
        val ok = org.json.JSONObject("""{"spotify_url":"https://open.spotify.com/playlist/0lSHH4SxCWNpMKqtfZDmLu"}""")
        assertEquals("https://open.spotify.com/playlist/0lSHH4SxCWNpMKqtfZDmLu", com.example.xvcinematiq.net.CinematiqApi.parseSpotify(ok))
        assertNull(com.example.xvcinematiq.net.CinematiqApi.parseSpotify(org.json.JSONObject("""{"spotify_url":"https://evil.example/playlist/0lSHH4SxCWNpMKqtfZDmLu"}""")))
        assertNull(com.example.xvcinematiq.net.CinematiqApi.parseSpotify(org.json.JSONObject("{}")))
    }

    @Test fun youtubePicksBecomeWatchLinks() {
        val o = org.json.JSONObject("""{"youtube":[{"id":"jj1rlJXxNTM","title":"FREEDOM"},{"id":"bad id"},{"title":"no id"}]}""")
        assertEquals(listOf("https://www.youtube.com/watch?v=jj1rlJXxNTM"), com.example.xvcinematiq.net.CinematiqApi.parseYoutube(o))
        assertTrue(com.example.xvcinematiq.net.CinematiqApi.parseYoutube(org.json.JSONObject("{}")).isEmpty())
    }

    @Test fun appShipsNoBuiltInPresenters() {
        // Customer presenters come from the server; Marc's own avatars are never built in.
        assertTrue(com.example.xvcinematiq.net.RenderCatalog.AVATARS.isEmpty())
    }
}
