# XV Cinematiq — Full Product Spec

Owner: XV Industries LLC. Flagship engine: **XV DYNO**. Status: **PRIVATE (Stealth Mode) until the owner says GO PUBLIC.**

Source: owner's AI Studio (Gemini) build log, 2026-12-09, merged with what is already built in this repo and in Make/Airtable.

## 1. What already exists (live)
| Piece | Where | State |
|---|---|---|
| Core engine (Lite/Pro, BYO keys, vendor fee, merch) | `xv_cinematiq/core.py` | Built, tested |
| Claude + memory sync daemon | `xv_cinematiq/memory_daemon.py` | Built, tested |
| Airtable Command Center | base `appz4fcDjh2aJv8kz` | Live |
| Defaults + 25% vendor fee | Make 7372036 | Live, hourly |
| Render: Airtable → ElevenLabs voice → HeyGen avatar video | Make 7372121 / 7372122 | Live, proven |
| Auto-posting: FB, IG, 2× TikTok, YouTube Shorts | Make 7230325 | Live, 8 AM + 7 PM CT |
| Android app (XV Cinematiq, Kotlin/Compose, 5 tabs) | Google AI Studio (Gemini) | Built there; code NOT in this repo yet |

## 2. Tiers (escalating power)
| Tier | Price | Power | Output |
|---|---|---|---|
| Lite | $0 | 1X | 720p, watermark, owner spoken intro, 3 clips/episode, sponsorships instead of ads |
| Creator Supreme | $500 one-time | 4X | 4K, no watermark, BYO or procured API keys, 8 clips/episode, feature film |
| Apex | TBD | 16X | 8K, 16 clips/episode, unlimited voices, ensemble avatars, 32 languages |

## 3. App modules (5 tabs)
1. **XV DYNO Engine Deck** — script writer (long-form 15–18 min, short-form, feature film 90–120 min on paid tiers), Algorithm Dominance Optimizer (0–3 s hook, 15 s re-hook, cliffhanger, SEO metadata, 16:9 / 9:16 / 1:1), camera moves, style transfer, dubbing/lip-sync, voice cloning + avatar maker ("Pure Gold"), Hyper-Clipper (mines 3/8/16 clips per episode), 5 Promo Reels, Owner Spoken Intro on Lite (owner's HeyGen avatar + voice clone), 20-second / 2-prompt memory autosave.
2. **XV Marketing & Campaigns** — promotes customer content, multi-platform posting (TikTok, YouTube, Instagram, Facebook, Snapchat, X), shoppable dropshipping tags, TikTok Shop automation, direct brand sponsorships (no ad SDKs on the Creator Program build).
3. **Open-End Forge** — generates webhooks, API bridges, Make.com / n8n blueprints.
4. **Owner Checkout & API Procurement** — $500 checkout handed to an external web portal (annex of this package), 1-click API bundle setup.
5. **Treasury & Admin** — royalty ledger, 25% vendor clearinghouse, provider contract tracker, USD-pegged reserve ledger, analytics.

## 4. XV GAMEPLAN (after content is made)
Locks episode specs → (paid tier) matches brands/vendors to collaborate at inception → shows both parties the Owner + App commission (paid off-app, disclosed) → sets a 4-wave automated posting schedule.

## 5. Money rules
- **Lite rights split** on Lite content: 40% Creator / 50% Owner / 10% App Treasury, stamped in certificate + export metadata. Must be in the Terms the user accepts at sign-up.
- **$500 license**: creator holds commercial rights; payment settles 100% to Owner.
- **25% vendor fee** on referred compute (needs signed partner deals).
- **API resale**: pick 2 providers; customer price = provider cost + 50%, shown as one flat price. Contracts locked 36 months, then renegotiate for at least 15% lower.
- **Brand collab commission**: paid off-app, disclosed to both parties.
- **Reserve ledger**: balances tracked 1:1 in USD; real USDC/fiat settlement happens on the external web portal.

## 6. Promotion
5 promo reels (TikTok, Instagram, Facebook, Snapchat, YouTube) posted every 36 hours as a campaign; stats tracked per reel (views, clicks, conversions, revenue). RFP email to API providers asking for offer sheets to XVINDUSTRIESLLC@GMAIL.COM.

## 7. Launch
App starts in **Private Stealth Mode**: nothing publishes externally until the owner taps GO PUBLIC.

## 8. Required changes before launch (legal / platform rules)
These parts of the AI Studio build cannot ship as written:
1. **Spotify "always streaming in background, even when muted"** — playing streams nobody listens to counts as artificial streaming under Spotify's terms and can get the artist's music removed and royalties withheld. Also, Spotify playback needs each listener's own Spotify login. Replacement: a Mi$ta1500 player (owner-hosted audio or Spotify embed) that plays only when audible.
2. **Mandatory personal data (name, address, DOB, email) "saved for ads sales"** — allowed only with a clear privacy policy, consent at sign-up, a "Do not sell or share my info" option (CCPA), and 18+ check. Address and DOB should not be resold.
3. **Owner-owned card / ACH / crypto processing** — card and bank payments must go through a licensed processor (Stripe already connected). The external portal can still settle 100% to the Owner.
4. **"autoProcureApiProviders" makes fake random keys** — must call real provider APIs (or the owner's reseller accounts) to issue keys.
5. **Promo reels of "creators profiting"** — no made-up earnings or fake testimonials (FTC). AI avatars must be labeled as AI; earnings shown only if real and typical.
6. **Voice/avatar cloning** — only of people who give consent (customer verifies it's their own face/voice).
7. **TikTok Shop / posting automation** — only through official APIs (Zernio, Make), respecting platform rate limits.

## 9. Owner decisions (2026-12-09)
- App code: export the Android project from Google AI Studio into this repo; Claude finishes it here.
- Mi$ta1500 player: plays only when heard (Lite always on; paid tiers can mute, and mute really pauses).
- Customer data: consent-based sign-up, all 4 fields required, 18+ check, privacy policy + Terms (incl. 40/50/10 split), "Do not sell my info" opt-out; only email/age/region used for ad analytics.
- Provider RFP: send now (see docs/PROVIDER_RFP.md).
