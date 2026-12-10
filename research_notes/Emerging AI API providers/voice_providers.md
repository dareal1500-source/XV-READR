# Emerging AI Voice API Providers (TTS, Voice Cloning, Dubbing) as Reseller/White-Label Partners for XV Cinematiq

Scope: younger or fast-growing voice API companies, excluding ElevenLabs, OpenAI, Google, Amazon and Microsoft. Status as of Dec 10, 2026. Volumes assumed: 10M–25M TTS characters/month, 500–1,500 dubbing minutes/month, 100+ end-customer sub-keys at launch (Dec 31, 2026).

Source caveat: many 2026 sources are aggregators or review sites (texttolab, rywalker, seedtable, aitoolgraveyard and others). Primary sources (company pricing and docs pages, BusinessWire, TechCrunch, SiliconANGLE, EBU) are used where possible. Where only aggregators back a fact, it is flagged.

## Q1: Which younger voice AI companies are growing fastest in 2026, and what is their current status (including acquisitions and shutdowns)?

### Takeaway
The strongest independent, well-funded and growing players in late 2026 are **Cartesia** (about $191M raised; Sonic-3.6 near the top of the Artificial Analysis Speech Arena), **Fish Audio** ($52M seed in Jul 2026; $21M ARR; top open-weights model), **Inworld** (TTS-1.5 in Jan 2026, then Realtime TTS-2 with aggressive pricing), **Rime** ($24M Series A in Jul 2026), **Smallest.ai** ($13M Series A in Jul 2026; Lightning V3) and **CAMB.AI** (dubbing specialist, $18.5M raised). Several "next-gen" names are gone or compromised: **PlayHT/Play.ai** was absorbed by Meta and shut down, **LMNT** shut down around Sep 2026, and **Hume AI**'s CEO and top engineers went to Google DeepMind in Jan 2026.

### Cited Findings

