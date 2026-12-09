# XV Cinematiq — Master Build Checklist (XV DYNO Master Engine)

**Build status (2026-12-09):** Android app built in `android/` (Kotlin, Compose, Material 3, Room, DataStore, OkHttp). Debug APK builds; lint 0 errors; 32 JVM tests pass (26 logic/network + 6 screenshot renders). Screenshots in `docs/screenshots/`.
Added: hidden Owner Motherboard (long-press the crest + owner passcode) with owner payouts via Stripe; owner-only controls hidden from customers; release bundle (.aab) builds.
Still open: host the privacy policy at a public URL, live Stripe payment link in the portal annex, upload keystore + Play Console upload, connect the app's webhook to Make, Snapchat posting (no HeyGen/Zernio API for it).

Source: owner's MASTER PROMPT, 2026-12-09. Clean from-scratch Android rebuild (Google deleted the earlier version).
Legend: `[ ]` to build · `[x]` done · ⚠ adjusted for law/policy (see notes at the end).
Owner decisions in `XV_CINEMATIQ_SPEC.md` §9 apply on top of this list.

## A. Compliance (Google Play Developer + Creator Program)
- [x] Zero third-party ad SDKs (no AdMob, AppLovin, Unity Ads, etc.)
- [x] No broad storage permissions; Android Photo Picker for media
- [x] No on-device crypto wallets, exchanges or token minting; all payments off-device via External Web Portal Annex (`assets/xv_portal_annex.html`) + HTTPS links
- [x] Real Room persistence (offline), DataStore prefs, OkHttp network calls; no fake "synced" claims
- [x] Privacy policy (`docs/PRIVACY_POLICY.md`, in-app `assets/privacy_policy.html`) + Data Safety answers (`docs/PLAY_DATA_SAFETY.md`) ⚠1

## B. App identity, design, audio
- [x] App name "XV Cinematiq", engine "XV DYNO Master Engine", owner "XV Industries LLC"
- [x] `app_name` (strings.xml) = `rootProject.name` = `metadata.json`; unique `applicationId`, keep `namespace = "com.example"`
- [x] Theme: Royal Blue `#0D2B7A` `#1E56D9`, Metallic Gold `#D4AF37` `#F5D061`, Obsidian Midnight `#060A14`; glassmorphism; Material 3; `enableEdgeToEdge()`
- [x] Adaptive nav: bottom `NavigationBar` <700dp, side `NavigationRail` >=700dp
- [x] Adaptive launcher icon + drawables: Crowned Elephant crest, hero studio backdrop, vivid landscape backdrop, opulent creator promo backdrop
- [x] Floating Status Pill (bottom-right): elephant badge, tier speed (1X/4X/16X), Algorithm Dominance Score, memory-sync countdown, Mi$ta1500 rotation pill (Locked ON on Lite, mute on paid) ⚠2

## C. Private Stealth Gate
- [x] Boots private: `isPublicReleaseEnabled = false`
- [x] Top-bar badge: `PRIVATE STEALTH MODE • NOT PUBLIC` → `GO PUBLIC`; `PUBLIC LIVE` → `Lock Private`
- [x] GO PUBLIC opens a confirmation dialog
- [x] While private: promo blasts, 36h waves, marketing blasts and Make/n8n webhooks are staged in Room only, no live network calls

## D. Customer Registration Gate
- [x] `CustomerRegistrationGate` before the studio: full legal name, street address, DOB (MM/DD/YYYY, strict 18+), valid email, analytics & Terms consent checkbox
- [x] Save to Room `customer_profiles`; log telemetry to `analytics_bucket_logs` → `xv-cinematiq-analytics-vault`
- [x] Privacy policy link, Terms (incl. 40/50/10 Lite split), "Do not sell or share my info" opt-out ⚠1

## E. Owner HeyGen avatar + voice intro (Lite)
- [x] On Engine Deck (prominent for Lite), editable in Treasury: HeyGen Avatar ID, Share Video URL, Voice Clone ID
- [x] Expandable transcript, "Play Voice Intro" (on-device TTS), HeyGen video launcher
- [x] Script explains 3 tiers, 40/50/10 vs 100% rights, Feature Films, Vivid AI Landscapes, Pure Gold cloning, memory vault, XV Gameplan
- [x] Real asset: owner's HeyGen avatar + ElevenLabs voice clone are wired as the owner-only render defaults (Cloud Render → "Use my own avatar and voice"); rendering the intro video itself is the owner's call (~$0.50–1 of HeyGen credit)

