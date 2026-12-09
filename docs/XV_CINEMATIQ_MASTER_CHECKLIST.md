# XV Cinematiq — Master Build Checklist (XV DYNO Master Engine)

Source: owner's MASTER PROMPT, 2026-12-09. Clean from-scratch Android rebuild (Google deleted the earlier version).
Legend: `[ ]` to build · `[x]` done · ⚠ adjusted for law/policy (see notes at the end).
Owner decisions in `XV_CINEMATIQ_SPEC.md` §9 apply on top of this list.

## A. Compliance (Google Play Developer + Creator Program)
- [ ] Zero third-party ad SDKs (no AdMob, AppLovin, Unity Ads, etc.)
- [ ] No broad storage permissions; Android Photo Picker for media
- [ ] No on-device crypto wallets, exchanges or token minting; all payments off-device via External Web Portal Annex (`assets/xv_portal_annex.html`) + HTTPS links
- [ ] Real Room persistence (offline), DataStore prefs, OkHttp network calls; no fake "synced" claims
- [ ] Privacy policy + Data Safety form match what the app actually collects ⚠1

## B. App identity, design, audio
- [ ] App name "XV Cinematiq", engine "XV DYNO Master Engine", owner "XV Industries LLC"
- [ ] `app_name` (strings.xml) = `rootProject.name` = `metadata.json`; unique `applicationId`, keep `namespace = "com.example"`
- [ ] Theme: Royal Blue `#0D2B7A` `#1E56D9`, Metallic Gold `#D4AF37` `#F5D061`, Obsidian Midnight `#060A14`; glassmorphism; Material 3; `enableEdgeToEdge()`
- [ ] Adaptive nav: bottom `NavigationBar` <700dp, side `NavigationRail` >=700dp
- [ ] Adaptive launcher icon + drawables: Crowned Elephant crest, hero studio backdrop, vivid landscape backdrop, opulent creator promo backdrop
- [ ] Floating Status Pill (bottom-right): elephant badge, tier speed (1X/4X/16X), Algorithm Dominance Score, memory-sync countdown, Mi$ta1500 rotation pill (Locked ON on Lite, mute on paid) ⚠2

## C. Private Stealth Gate
- [ ] Boots private: `isPublicReleaseEnabled = false`
- [ ] Top-bar badge: `PRIVATE STEALTH MODE • NOT PUBLIC` → `GO PUBLIC`; `PUBLIC LIVE` → `Lock Private`
- [ ] GO PUBLIC opens a confirmation dialog
- [ ] While private: promo blasts, 36h waves, marketing blasts and Make/n8n webhooks are staged in Room only, no live network calls

## D. Customer Registration Gate
- [ ] `CustomerRegistrationGate` before the studio: full legal name, street address, DOB (MM/DD/YYYY, strict 18+), valid email, analytics & Terms consent checkbox
- [ ] Save to Room `customer_profiles`; log telemetry to `analytics_bucket_logs` → `xv-cinematiq-analytics-vault`
- [ ] Privacy policy link, Terms (incl. 40/50/10 Lite split), "Do not sell or share my info" opt-out ⚠1

## E. Owner HeyGen avatar + voice intro (Lite)
- [ ] On Engine Deck (prominent for Lite), editable in Treasury: HeyGen Avatar ID, Share Video URL, Voice Clone ID
- [ ] Expandable transcript, "Play Voice Intro" (on-device TTS), HeyGen video launcher
- [ ] Script explains 3 tiers, 40/50/10 vs 100% rights, Feature Films, Vivid AI Landscapes, Pure Gold cloning, memory vault, XV Gameplan
- [ ] Real asset: owner's HeyGen avatar + ElevenLabs voice clone already proven in the live render pipeline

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
- [ ] Tier model + gating in code
- [ ] Specs above shown as targets, delivered only as far as the connected providers really support ⚠4

## G. Tab 1 — ENGINE DECK
- [ ] Episode selector + quick creator (`EpisodeEntity`)
- [ ] Memory sync status (2-prompt / 20s flush to Supermemory, Fast.io, S3 vaults `xv-cinematiq-scripts-vault`, `-audio-vault`, `-video-vault`; 30s restore checkpoint) ⚠3
- [ ] a) Script & Dominance Optimizer: 0–3s hook / 15s re-hook / cliffhanger sliders, retention-curve canvas, Dominance Score /99, SEO metadata, rights stamp JSON modal `XV-STAMP-...`, Fountain compiler (16:9 long, 9:16 short, Dual Master, paid Feature Film 90–120m with Vivid AI Landscapes)
- [ ] b) 5 Opulent Promo Reels: 9:16 Ken Burns preview, 82–98 BPM hip-hop equalizer, TTS pitch, JSON render manifest, copy on TikTok Shop automation, catchphrase merch, Pure Gold cloning, 16-clip batching, 8K, 32 languages, closing line "Let XV Cinematiq take you to the next level!" ⚠5
- [ ] Reels post to TikTok, YouTube + Shorts, Instagram Reels, Facebook Reels, Snapchat every 36h (waves +0h/+36h/+72h/+108h/+144h)
- [ ] `PromoCampaignStatEntity` leaderboard: views, clicks, CTR%, conversions, attributed revenue, waves, #1 winner badge
- [ ] "Email API Providers" RFP button (stats + capacity needs, offer sheets to XVINDUSTRIESLLC@GMAIL.COM, 36-month lock)
- [ ] c) Hyper-Clipper & Monetizer: 3/8/16 clips, caption styles, monetization anchors, single settle + "Blitz & Monetize"
- [ ] d) Pure Gold Voice & Avatar Cloning: emotion curve, avatar archetypes, `CharacterVaultEntity`, tiered fidelity ⚠6

