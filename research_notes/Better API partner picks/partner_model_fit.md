# Partner model fit: which AI API companies suit a "customer-owned key" partnership with XV Cinematiq (as of Dec 2026)

Research date: 2026-12-13. Facts dated before 2026 are marked [older]. Commission and terms pages change often, so confirm every number with the vendor before signing. No contact emails are listed on purpose.

## Q1. Which providers offer OAuth or "connect your account" flows, partner APIs that create customer keys, affiliate or referral programs on API spend, reseller or white-label programs, or revenue share for apps?

### Takeaway
OpenRouter is the only surveyed provider with a documented "connect your account" flow, where the customer's own key is billed to the customer. It is OAuth PKCE, and since April 2026 the same key also covers video models. It pays apps no revenue share, and Stripe agreed to buy it in Aug 2026. The media-focused platforms are fal, Runware, WaveSpeedAI and Replicate. None of them showed a public OAuth or "create customer key" partner API. Their public referral programs are either missing or small: WaveSpeed pays 10% capped at $150 per customer, and Novita pays 10% for 180 days. A meaningful deal with any of them would have to be negotiated custom.

### Cited Findings
**OpenRouter (multi-model, LLM + video since Apr 2026)**
- OAuth PKCE: the app sends the user to OpenRouter's `/auth` URL with a callback, then exchanges the returned code at `/api/v1/auth/keys` for an API key tied to the user's account. Inference is billed to the user's own credits. — [OpenRouter OAuth PKCE docs](https://openrouter.ai/docs/use-cases/oauth-pkce); [OpenRouter OAuth guide](https://openrouter.ai/docs/guides/overview/auth/oauth)
- Management (provisioning) API keys can create keys in code with `POST /api/v1/keys`, including per-key spend `limit` and `expires_at`. These keys sit under the holder's own account or workspace, so they are a pooled-account tool, not customer-owned keys. — [OpenRouter provisioning API keys](https://openrouter.ai/docs/features/provisioning-api-keys); [Management API keys](https://openrouter.ai/docs/guides/overview/auth/management-api-keys)
- A video generation API launched in mid-April 2026: one key covers several video models (Sora 2, Veo 3.1 and Seedance were cited at launch), with submit, poll and download through `/api/v1/videos`. — [OpenRouter video generation announcement](https://openrouter.ai/blog/announcements/video-generation/); [OpenRouter video docs](https://openrouter.ai/docs/guides/overview/multimodal/video-generation); [KuCoin news flash](https://www.kucoin.com/news/flash/openrouter-launches-video-generation-api-integrating-sora-2-veo-3-1-seedance)
- App attribution (the `HTTP-Referer` header) gives an app rankings and analytics. No revenue-share or referral payout for app developers was found. — [OpenRouter app attribution](https://openrouter.ai/docs/app-attribution)
- BYOK (where the user brings their own upstream provider key to OpenRouter) costs 5% of the normal OpenRouter price. The first $25,000 a month of list-price spend is free on pay-as-you-go plans. — [OpenRouter BYOK guide](https://openrouter.ai/docs/guides/overview/byok)
- Third-party estimate: OpenRouter makes about 5% on top of inference spend. — [Sacra](https://sacra.com/c/openrouter/)

**fal.ai (multi-model media: video, image, voice)**
- No affiliate or commission program was found. fal runs a Startup Program that gives credits starting at $1,000 and rising as monthly spend passes $1,000 and then $2,500. Partner referral codes only move applicants up the review queue. — [fal startup program](https://fal.ai/startup-program)
- No public OAuth or customer-account API was found in this research. See Gaps.

**Runware ("one API for all AI": image, video, audio)**
- No affiliate or referral program was found. Runware has a Creator Program, which pays platform credits for featuring Runware in content, and a Grant Program of up to $30,000 in API credits for startups. The grant page lists partners including OpenArt, Higgsfield, Freepik, Envato and NightCafé. — [Runware creator program](https://runware.ai/creator-program); [Runware grant program](https://runware.ai/grant-program)
- A third-party coupon site says grant eligibility is pre-Series A startups, including bootstrapped teams. This is a lower-reliability source. — [JoinSecret](https://www.joinsecret.com/runware-ai)

**WaveSpeedAI (multi-model media)**
- Affiliate terms on the official page: "10% commission on every payment from the customers you refer, up to $150 per customer". The cap is reached at $1,500 of customer spend. Tracking runs on Tolt, and joining is open to anyone. — [WaveSpeed affiliate page](https://wavespeed.ai/static/affiliate)
- Sources disagree on the window. One search summary of the official page says new users' payments count "within their first 30 days", while the fetched English page gives no duration. FlexOffers lists 8% and a 0-day cookie. — [WaveSpeed affiliate (zh-TW)](https://wavespeed.ai/zh-TW/static/affiliate); contradicted by [FlexOffers listing](https://www.flexoffers.com/affiliate-programs/wavespeedai-affiliate-program/)
- No reseller, white-label or OAuth program is described. The page links to separate Enterprise and Creator sections. — [WaveSpeed affiliate page](https://wavespeed.ai/static/affiliate)

**Novita AI (multi-model, LLM + media)**
- Pays 10% of referred customers' *usage*, not their top-ups, for 180 days per referral. The cookie lasts 60 days and the payout threshold is $5. An "API integration partnership" exists with terms "agreed separately". — [Novita affiliate](https://novita.ai/affiliate)

**AI/ML API (aimlapi.com: says 400+ models including video, audio and voice under one key)**
- Aggregators advertise 30% commission with a 90-day cookie. A review checked on 9 Nov 2026 found the Rewardful portal reads "this affiliate program is no longer active" and points to a separate Partner Program for AI agent builders instead. — [Lasso listing](https://getlasso.co/affiliate/ai-ml-api/); [zplatform listing](https://zplatform.ai/ai-affiliate-programs/aiml-api-affiliate-program/); [Referly](https://www.referly.so/affiliate-programs/aiml-api/alternatives)

**ElevenLabs (voice specialist, for comparison)**
- Pays "up to 22% in commissions over 12 months from qualifying subscriptions" through PartnerStack. The page does not say whether pay-as-you-go API spend qualifies. — [ElevenLabs affiliate](https://elevenlabs.io/affiliate)

**Kie.ai (aggregator: Veo 3.1, Kling, Seedance, Wan)**
- Affiliate links exist (a third-party guide discloses them), but no terms were found. — [Bitdoze Kie.ai guide](https://www.bitdoze.com/kie-ai-video-generation/)

**Other reference points from media API vendors**
- Apiframe pays 30% of a referral's first five payments. PixVerse pays 30% recurring for 12 months on subscribers. — [Apiframe affiliates](https://apiframe.ai/affiliates); [PixVerse affiliate](https://pixverse.ai/affiliate)
- OpenAI and Anthropic have no public affiliate programs, per a dev.to comparison. The author discloses an affiliation with a different vendor, so weight it lightly. — [dev.to comparison](https://dev.to/coolflux/ai-api-affiliate-programs-compared-who-pays-the-most-215o)

### Inferences
- OpenRouter is the only vendor whose standard flow matches "customer owns the key, XV holds no pooled credits" without custom engineering: the customer clicks "Connect OpenRouter" and the app receives a key billed to them. The other vendors would need either a "paste your API key" step (customer signs up through XV's referral link, creates a key, pastes it into XV) or a custom partner API negotiated as part of the deal.
- The public programs pay too little to fund a 36-month partnership. WaveSpeed tops out at $150 per customer. Novita stops after 180 days. OpenRouter pays nothing. XV's margin would have to come from a negotiated agreement or from XV's own subscription price, not from standard affiliate programs.
- Neither OpenRouter nor Runware has a public referral program. In practice that means a custom deal is required, and it also means XV would be one of the first partners. That is an opening for a young vendor such as Runware.

### Gaps
- No documentation was found for an OAuth or "connect your account" flow, or a sub-account or customer-key API, at fal, Runware, WaveSpeed, Replicate or Together AI. Absence from search results does not prove absence; ask each vendor directly.
- Replicate's referral or partner status after the Cloudflare acquisition was not found.
- Together AI's partner program was not researched for lack of tool budget. One headline in passing reported a valuation "jump" to $3.3B [likely older], which does not point to a "young" partner.
- Whether OpenRouter carries text-to-speech or voice models under the same key as of Dec 2026 was not confirmed.
- Kie.ai's commission terms are unknown.

## Q2. Do multi-model platforms (one key for many voice and video models) fit better than single-model vendors? Funding, growth, service, pricing.

### Takeaway
Multi-model platforms fit better. The customer manages one key and one bill, and XV can swap models without asking customers to open new accounts. fal, Runware and WaveSpeed all already offer voice and video under one key. The "young, growing, gives XV leverage" requirement narrows the field: fal ($16B) and OpenRouter (Stripe) are now too large or captive to give a small app leverage. Runware ($50M Series A, ~$66M total) and WaveSpeed (angel stage, 2025) are the young candidates. Novita and AIML API are secondary options.

### Cited Findings
**Voice + video under one key**
- fal hosts ElevenLabs voice models: Eleven v3 at $0.10 per 1,000 characters, Turbo v2.5 at $0.05 per 1,000, plus speech-to-text, dubbing and more. It also hosts MiniMax Speech 2.8 HD and Turbo and voice cloning, all through one client. Switching TTS models is a one-line endpoint change. — [fal ElevenLabs page](https://fal.ai/elevenlabs); [fal TTS APIs](https://fal.ai/explore/text-to-speech-apis); [fal MiniMax Speech 2.8 Turbo](https://fal.ai/models/fal-ai/minimax/speech-2.8-turbo/api)
- Runware has one audio endpoint for speech, music and sound effects, priced pay-per-generation with no subscription. TTS models listed include ElevenLabs v3, Inworld TTS-1.5 and TTS-2, Fish Audio S2.1 Pro, xAI TTS, HeyGen Voice 1.0 and Gemini Flash TTS. There is no speech-to-text. — [Runware audio API](https://runware.ai/audio-generation-api); [Runware audio inference docs](https://runware.ai/docs/audio-inference/api-reference)
- WaveSpeed's site navigation lists an Audio Generator, text-to-speech, music generation and speech-to-text alongside video and image. — [WaveSpeed affiliate page (site nav)](https://wavespeed.ai/static/affiliate)
- AIML API says 400+ models (chat, image, video, audio, voice, 3D) are reachable through one key. — [zplatform listing](https://zplatform-ai.pages.dev/ai-affiliate-programs/aiml-api/)

**Funding and scale**
- fal raised a $1.3B Series F at a $16B valuation led by Bessemer (reported 3 Nov 2026). That doubled the $8B valuation from its April 2026 Series E (~$350M). Annualized revenue was reported at about $800M by Sept 2026, and the CEO said fal "had to rate limit" customers because demand outran compute. — [SiliconANGLE](https://siliconangle.com/2026/11/03/generative-media-inference-startup-fal-raises-1-3b-at-a-16b-valuation/); [Tech Funding News](https://techfundingnews.com/fal-1-3b-series-f-16b-valuation-ai-inference/); [CryptoBriefing](https://cryptobriefing.com/fal-raises-1-3b-16b-valuation-ai-inference/)
- fal's earlier round [older]: $140M led by Sequoia at a $4.5B valuation in Dec 2025. — [Bloomberg](https://www.bloomberg.com/news/articles/2025-12-09/sequoia-led-funding-vaults-ai-startup-fal-to-4-5-billion-valuation)
- Runware [older, latest round found]: $50M Series A led by Dawn Capital, with Comcast Ventures, Speedinvest, Insight Partners and a16z speedrun, on 11 Dec 2025. Total raised is about $66M ($3M Nov 2024, $13M seed Sept 2025). No 2026 equity round was found. 2026 news covers a European factory for building AI data centers, with production expected from Q1 2027. — [TechCrunch](https://techcrunch.com/2025/12/11/runware-raises-50m-series-a-from-dawn-capital-comcast-ventures-to-become-the-api-for-all-ai); [Runware blog](https://runware.ai/blog/runware-raises-50m-series-a-to-power-all-intelligent-applications); [tech.eu](https://tech.eu/2025/12/11/runware-nets-50m-series-a-for-one-api-for-all-ai-platform/)
- WaveSpeedAI [older]: a "multi-million dollar" angel round in April 2025, amount undisclosed. Founded 2025, based in Hangzhou, China. — [MarTech Series](https://martechseries.com/?p=376687); [Preqin](https://www.preqin.com/data/profile/asset/wavespeedai/736996)
- OpenRouter raised a $113M Series B led by CapitalG at about $1.3B (May 2026) and was processing 25T tokens a week across 400+ models. Stripe agreed to acquire it on 19 Aug 2026 for a reported $7B to $8B+. The founder says the name, product and roadmap continue. — [TechCrunch](https://techcrunch.com/2026/05/26/openrouter-more-than-doubles-valuation-to-1-3b-in-a-year); [Stripe newsroom](https://stripe.com/newsroom/news/stripe-agrees-to-acquire-openrouter); [Fortune](https://fortune.com/2026/08/16/stripe-7-billion-deal-ai-firm-openrouter-acquisition/); [SiliconANGLE](https://siliconangle.com/2026/08/19/stripe-buys-ai-model-router-openrouter-in-reported-7-5b-deal/)
- Replicate: Cloudflare announced the acquisition on 17 Nov 2025 [older]. Cloudflare's Q1 2026 10-Q accounts for it as a completed business combination. Replicate keeps its brand, and its 50,000+ models are being brought into Workers AI. — [Cloudflare press release](https://www.cloudflare.com/en-gb/press/press-releases/2025/cloudflare-to-acquire-replicate-to-build-the-most-seamless-ai-cloud-for-developers/); [Cloudflare 10-Q](https://www.sec.gov/Archives/edgar/data/0001477333/000147733326000038/cloud-20260331.htm)

### Inferences
- **Best fit for "young, growing, quality, will negotiate":**
  1. **Runware.** Recently funded, well-known investors, voice and video under one API, and already partners with creative apps (Higgsfield, Freepik, OpenArt). It has no public affiliate program, so a negotiated deal is the only route, and XV's offer to bring low-acquisition-cost customers is new value for them.
  2. **WaveSpeedAI.** Very young, has voice and video, and already pays affiliates. Its $150 cap makes the standard program weak, so XV would need to negotiate past it. Being China-based may raise data-residency and compliance questions for some US customers; that is an inference, not a finding.
  - Alternates: Novita (has a usage-based commission and a separate integration-partner track) and AIML API (broad catalog, but its affiliate program status is unclear).
- **fal:** top quality and catalog, but at $16B and with capacity problems that forced it to rate-limit customers, a small app has little leverage and may get low priority. Use it as a benchmark or fallback, not a "young partner".
- **OpenRouter:** the best technical fit for customer-owned keys (OAuth, and now video), but there is no revenue share, and Stripe ownership removes the "young, independent" leverage. It could still serve as XV's "Connect your account" option alongside a negotiated media partner.
- **Single-model vendors** (ElevenLabs for voice, or one video lab) would force customers to open two or more accounts and keys, which adds friction to XV's upgrade flow. Multi-model platforms reduce that to one account. They also hedge XV against any single model falling behind.

### Gaps
- No service-quality data (SLAs, support response times, uptime) was found for Runware, WaveSpeed or Novita. Ask for SLA terms and status-page history.
- Side-by-side current per-second video prices across platforms were not gathered.

## Q3. What do standard terms say about apps whose customers bring their own key (allowed? service-bureau limits?)

### Takeaway
No surveyed terms explicitly address apps whose customers bring their own provider key. fal's API Services Terms cover the opposite model, where the app owns the account: end users may use the platform through the app's product, but the app must not expose the APIs directly to end users, must bind end users to equally protective terms, and is liable for what end users do. With customer-owned keys, each customer is the provider's direct client under its terms. OpenRouter's OAuth flow is built for exactly this. No service-bureau clauses were found.

### Cited Findings
- fal API Services Terms §2.1: clients may "allow End Users to access and use the Company Platform through the Client Solution" but "will not expose any of the Services APIs directly to any End Users". §2.5: end users must agree to terms at least as protective, and "Client will be liable for any acts or omissions of End Users". §4.1: the terms last "as long as Client has access to the Services". The terms do not mention resale, sublicensing, service-bureau use, or end users' own keys. — [fal API Services Terms](https://fal.ai/legal/api-services)
- fal's general ToS grants a limited, non-sublicensable license for building integrations. Its Acceptable Use Policy says a platform that manages end-user accounts must make users accept fal's terms and AUP, apply legally required age-gating, and cooperate with enforcement. — [fal Terms](https://fal.ai/terms); [fal AUP](https://fal.ai/legal/acceptable-use-policy)
- OpenRouter's OAuth docs say to store the user's key securely in the browser or in the app's own database. Localhost apps do not appear in the marketplace or rankings. — [OpenRouter OAuth PKCE](https://openrouter.ai/docs/use-cases/oauth-pkce)

### Inferences
- With customer-owned keys, XV is not reselling. Each customer accepts the provider's ToS and AUP directly and is billed directly, which lowers XV's liability compared with fal's app-owns-the-account model. XV still holds those keys, so encrypted storage, scoped keys and revocation become the main obligations.
- XV should still get written confirmation from each partner that apps whose customers use their own keys are permitted, plus a security standard for storing keys. That confirmation belongs in the partnership agreement because the standard terms are silent.

### Gaps
- Runware, WaveSpeed, Novita and Replicate terms were not read clause by clause for resale or BYOK language.
- No explicit service-bureau clause was located at any vendor.

## Q4. Is a 36-month agreement realistic for a referral or partner deal, and what terms are typical (commission duration, rate locks, co-marketing)?

### Takeaway
A 36-month commission tail is above the norm. Benchmarks put referral commissions at 10–25% of first-year value, paid for 12–24 months, under agreements of one to two years that often auto-renew. The public AI API programs are shorter still: 30 days to 180 days, or 12 months at ElevenLabs. A 36-month term is achievable only as a negotiated strategic partnership in which XV commits volume or exclusivity in return. Fixed price locks for 36 months are unlikely because model prices fall quickly.

### Cited Findings
- Commission periods commonly run 6, 12 or 24 months, or lifetime. — [Partnero glossary](https://www.partnero.com/glossary/commission-period)
- B2B SaaS referral partners are commonly paid 10–25% of first-year contract value. Affiliate-style programs pay 20–50%, often recurring for 12–24 months. — [Refgrow](https://refgrow.com/blog/referral-fee-agreements); [PostAffiliatePro](https://www.postaffiliatepro.com/blog/saas-affiliate-commission-rates/); [Hamster Garage benchmarks](https://www.hamstergarage.com/article/saas-affiliate-commission-rates-benchmarks-formulas)
- Agreements may be short-term (one to two years) or open-ended until terminated. Counsel advises defining whether pending commissions survive termination. — [UpCounsel](https://www.upcounsel.com/saas-referral-agreement); [Ironclad](https://ironcladapp.com/journal/contracts/what-is-a-referral-agreement)
- A referral agreement covers named, negotiated introductions, while tracked-link programs use affiliate agreements. — [Refgrow](https://refgrow.com/blog/referral-fee-agreements)
- Durations in the AI API programs found: WaveSpeed 30 days with a $150 cap; Novita 180 days; ElevenLabs 12 months; Apiframe the first 5 payments; PixVerse 12 months. — [WaveSpeed](https://wavespeed.ai/static/affiliate); [Novita](https://novita.ai/affiliate); [ElevenLabs](https://elevenlabs.io/affiliate); [Apiframe](https://apiframe.ai/affiliates); [PixVerse](https://pixverse.ai/affiliate)
- fal's API Services Terms have no fixed term: they run as long as the client has access. The terms contain no price-change notice clause, though fal may update its materials and clients must adapt at their own cost. — [fal API Services Terms](https://fal.ai/legal/api-services)
- Credits are a common partner sweetener: Runware grants up to $30K, and fal's startup credits start at $1K. — [Runware grant](https://runware.ai/grant-program); [fal startup program](https://fal.ai/startup-program)

### Inferences (a realistic deal outline, not from any source)
- **Term:** a 36-month master agreement is realistic if it carries 12-month review points, termination for convenience on 60–90 days' notice, and auto-renewal. Vendors rarely commit to 36 months of fixed economics with an unproven app.
- **Commission:** ask for 10–20% of each referred customer's API spend for 24 months from that customer's signup, with a tail where commissions earned before termination survive it. A 36-month tail per customer is a stretch ask, best traded for volume tiers. Push vendors with low caps (WaveSpeed's $150) to remove the cap.
- **Price protection instead of a rate lock:** ask for price parity or most-favored-customer pricing for XV-referred customers, plus 30–90 days' notice of model deprecation or price increases. These are easier to win than a fixed rate.
- **What XV offers in return:** named-partner status, default or featured placement of the vendor's models, a minimum referred-spend target, and joint case studies.
- **Co-marketing to request:** listing in the partner showcase (Runware already lists apps such as Higgsfield and Freepik), early access to new models, launch-day announcements, and startup credits (Runware's grant) for XV's own testing.
- **Technical asks:** a customer-key or OAuth flow, or at least scoped, revocable keys with spend caps; webhooks; and usage reporting per referred customer so commissions can be audited.

### Gaps
- No public example was found of a 36-month referral or revenue-share agreement between an AI API vendor and an app.
- SaaStr-specific partnership benchmarks were not retrieved. The benchmark sources used here are mostly vendor blogs, so treat them as rough guides.