## F. Three tiers
| | LITE_FREE `LITE 1X` | CREATOR_SUPREME_500 `SUPREME 4X` | ENTERPRISE_2500 `APEX 16X` |
|---|---|---|---|
| Price | $0 | $500 perpetual | $2,500 agency |
| Video | 720p watermarked (`image_ESqkKR.png`) | 4K unwatermarked + 9:16 face-track | 8K anamorphic RAW + fleet 9:16 |
| Lanes | 1x | 4x parallel | 16x hyper-batch |
| Clips/batch | 3 | 8 | 16 |
| Voice | 1 sample, 24kHz, 1 language | 8 clones, 44.1kHz, 5 languages | unlimited, 48kHz spatial, 32-language lip-sync |
| Avatar | 720p bust | 4K twin | 8K photoreal ensemble |
| Feature film | — | 90+ min | 120 min |
| Extras | — | Vivid AI Landscapes, XV Gameplan procurement, API procurement, audio mute | multi-unit Landscapes, priority 25% clearinghouse |
| Rights | 40% Creator / 50% Owner / 10% App | 100% Creator commercial | 100% Creator commercial |
- [x] Tier model + gating in code
- [x] Specs above shown as targets, delivered only as far as the connected providers really support ⚠4 (Cloud Render delivers 1080p 9:16 captioned video today; per-tier render quotas and script limits enforced server-side)

## G. Tab 1 — ENGINE DECK
- [x] Episode selector + quick creator (`EpisodeEntity`)
- [x] Memory sync status (2-prompt / 20s flush to Supermemory, Fast.io, S3 vaults `xv-cinematiq-scripts-vault`, `-audio-vault`, `-video-vault`; 30s restore checkpoint) ⚠3
- [x] a) Script & Dominance Optimizer: 0–3s hook / 15s re-hook / cliffhanger sliders, retention-curve canvas, Dominance Score /99, SEO metadata, rights stamp JSON modal `XV-STAMP-...`, Fountain compiler (16:9 long, 9:16 short, Dual Master, paid Feature Film 90–120m with Vivid AI Landscapes)
- [x] b) 5 Opulent Promo Reels: 9:16 Ken Burns preview, 82–98 BPM hip-hop equalizer, TTS pitch, JSON render manifest, copy on TikTok Shop automation, catchphrase merch, Pure Gold cloning, 16-clip batching, 8K, 32 languages, closing line "Let XV Cinematiq take you to the next level!" ⚠5
- [x] Reels post to TikTok, YouTube + Shorts, Instagram Reels, Facebook Reels, Snapchat every 36h (waves +0h/+36h/+72h/+108h/+144h)
- [x] `PromoCampaignStatEntity` leaderboard: views, clicks, CTR%, conversions, attributed revenue, waves, #1 winner badge
- [x] "Email API Providers" RFP button (stats + capacity needs, offer sheets to XVINDUSTRIESLLC@GMAIL.COM, 36-month lock)
- [x] c) Hyper-Clipper & Monetizer: 3/8/16 clips, caption styles, monetization anchors, single settle + "Blitz & Monetize"
- [x] d) Pure Gold Voice & Avatar Cloning: emotion curve, avatar archetypes, `CharacterVaultEntity`, tiered fidelity ⚠6

## H. Tab 2 — XV GAMEPLAN & MERCH
- [x] Gameplan step 1: locked content specs summary
- [x] Step 2 (paid): inception brand/vendor collab procurement (presets + custom)
- [x] Step 3: two-party off-app commission split **80% Creator / 15% Owner / 5% App**, settled off-app, acknowledgement checkbox for both parties
- [x] Step 4: 4-wave posting schedule (Day 1 Launch → Day 5 Encore)
- [x] Direct brand sponsorship recorder (no ad SDKs)
- [x] Multi-channel promo blast scheduler (`MarketingBlastEntity`)
- [x] Zero-inventory POD merch engine (`MerchDesignEntity`, inventory 0, Printify + Shopify + TikTok Shop links, brand stamp)

## I. Tab 3 — CODE FORGE
- [x] Claude + Supermemory continuity console (heartbeat, manual wrap/restore, continuity prompts) ⚠3
- [x] Make.com / n8n webhook URL editor + OkHttp POST (respects Stealth Mode)
- [x] Copyable 7-step Make pipeline JSON, 4-table Airtable schema, OkHttp webhook snippet (real ones exist: Make 7372036/7372121/7372122/7230325, Airtable `appz4fcDjh2aJv8kz`)

## J. Tab 4 — CHECKOUT & PROVISION
- [x] Tier cards: Lite $0, Creator Supreme $500, Enterprise Empire $2,500
- [x] Off-device checkout + External Web Portal Annex card (`assets/xv_portal_annex.html`, `https://store.xv-cinematiq.com/annex?...&affid=xv_industries_llc`) for USD / USDC settlement ⚠7
- [x] `.env` key vault generator + SHA-256 masked BYO key binding (real keys only) ⚠4