## H. Tab 2 — XV GAMEPLAN & MERCH
- [ ] Gameplan step 1: locked content specs summary
- [ ] Step 2 (paid): inception brand/vendor collab procurement (presets + custom)
- [ ] Step 3: two-party off-app commission split **80% Creator / 15% Owner / 5% App**, settled off-app, acknowledgement checkbox for both parties
- [ ] Step 4: 4-wave posting schedule (Day 1 Launch → Day 5 Encore)
- [ ] Direct brand sponsorship recorder (no ad SDKs)
- [ ] Multi-channel promo blast scheduler (`MarketingBlastEntity`)
- [ ] Zero-inventory POD merch engine (`MerchDesignEntity`, inventory 0, Printify + Shopify + TikTok Shop links, brand stamp)

## I. Tab 3 — CODE FORGE
- [ ] Claude + Supermemory continuity console (heartbeat, manual wrap/restore, continuity prompts) ⚠3
- [ ] Make.com / n8n webhook URL editor + OkHttp POST (respects Stealth Mode)
- [ ] Copyable 7-step Make pipeline JSON, 4-table Airtable schema, OkHttp webhook snippet (real ones exist: Make 7372036/7372121/7372122/7230325, Airtable `appz4fcDjh2aJv8kz`)

## J. Tab 4 — CHECKOUT & PROVISION
- [ ] Tier cards: Lite $0, Creator Supreme $500, Enterprise Empire $2,500
- [ ] Off-device checkout + External Web Portal Annex card (`assets/xv_portal_annex.html`, `https://store.xv-cinematiq.com/annex?...&affid=xv_industries_llc`) for USD / USDC settlement ⚠7
- [ ] `.env` key vault generator + SHA-256 masked BYO key binding (real keys only) ⚠4

## K. Tab 5 — TREASURY & LEDGER
- [ ] Owner / App / Creator USD totals, 1:1 USD reserve card, Annex card
- [ ] 2-provider procurement: per-key wholesale costs; customer flat price = wholesale × 1.50, shown as one flat rate
- [ ] `isTwoProviderContractLocked` 36-month lock; Month-36 calculator enforcing >=15% lower wholesale, customer price unchanged
- [ ] "Email RFP" + "Lock 36-Mo Contract" buttons
- [ ] Owner HeyGen intro editor
- [ ] 25% vendor clearinghouse (`affid=xv_industries_llc`; Cartesia + Digen) + Lite 50/10/40 settlement recorder
- [ ] Character Vault manager, ledger stream, analytics bucket viewer

## L. Build + tests
- [ ] Kotlin, Compose, Material 3, Room (KSP, migrations / destructive fallback), DataStore, ViewModel + StateFlow + `collectAsStateWithLifecycle`, OkHttp
- [ ] `Modifier.testTag` on all controls, 48dp touch targets, `contentDescription` on action icons
- [ ] JVM tests: 40/50/10 vs 100%; 25% clearinghouse; 18+ validation; tier escalation (script/clipper/voice/avatar); Gameplan 80/15/5; +50% flat price and Month-36 >=15%; 5 reels × 5 platforms × 36h + RFP email; stealth default false; memory heartbeat

## Notes (⚠)
1. Personal data: per owner decision, consent-based with privacy policy, Terms and a Do-not-sell opt-out; Play's Data Safety form must list name, address, DOB, email. Address and DOB are not resold.
2. Mi$ta1500 plays only when audible (per decision). Muting on paid tiers really pauses it. Unheard background streams would count as artificial streaming under Spotify's terms.
3. The app runs its own 30s heartbeat. Claude itself can't run a timer between chats; in Claude sessions, memory is loaded before every reply and saved after every step (owner rule).
4. Real capability only: tier numbers (8K, 32 languages, 16 clips) are limits the app enforces, but output quality depends on the providers connected (today: HeyGen 1080p, ElevenLabs). Key vault must hold real keys, never generated fakes.
5. Promo reels: AI presenters labeled as AI; no invented earnings or fake testimonials (FTC). "Profit" callouts only with real, typical results.
6. Cloning only of the customer's own voice/face, with consent recorded.
7. USDC settlement on the external portal needs a licensed provider (e.g. Stripe crypto/stablecoin payouts or Coinbase Commerce). Card/ACH through Stripe.
8. Snapchat auto-posting isn't available through Zernio today; needs Snapchat's own API or stays manual.