**Cartesia (Sonic TTS, Ink STT, voice agents; San Francisco)**
- Funding: $27M seed (Dec 2024, led by Index Ventures), $64M Series A (Mar 2025, led by Kleiner Perkins), and $100M (Oct 2025, with Kleiner Perkins, NVIDIA, Index and Lightspeed reported). That totals about $191M. No new 2026 round was found. — [Netfigo](https://www.netfigo.com/startup/cartesia/); [AIM Media House](https://aimmediahouse.com/retail/cartesia-raises-100-million-to-transform-real-time-voice-ai-with-sonic-3); [Cartesia Series A blog](https://www.cartesia.ai/blog/series-a); [Contrary Research](https://research.contrary.com/company/cartesia)
- Models: Sonic-3 launched with the Oct 2025 round (42 languages, about 190ms end-to-end latency), followed by Sonic-3.5 and Sonic-3.6. One listing says Sonic-3.6 led both Artificial Analysis Speech Arenas in Aug 2026. This comes from a secondary source. — [AIM Media House](https://aimmediahouse.com/retail/cartesia-raises-100-million-to-transform-real-time-voice-ai-with-sonic-3); [Cartesia review (texttolab)](https://texttolab.com/blog/cartesia-ai-review)
- Quality: a Nov 2, 2026 snapshot of the Artificial Analysis Speech Arena puts Eleven v4 and v4 Turbo first, ahead of Qwen-Audio 3.1 TTS Plus and **Cartesia Sonic 3.6**. A Sep 2026 ranking has Sonic 3.6 "close behind" Eleven v4 (1319 Elo). — [LeadWave](https://getleadwave.io/blog/best-ai-voice-generators); [Digital Applied, Sep 2026](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced); [Artificial Analysis leaderboard](https://artificialanalysis.ai/text-to-speech/leaderboard)
- Product breadth: the pricing page lists TTS, STT, managed voice agents ($0.03/min), Pro voice cloning, voice localization (225 credits per added accent) and an "AI Dubbing" link. — [Cartesia pricing](https://cartesia.ai/pricing)

**Fish Audio (OpenAudio S-series and Drama models; open-weights roots)**
- Raised a **$52M seed** (announced Jul 28, 2026), led by Coreline Ventures and Capital Today, with 359 Capital, HF0 and others participating. It disclosed **$21M ARR and 8M users**. The ARR figure is company-reported and not audited. — [TechCrunch](https://techcrunch.com/2026/07/28/fish-audio-raises-50m-seed-to-build-ai-voice-models-for-creators-and-enterprises/); [AI Weekly](https://aiweekly.co/alerts/fish-audio-raises-52m-seed-discloses-21m-arr-and-8m-users); [The AI Insider](https://theaiinsider.tech/2026/08/05/ai-voice-startup-fish-audio-closes-52m-seed-round-to-expand-voice-generation-models/)
- 2026 model cadence: the API now lists s3-pro (recommended), drama-3, s2.1-pro and s2-pro. s1 is deprecated and retires Dec 31, 2026. — [Fish Audio API pricing docs](https://docs.fish.audio/developer-guide/models-pricing/pricing-and-rate-limits)
- Quality: Fish Audio Drama 3 tops the Artificial Analysis **open-weights** TTS leaderboard (about 1280 Elo in one snapshot). An earlier May 2026 snapshot had Fish Audio S2 Pro as the top open-weights model at about 1,123. — [Artificial Analysis open weights](https://artificialanalysis.ai/text-to-speech/leaderboard/provider-voice/open-weights); [MarkTechPost](https://www.marktechpost.com/2026/05/30/best-text-to-speech-tts-models-in-2026-a-benchmark-based-comparison/)

**Inworld AI (Inworld TTS: TTS-1.5 Mini/Max, Realtime TTS-2, TTS-2 Flash)**
- TTS-1.5 launched Jan 21, 2026 (15 languages; P90 latency under 250ms for Max and under 130ms for Mini). — [Inworld blog](https://inworld.ai/blog/introducing-inworld-tts-1-5); [MarkTechPost](https://www.marktechpost.com/2026/01/21/inworld-ai-releases-tts-1-5-for-realtime-production-grade-voice-agents/)
- The current pricing page lists Realtime TTS-2 and TTS-2 Flash and claims "200+ languages". — [Inworld pricing](https://inworld.ai/pricing)
- One review calls Inworld TTS 1.5 "#1 ranked" on leaderboards earlier in 2026. This is a secondary source, and later snapshots show ElevenLabs v4 on top. — [texttolab Inworld review](https://texttolab.com/blog/inworld-tts-review)
- No 2026 funding round for Inworld was found.

**Rime (Arcana, then Coda; enterprise and voice-agent focus; San Francisco)**
- Raised a **$24M Series A on Jul 15, 2026**, led by M13, with Twilio Ventures and Corazon participating. Proceeds go to its conversational dataset and engineering and research hires. Rime also named Rafael Valle as Chief Science Officer. Its earlier round was a $5.5M seed led by Unusual Ventures. — [BusinessWire](https://www.businesswire.com/news/home/20260715773471/en/Rime-Raises-$24-Million-Series-A-to-Build-the-Worlds-First-Enterprise-Ready-Speech-to-Speech-Model); [AIM Media House](https://aimmediahouse.com/retail/rime-that-makes-ai-voices-sound-human-just-grabbed-5-5m)
- Arcana v3 launched Feb 4, 2026 (10 languages, 120ms on-prem latency). Arcana was reportedly retired from the cloud API in Aug or Sep 2026, with requests routed to the newer **Coda** model. Sources disagree on the date. — [Rime Arcana v3](https://www.rime.ai/resources/arcana-v3); [rywalker](https://rywalker.com/research/rime)
- Hiring signal: an open Machine Learning Scientist role. — [Simplify](https://simplify.jobs/p/4e162322-2af0-4cd5-94aa-a780350aa5f5/Machine-Learning-Scientist)

**Smallest.ai (Lightning TTS; India/US)**
- Raised a **$13M Series A** (Jul 30, 2026), led by Seligman Ventures with Sierra Ventures and 3one4 Capital. This brings total funding to about $21M, after an $8M seed in Oct 2025. — [SiliconANGLE](https://siliconangle.com/2026/07/30/smallest-ai-raises-13m-accelerate-development-asynchronous-voice-ai-architecture/); [CMSWire](https://www.cmswire.com/customer-experience/smallestai-lands-13m-series-a-for-voice-ai/); [SiliconANGLE 2025](https://siliconangle.com/2025/10/09/exclusive-voice-ai-developer-smallest-ai-nabs-8m-investment)
- Lightning V3 launched Mar 27, 2026 and was later upgraded to V3.1. The company claims it beats OpenAI, Cartesia and ElevenLabs on some quality benchmarks (a vendor claim). — [The Wire/PTI](https://m.thewire.in/article/ptiprnews/smallest-ai-launches-lightning-v3-a-new-text-to-speech-model-that-beats-openai-cartesia-and-elevenlabs-on-key-voice-quality-benchmarks); [Smallest.ai blog](https://smallest.ai/hi/blog/introducing-lightning-v3)

**CAMB.AI (MARS TTS, BOLI translation; dubbing and localization specialist)**
- Has raised **$18.5M to date**, backed by Comcast NBCUniversal Sports Tech and Courtside Ventures, according to an EBU release (Mar 2026). That release covers its partnership with Eurovision Sport for live and on-demand subtitling at the Milano Cortina 2026 Paralympics. The seed was $4M (Feb 2024, led by Courtside). One aggregator says a Series A was in progress as of Mar 2026; this is unverified. — [EBU](https://www.ebu.ch/news/2026/03/eurovision-sport-and-camb-ai-to-provide-live-and-on-demand-subtitling-for-milano-cortina-2026-paralympic-winter-games); [CAMB.AI seed announcement](https://www.camb.ai/news/announcing-camb-ais-4m-seed-round-led-by-courtside-ventures); [ForesightIQ](https://www.foresightiq.co/competitive-landscape/cambai)

**Resemble AI (voice cloning, TTS, deepfake detection)**
- Raised a $13M strategic round in Dec 2025 (Google's AI Future Fund, Okta Ventures, KDDI, Sony Innovation Fund and others), bringing the total to about $25M. Wa'ed Ventures (Saudi Aramco) invested in Mar 2026; the amount was not disclosed. The company's focus is shifting toward deepfake detection and security. — [Resemble AI announcement](https://www.resemble.ai/resources/resemble-ai-secures-13m-to-combat-rising-ai-generated-threats); [SecurityWeek](https://www.securityweek.com/resemble-ai-raises-13-million-for-ai-threat-prevention/); [Entrepreneur MENA](https://mena.entrepreneur.com/business-news/saudi-aramcos-waed-ventures-backs-resemble-ai-to-expand-deepfake-detection-capabilities-in-the-middle-east)
- Dealroom lists a $500M round at a $2B valuation in Mar 2026. This conflicts with every other source and is likely erroneous. — [Dealroom](https://dealroom.co/companies/resemble-ai/)

**Deepgram Aura-2 (TTS from an established STT company)**
- Aura-2 costs $0.030 per 1K characters pay-as-you-go and $0.027 on the Growth plan. Concurrency limits are set per project. — [Deepgram pricing](https://deepgram.com/pricing)
- Deepgram is older and larger (an STT incumbent), so it is a less "emerging" pick. It is included because it is not on the exclusion list.

**Murf AI (Falcon API)**
- Active. Falcon 2.1 went live on Stream Speech and WebSockets on Oct 19, 2026, and Gen2 was decommissioned for streaming on Oct 5, 2026. — [Murf API changelog](https://murf.ai/api/docs/changelog)
- Falcon pricing of about $0.01/min and availability via AWS Marketplace are reported only by secondary sources. — [theplanettools](https://theplanettools.ai/tools/murf); [hokai.io](https://hokai.io/guides/what-murf-ai-is-for)

**WellSaid Labs**: operating. Pricing on review sites varies widely. Per one review, standard plans are English-only and self-serve voice cloning is not offered. A claimed "$500M Series D at $11B valuation" (Feb 2026) appears on one review site only and is almost certainly unreliable. — [aitoolrush](https://aitoolrush.com/reviews/wellsaid-labs); [Vendr](https://www.vendr.com/marketplace/wellsaidlabs)

**Exits and shutdowns (avoid)**
- **PlayHT/Play.ai**: Meta acquired the team (most sources say Jul 2025) and folded it into Superintelligence Labs. The public API went offline in late Jul 2025, and the platform closed Dec 31, 2025. — [The Rundown](https://www.therundown.ai/tools/playai); [aitoolgraveyard](https://aitoolgraveyard.com/what-happened-to-play-ht); [texttolab](https://texttolab.com/blog/play-ht-shutdown-alternatives)
- **LMNT**: shut down. The Pipecat framework removed its LMNT integration on Sep 11, 2026, noting there is no replacement. — [Pipecat PR #5698](https://github.com/pipecat-ai/pipecat/pull/5698); [Sume blog](https://www.sume.com/blog/lmnt-shut-down-text-to-speech-api-replacement-with-sume-tts)
- **Hume AI**: on Jan 22, 2026, Google DeepMind signed a non-exclusive licensing deal that brought on CEO Alan Cowen and several top engineers. New CEO Andrew Ettinger said Hume would keep releasing models and was on track for $100M revenue in 2026. This was a talent deal, not a full acquisition. The last priced round was a $50M Series B (Mar 2024). — [TechCrunch](https://techcrunch.com/?p=3084994); [creati.ai](https://creati.ai/ai-news/2026-01-23/google-deepmind-acquires-hume-ai-team/)
- **Sesame**: no 2026 round found. It raised $250M (Series B, Oct 2025) and is now oriented toward AI smart glasses and companion products, not a general TTS API. — [Tracxn](https://tracxn.com/d/companies/sesame/__g819NllFMTlcelFoENCA8A6QTAWqg8pMqPGFE5GGmu4); [techbuzz.ai](https://www.techbuzz.ai/articles/oculus-founder-s-sesame-raises-250m-for-ai-smart-glasses)

### Inferences
- Fastest 2026 momentum, by new capital and launches: Fish Audio ($52M plus disclosed ARR), Rime ($24M plus a new model family), Smallest.ai ($13M plus Lightning V3), Inworld (two model generations plus repricing) and Cartesia (Sonic-3.5 and 3.6 releases on top of the largest war chest among independents).
- Vendor-risk lesson for XV Cinematiq: three "next-gen" TTS vendors were absorbed or shut down within about 18 months (PlayHT, LMNT, and partially Hume). A reseller contract should include deprecation notice, data export and voice-clone portability terms. Multi-vendor abstraction is advisable.
- Hume and Sesame are poor reseller bets: Hume lost its founding leadership, and Sesame is pivoting to hardware.

### Gaps
- No current MOS scores were found for any vendor. Benchmark evidence is limited to Artificial Analysis Elo snapshots, which move frequently.
- No 2026 funding was found for Inworld, Cartesia, Murf or WellSaid. Hiring data (headcount growth) was not collected, beyond one Rime job posting.
- Speechify API, Neets.ai and Deepdub status in 2026 were not researched (tool budget).

## Q2: Which providers support per-customer API keys or sub-accounts, usage reporting, reseller/white-label use, and what does pricing look like at XV Cinematiq's volumes?

### Takeaway
**No vendor publicly documents a true reseller sub-account program.** **Cartesia** comes closest: unlimited standard API keys per organization, plus an Admin-key Credit Usage API that can **group usage by API key**. That lets XV Cinematiq issue one key per end customer and meter it. Short-lived access tokens cover client-side use. Inworld (workspaces), Fish Audio (multiple keys sharing account concurrency) and Deepgram (projects) offer partial building blocks. White-label, reseller and sub-account rights must be negotiated on Enterprise contracts with every vendor.

### Cited Findings

**Cartesia: API and key features**
- Three credential types: standard API keys (server-side, created at play.cartesia.ai/keys), short-lived **access tokens** minted via POST /access-token with TTS or STT grants (for browsers and clients), and **Admin API keys** (sk_car_admin_...) for org admins. — [Cartesia auth docs](https://docs.cartesia.ai/get-started/authenticate-your-client-applications); [Access token API](https://docs.cartesia.ai/api-reference/auth/access-token)
- **GET /usage/credits** (admin key) supports an `api_key_id` filter and `group_by` = API key, giving **per-key usage reporting**. GET /api-keys lists key metadata for the organization. — [Cartesia credit usage API](https://docs.cartesia.ai/api-reference/usage/credits); [Cartesia API keys list](https://docs.cartesia.ai/api-reference/api-keys/list)
- Plans: Free $0 (20K credits); Pro $5 (100K); Startup $49 (1.25M credits; adds Organizations and 2 Pro voice-clone slots); Scale $299 (8M credits; priority support; TTS concurrency 15); Enterprise custom (custom concurrency, DPAs and BAAs, shared Slack channel, SSO, security questionnaires, on-prem or VPC). TTS is 1 credit per character (about 750–800 credits per audio minute). **Overage per 1M credits: Pro $65, Startup $45, Scale $38.** Voice localization costs 225 credits per accent. Dubbing pricing is not listed. The page shows no SLA. — [Cartesia pricing](https://cartesia.ai/pricing)

**Inworld: API and key features**
- TTS price per 1M characters (Realtime TTS-2 / TTS-2 Flash): On-Demand $0/mo plan: $25 / $15; Creator $25/mo: $20 / $10; Builder $100/mo: $17.50 / $9; Developer $300/mo: $15 / $8; Growth $1,500/mo: $12.50 / $7; **Enterprise "as low as $5" / "sub-$5"**. Yearly billing gives 2 months free. — [Inworld pricing](https://inworld.ai/pricing)
- Workspaces from Creator up, concurrency 5–500 (custom at Enterprise), and up to 100+ professional voice clones at Enterprise. **SLA, DPA and EU/India data residency are Enterprise-only.** Enterprise extras include price match, an account manager and a Slack channel. Multiple API keys, per-key usage and sub-accounts are not described on the pricing page. — [Inworld pricing](https://inworld.ai/pricing)
- Earlier 2026 pricing for TTS-1.5 was $15/1M (Mini) and $25/1M (Max), and an Oct 2026 repricing was reported. — [Inworld blog](https://inworld.ai/blog/introducing-inworld-tts-1-5); [texttolab](https://texttolab.com/blog/inworld-tts-review)

**Fish Audio: API and key features**
- API is billed pay-as-you-go, separately from creator subscriptions. Prices per 1M UTF-8 bytes: s3-pro **$15**, s2.1-pro and s2-pro $15, drama-3 $50 ($10 launch promo through Dec 14, 2026), and s3-pro-free $0 (fair-use limits). — [Fish Audio API pricing](https://docs.fish.audio/developer-guide/models-pricing/pricing-and-rate-limits)
- Concurrency tiers: PAYG 5; Starter $20/mo 10; Growth $100/mo 15; Scale $500/mo 50; Enterprise custom. Concurrency is "shared by all API keys on your account", so multiple keys exist but share limits. Sub-accounts and reseller use are not mentioned, and enterprise volume pricing is by request. — [Fish Audio API pricing](https://docs.fish.audio/developer-guide/models-pricing/pricing-and-rate-limits)
- Creator plans (Plus $11, Pro $75, Max $749/mo) include team seats (3 on Pro, 10 on Max). — [Fish Audio plans](https://fish.audio/plan/)

**CAMB.AI: API and key features (dubbing)**
- Plans: Free; Essentials $5; Pro $20; Premier $75; Advanced $250; **Expert $900/mo (1.35M credits, 150 API dubbing minutes, about 9.6M MARS-Flash API characters, API concurrency 30)**; Enterprise custom. Enterprise includes workspace analytics, unlimited workspaces and team members, MXF support, unlimited file size and duration, and highest queue priority. — [CAMB.AI pricing](https://camb.ai/pricing)
- **Startup Program: 33M characters of MARS TTS API credits plus direct engineering access** (eligibility reportedly under $5M raised). — [CAMB.AI pricing](https://camb.ai/pricing); [GitHub startup-credits issue](https://github.com/sourcey/startup-credits/issues/1649)
- SLA, sub-accounts, API key management, white-label and reseller terms are not published. — [CAMB.AI pricing](https://camb.ai/pricing)

**Deepgram Aura-2: API and key features**
- $0.030/1K characters ($30/1M) pay-as-you-go and $0.027/1K on Growth. Concurrency is per project (projects give a natural way to segment customers). — [Deepgram pricing](https://deepgram.com/pricing)

### Inferences
These are cost estimates computed from list prices, not quotes.
- **Cartesia**, Scale plan, 10M chars: $299 + 2M × $38 = **about $375/mo**. 25M chars: $299 + 17M × $38 = **about $945/mo**. Enterprise pricing is likely lower.
- **Inworld** Realtime TTS-2, On-Demand: 10M–25M chars = **$250–$625/mo**. TTS-2 Flash On-Demand: **$150–$375**. Enterprise at about $5/1M: **$50–$125**, the cheapest of the group.
- **Fish Audio** s3-pro at $15/1M bytes: English is about 1 byte per character, so **about $150–$375/mo**, plus $100–$500/mo for a concurrency tier. Non-Latin scripts use 2–3 bytes per character, which raises the cost for multilingual output.
- **Deepgram** Aura-2: **$270–$750/mo**.
- **Dubbing at 500–1,500 min/mo**: CAMB.AI's top self-serve plan includes only 150 API dubbing minutes, so XV Cinematiq's volume requires an Enterprise quote. Cartesia also lacks public dubbing pricing.
- **Sub-keys**: only Cartesia publicly documents per-key usage metering. For other vendors, XV Cinematiq would likely need to build its own metering proxy (one master key, with XV-issued customer keys and usage logging), or negotiate workspaces or projects as sub-accounts.

### Gaps
- No vendor's public docs confirm white-label rights, a reseller license, or contractual permission to resell API access to 100+ downstream customers. This must be asked in sales calls.
- Pricing for Rime, Smallest.ai, Resemble and Hume was not retrieved.
- Numeric SLA uptime figures were not found for any vendor. Inworld lists an SLA for Enterprise only; Cartesia lists none publicly.
- Startup programs: Cartesia's /startups page exists, but its terms were not retrieved. Inworld startup credits were not found.

## Q3: What is each provider's support reputation, and who publishes partner or sales contacts?

### Takeaway
Review-site data is thin for all of these API-first vendors. **Fish Audio's** Trustpilot score is about 3.5/5 on only 15 reviews, with complaints about refund responsiveness. **Cartesia** has a 4.3 rating on Capterra (14 reviews) and offers Discord support for free users, priority support on Scale and a shared Slack channel on Enterprise. **Inworld's** Enterprise tier includes an account manager and a Slack channel. All the main candidates publish a "Contact Sales" page. None publishes a named reseller or partner program.

### Cited Findings
- **Fish Audio**: Trustpilot TrustScore of about 3.5 on 15 reviews. Recent 1-star reviews cite slow or missing replies to refund requests, while others praise value. One G2 reviewer called it "a strong programmable voice engine but not a finished enterprise product." — [Trustpilot](https://www.trustpilot.com/review/fish.audio); [G2](https://www.g2.com/products/fish-audio)
- **Cartesia**: G2 says there are not enough reviews for insights. Capterra shows 4.3 from 14 reviews. Support channels reportedly include email/help desk, knowledge base and chat, with Discord for free users. — [G2 seller page](https://www.g2.com/sellers/cartesia); [Capterra](https://www.capterra.com/p/10050165/Cartesia/); [tooliverse](https://tooliverse.ai/tools/cartesia)
- **Cartesia tiers**: priority support on Scale; shared Slack channel, SSO, DPAs and BAAs, and security questionnaires on Enterprise. — [Cartesia pricing](https://cartesia.ai/pricing)
- **Inworld tiers**: Enterprise includes SLA, DPA, account manager, Slack channel and price match. — [Inworld pricing](https://inworld.ai/pricing)
- **CAMB.AI**: the startup program advertises "direct engineering access". It runs broadcast-grade deployments (live subtitling with Eurovision Sport/EBU at the 2026 Paralympics), which is evidence of enterprise delivery capacity. — [CAMB.AI pricing](https://camb.ai/pricing); [EBU](https://www.ebu.ch/news/2026/03/eurovision-sport-and-camb-ai-to-provide-live-and-on-demand-subtitling-for-milano-cortina-2026-paralympic-winter-games)

**Published sales and partner contacts**

| Company | Sales contact |
|---|---|
| Cartesia | Contact Sales form at [cartesia.ai/contact](https://cartesia.ai/contact) (linked from [pricing](https://cartesia.ai/pricing)) |
| Inworld | Contact sales at [inworld.ai/contact-sales](https://inworld.ai/contact-sales) (linked from [pricing](https://inworld.ai/pricing)) |
| Fish Audio | [fish.audio/contact-sales](https://fish.audio/contact-sales/) and support@fish.audio ([plans page](https://fish.audio/plan/)). Enterprise volume pricing "reach out to our team" ([docs](https://docs.fish.audio/developer-guide/models-pricing/pricing-and-rate-limits)) |
| CAMB.AI | [camb.ai/contact](https://camb.ai/contact); startup grants at [camb.ai/startup-grants](https://camb.ai/startup-grants) ([pricing](https://camb.ai/pricing)) |
| Deepgram | Sales via [deepgram.com/pricing](https://deepgram.com/pricing) |
| Rime, Smallest.ai, Resemble | Contact pages not verified in this research. Start from [rime.ai](https://www.rime.ai/resources/arcana-v3), smallest.ai and resemble.ai |

### Inferences
- Because the review data is sparse, support quality should be tested directly before signing. Open a pilot ticket, ask for a named account manager, and request a written SLA (uptime %, response times) and a deprecation-notice clause.
- The Enterprise tiers of Cartesia and Inworld both include shared Slack channels, the most practical support channel for a launching app.

### Gaps
- No Reddit or Discord sentiment analysis was performed.
- No dedicated partner or reseller program page was found for any vendor.
- No named partnership email addresses were found other than support@fish.audio.

## Q4: Top 3 ranking for XV Cinematiq (reseller/white-label TTS and dubbing partner)

### Takeaway
**1. Cartesia**: best combination of top-tier quality, the most funding among independents, and documented per-key usage metering, which fits 100+ sub-keys. **2. Inworld**: lowest cost at volume (as low as $5/1M characters at Enterprise), 200+ languages claimed, and an Enterprise SLA with an account manager. **3. Fish Audio**: strong 2026 growth ($52M seed, $21M ARR), the top open-weights model, $15/1M-byte API pricing and voice cloning, but weaker support reputation. For the **dubbing** workload, pair the chosen TTS vendor with **CAMB.AI** (a dubbing specialist with an API dubbing allowance, a 33M-character startup grant and broadcast credentials). An Enterprise quote is needed for 500–1,500 minutes per month.

### Cited Findings
- Cartesia: about $191M raised ([Netfigo](https://www.netfigo.com/startup/cartesia/)); Sonic 3.6 ranks near the top of the Artificial Analysis arena ([LeadWave](https://getleadwave.io/blog/best-ai-voice-generators)); per-key usage via `group_by` API key ([Cartesia docs](https://docs.cartesia.ai/api-reference/usage/credits)); Scale overage $38/1M credits and Enterprise Slack, DPA and SSO ([pricing](https://cartesia.ai/pricing)).
- Inworld: Enterprise TTS as low as $5/1M characters, SLA, account manager and 200+ languages ([Inworld pricing](https://inworld.ai/pricing)); TTS-1.5 launched Jan 2026 ([Inworld blog](https://inworld.ai/blog/introducing-inworld-tts-1-5)).
- Fish Audio: $52M seed and $21M ARR ([TechCrunch](https://techcrunch.com/2026/07/28/fish-audio-raises-50m-seed-to-build-ai-voice-models-for-creators-and-enterprises/)); s3-pro at $15/1M bytes and keys sharing account concurrency ([docs](https://docs.fish.audio/developer-guide/models-pricing/pricing-and-rate-limits)); Trustpilot about 3.5 ([Trustpilot](https://www.trustpilot.com/review/fish.audio)).
- CAMB.AI: Expert plan has 150 API dubbing min/mo, plus Enterprise and a 33M-character startup grant ([pricing](https://camb.ai/pricing)); $18.5M raised and EBU partnership ([EBU](https://www.ebu.ch/news/2026/03/eurovision-sport-and-camb-ai-to-provide-live-and-on-demand-subtitling-for-milano-cortina-2026-paralympic-winter-games)).
- Honorable mentions: Rime ($24M Series A, Jul 2026; enterprise voice-agent focus; [BusinessWire](https://www.businesswire.com/news/home/20260715773471/en/Rime-Raises-$24-Million-Series-A-to-Build-the-Worlds-First-Enterprise-Ready-Speech-to-Speech-Model)), Smallest.ai ($13M Series A; [SiliconANGLE](https://siliconangle.com/2026/07/30/smallest-ai-raises-13m-accelerate-development-asynchronous-voice-ai-architecture/)) and Deepgram Aura-2 ($30/1M chars; [Deepgram](https://deepgram.com/pricing)). Rime and Smallest are oriented to real-time voice agents and call centers more than cinematic narration or dubbing.

### Inferences
- **Cartesia is #1** because it is the only candidate whose public API already supports the sub-key model (many keys, per-key usage via Admin API, short-lived client tokens). It also has the deepest funding, making it less likely to fold like PlayHT or LMNT, and near-leaderboard-top quality. Estimated list cost at 10M–25M characters is about $375–$945/mo.
- **Inworld is #2** on economics and Enterprise support (SLA, account manager, Slack, price match). Its per-key and sub-account capability needs confirmation.
- **Fish Audio is #3** on growth momentum, quality and cost. Downsides are its weaker support track record and per-byte billing that inflates cost for non-Latin languages.
- Recommended architecture: put XV Cinematiq's own key-issuing and metering gateway in front of one or two vendors, so end-customer sub-keys never depend on a vendor's sub-account features. This also reduces lock-in given the 2025–2026 shutdowns.

### Gaps
- No vendor confirmed white-label or reseller licensing terms publicly. This is the critical open item for sales calls.
- Dubbing quality benchmarks (lip-sync, translation accuracy) for CAMB.AI versus alternatives were not found.
- Cartesia dubbing pricing and Inworld per-key usage APIs were not verified.