## K. Tab 5 — TREASURY & LEDGER
- [x] Owner / App / Creator USD totals, 1:1 USD reserve card, Annex card
- [x] 2-provider procurement: per-key wholesale costs; customer flat price = wholesale × 1.50, shown as one flat rate
- [x] `isTwoProviderContractLocked` 36-month lock; Month-36 calculator enforcing >=15% lower wholesale, customer price unchanged
- [x] "Email RFP" + "Lock 36-Mo Contract" buttons
- [x] Owner HeyGen intro editor
- [x] 25% vendor clearinghouse (`affid=xv_industries_llc`; Cartesia + Digen) + Lite 50/10/40 settlement recorder
- [x] Character Vault manager, ledger stream, analytics bucket viewer

## L. Build + tests
- [x] Kotlin, Compose, Material 3, Room (KSP, migrations / destructive fallback), DataStore, ViewModel + StateFlow + `collectAsStateWithLifecycle`, OkHttp
- [x] `Modifier.testTag` on all controls, 48dp touch targets, `contentDescription` on action icons
- [x] JVM tests: 40/50/10 vs 100%; 25% clearinghouse; 18+ validation; tier escalation (script/clipper/voice/avatar); Gameplan 80/15/5; +50% flat price and Month-36 >=15%; 5 reels × 5 platforms × 36h + RFP email; stealth default false; memory heartbeat

## M. Cloud Render backend (XV Cinematiq API)
- [x] Cloudflare Worker `xv-cinematiq-api` live at https://xv-cinematiq-api.xvindustries.workers.dev with D1 (`devices`, `jobs`) — `backend/xv-cinematiq-api/`
- [x] Device tokens (hash-only storage), owner key (constant-time check), launch gate (customers blocked until Dec 31, midnight CT)
- [x] Customers limited to stock voices/avatars; owner's own avatar + voice clone owner-only
- [x] Tier quotas (1 / 10 / 40 renders a day), script limits (600 / 3,000 / 6,000), global daily cap (20) to protect HeyGen spend
- [x] Make gateway scenario 7378476 (webhook 3165819) → Airtable `Episodes_Master` (new fields `App_Job_ID`, `Voice_ID`) → existing render 7372121 (now reads `Voice_ID`) + collect 7372122
- [x] App: Engine Deck → "Cloud Render" (script, voice, presenter, render, status polling, open video); Owner Motherboard → Owner API key
- [x] Public privacy policy URL for the Play listing: https://xv-cinematiq-api.xvindustries.workers.dev/privacy (now discloses cloud renders)
- [x] Portal annex default moved to https://xv-cinematiq-api.xvindustries.workers.dev/annex (the old store.xv-cinematiq.com domain isn't owned)
- [x] Tests: 7 backend (Node) + 44 Android JVM/Robolectric; release `.aab` builds (unsigned until the owner's upload key exists)
- [x] Stripe Payment Links for $500 / $2,500 live; Stripe checkout webhook (Make 7378881) upgrades the device tier
- [ ] Owner: Google Play developer account ($25), upload key, Data Safety form, upload the signed `.aab`

## N. Sponsored ads + promo clips
- [x] Advertiser page https://xv-cinematiq-api.xvindustries.workers.dev/advertise: $49 / 10k, $199 / 50k, $799 / 250k impressions via Stripe; private stats link per ad
- [x] Paid ads wait for owner approval in the Owner Motherboard; shown only to Lite users, always labeled Sponsored; impressions and clicks counted per device ID
- [x] Lite falls back to labeled XV house promos; paid tiers see no ads
- [x] 5 promo videos cut into 10 branded clip variations (crest watermark, hook line, XV Films end card), hosted on the xv-media Worker, queued C01–C10 in the posting queue
- [x] Every-12-hours clip batch scheduled task (trends → 25 original scripts as Draft, learnings, vendor email check, app requests)

1. Personal data: per owner decision, consent-based with privacy policy, Terms and a Do-not-sell opt-out; Play's Data Safety form must list name, address, DOB, email. Address and DOB are not resold.
2. Mi$ta1500 plays only when audible (per decision). Muting on paid tiers really pauses it. Unheard background streams would count as artificial streaming under Spotify's terms.
3. The app runs its own 30s heartbeat. Claude itself can't run a timer between chats; in Claude sessions, memory is loaded before every reply and saved after every step (owner rule).
4. Real capability only: tier numbers (8K, 32 languages, 16 clips) are limits the app enforces, but output quality depends on the providers connected (today: HeyGen 1080p, ElevenLabs). Key vault must hold real keys, never generated fakes.
5. Promo reels: AI presenters labeled as AI; no invented earnings or fake testimonials (FTC). "Profit" callouts only with real, typical results.
6. Cloning only of the customer's own voice/face, with consent recorded.
7. USDC settlement on the external portal needs a licensed provider (e.g. Stripe crypto/stablecoin payouts or Coinbase Commerce). Card/ACH through Stripe.
8. Snapchat auto-posting isn't available through Zernio today; needs Snapchat's own API or stays manual.
