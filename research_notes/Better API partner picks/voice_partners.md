# Voice / Audio AI API Partner Candidates for XV Cinematiq (as of 13 Dec 2026)

Scope: young, growing TTS / voice-cloning / dubbing API vendors that are NOT on the client's exclusion list (ElevenLabs, Cartesia, Fish Audio, CAMB.AI, Inworld, Resemble AI, PlayHT, LMNT, Hedra, Tavus, Synthesia, HeyGen, MiniMax, Pika, Kling, OpusClip). Partner model: each Creator Supreme customer holds their own vendor API key (BYOK). XV earns a margin or referral fee. Target is 2 partners on 36-month terms.

Recommended shortlist (ranked for this use case): 1) Smallest.ai, 2) Gradium, 3) Murf AI (Falcon 2), 4) async (Async Voice API), 5) Rime (conditional), plus watch-list: BreezeBlue/RESONIA, Speechify API (not young), Hume AI (weakened).

## Quality: benchmark position, languages, cloning

### Takeaway
Of the non-excluded vendors, Smallest.ai (Lightning V3.1 Pro, #9) has by far the best Artificial Analysis ranking among young startups. Murf Falcon 2 (#34), async (#38/#40), Gradium (#27/#30/#35) and Rime Coda v2 (#44) sit in the middle of the table. Most of the top 10 are excluded vendors or large companies (Alibaba, Google, StepFun, Speechify).

### Cited Findings
- Artificial Analysis TTS leaderboard (provider-voice ranking, © 2026, fetched 13 Dec 2026): #1 Qwen-Audio-3.1-TTS-Plus (Alibaba) 1355; #2 Eleven v4 Turbo 1346; #4 Fish Audio S3 Pro 1337; #6 Cartesia Sonic 3.6 1296; #7 Speechify Simba 3.5 1296 ($6.58/1M chars); **#9 Smallest.ai Lightning V3.1 Pro (Oct 2026) 1282, $19.50/1M**; #11 Inworld Realtime TTS-2 1275; **#16 BreezeBlue Breeze TTS 2 1230, $34/1M**; #21 Mistral Voxtral 3 1211; **#25 VUI Labs Luna 1183**; **#27 Gradium TTS (Oct 2026) 1177, $47.78/1M** (also #30 Sep 2026 1172, #35 Aug 2026 1155); **#34 Murf Falcon 2 1157, $10/1M** (#36 Falcon 2.1 1153); **#38 async Flash v1.5 1137, $10.10/1M**; **#40 async Pro v1.0 1134, $20.20/1M**; **#44 Rime Coda v2 1124, $50/1M**; **#70 Hume Octave 2 1061, $87.50/1M**; #83 Smallest.ai Lightning v3.1 (non-Pro) 1034; #96 Neuphonic 942 — [Artificial Analysis TTS Leaderboard](https://artificialanalysis.ai/text-to-speech/leaderboard)
- Smallest.ai: voice cloning from about 5 seconds of audio; 15 languages with mid-sentence language switching; Lightning V3/V3.1/V3.2 family. Company-reported MOS of 3.89, WER of 5.38%, and a ~76% naturalness win rate vs OpenAI gpt-4o-mini-tts — [CMSWire, 31 Jul 2026](https://www.cmswire.com/customer-experience/smallestai-lands-13m-series-a-for-voice-ai/)
- Smallest.ai's pricing FAQ says cloning runs on standard Lightning v3.1 from 5–15 s of audio, but its agent comparison table lists cloning as "No" for PAYG (the page contradicts itself). Professional voice clones are Enterprise-only — [Smallest.ai Pricing](https://smallest.ai/pricing)
- Gradium: "45+ accents across 15 languages"; standard clone from a 10-second sample; Pro voice clones need 30 min to a few hours of audio, cost 1M credits one-time, and are available on the M/L/Enterprise plans — [Gradium Pricing](https://gradium.ai/pricing)
- Rime: Coda v2 supports English, Spanish, Portuguese, French, German, Italian, Dutch, Japanese, Arabic and Hindi (313 voices). Mist v3 supports EN/FR/DE/ES (78 voices). **Voice cloning is Enterprise-only** — [Rime Pricing](https://www.rime.ai/pricing)
- Rime products: Prism (speech-to-speech), Coda and Mist (TTS); Coda V2 adds phoneme-level pronunciation control — [Rime Series A announcement](https://www.rime.ai/resources/rime-series-a-announcement)
- async: instant voice cloning is included on the self-serve Developer plan — [async pricing](https://async.com/async-voice-api/pricing)
- Murf Falcon: launched Nov 2025 with 55 ms model latency, 35+ languages and 11-region data residency. Falcon 2 has been public since 20 Aug 2026. An on-prem Falcon deployment was announced in Jul 2026 — [TNW, 19 Aug 2026](https://thenextweb.com/news/murf-ai-falcon-2-voice-model-elevenlabs-price); [Murf product updates](https://murf.ai/product-updates/all) (via search summary)
- BreezeBlue Breeze TTS 2: open-weight TTS (weights under a research/non-commercial license, code Apache-2.0). Outputs from BreezeBlue's hosted platform/API can be used commercially with an active paid subscription. The company behind it is RESONIA, INC. The vendor claims it is #1 among open-weight models on Artificial Analysis — [Hugging Face model card](https://huggingface.co/BreezeBlue/Breeze-TTS-2); [MindStudio blog](https://www.mindstudio.ai/blog/breeze-tts-2-open-weight-release)
- Speechify claims Simba 3.2 ranked #1 on Artificial Analysis as of July 2026 (vendor claim; Simba 3.5 is #7 today) — [Speechify blog](https://speechify.com/blog/best-text-to-speech-api-voice-quality-price/)

### Inferences
- For a cinematic video app, expressive narration plus cloning plus several languages matter most. On those, Smallest.ai (rank, 5 s cloning, 15 languages) and Gradium (15 languages, Pro clones) fit best. Murf Falcon 2 has the widest language list (35+) and a low price.
- Rime is a weak creative fit. Its cloning is Enterprise-only and its positioning is enterprise contact-center and regulated work.
- Artificial Analysis rankings move monthly (Gradium has three dated entries in four months). Any 36-month agreement should be tied to model updates rather than a single snapshot.

### Gaps
- TTS Arena (Hugging Face) standings for these vendors were not checked.
- No sourced dubbing-specific (video translation plus lip-sync) API from a young vendor emerged. See the dubbing gap under "Youth and growth".
- VUI Labs (Luna, #25) was not researched beyond its leaderboard position.

## Youth and growth: founding year, funding stage and amount, growth signals

### Takeaway
Smallest.ai (founded 2023, $13M Series A Jul 2026, ~60 staff) and Rime ($24M Series A Jul 2026) are true early-stage companies. Gradium is the youngest (founded Sep 2025) but heavily funded: more than $100M seed including NVIDIA, which lowers XV's leverage. Murf and async are small but not young (last disclosed rounds were in 2022 and 2024).

### Cited Findings
- **Smallest.ai**: founded 2023. $8M seed (Oct 2025, led by Sierra Ventures), then a **$13M Series A announced 31 Jul 2026** led by Seligman Ventures (with Sierra, 3one4, Better Capital and others). Total above $21M. Nearly 60 employees. CEO Sudarshan Kamath. SOC 2 Type 2, GDPR, HIPAA, ISO 27001, PCI. Hardware partnership with Tenstorrent (May 2026) — [CMSWire](https://www.cmswire.com/customer-experience/smallestai-lands-13m-series-a-for-voice-ai/)
- **Rime**: **$24M Series A on 15 Jul 2026** led by M13, with Corazon Capital, Unusual Ventures, Cadenza Ventures and Twilio Ventures. CEO and co-founder Lily Clifford. The company says it powers voice apps for "many Fortune 500 companies" (unquantified) — [Rime announcement](https://www.rime.ai/resources/rime-series-a-announcement); [Yahoo Finance](https://finance.yahoo.com/technology/ai/articles/rime-raises-24-million-series-133000471.html)
- **Gradium**: Paris; a spin-out from the non-profit Kyutai lab, founded Sep 2025. $70M seed in Dec 2025 (led by FirstMark and Eurazeo). Seed extension of about $30M on 8 Jul 2026 adding NVIDIA, taking the seed past $100M. Opening a San Francisco office — [TechCrunch, 2 Dec 2025](https://techcrunch.com/2025/12/02/paris-based-ai-voice-startup-gradium-nabs-70m-seed); [Sifted](https://sifted.eu/articles/gradium-nvidia-30m-extension-seed); [Gradium blog](https://gradium.ai/blog/gradium-100-million-funding-nvidia). Dealroom lists a $280M valuation for Dec 2025 (aggregator, unconfirmed) — [Dealroom](https://dealroom.co/companies/gradium-3/)
- **async**: CB Insights reports $22.45M raised over 6 rounds, the latest a $13.5M Series A on 1 Feb 2024. A second CB Insights page says $23.5M, so the figures conflict. The technology is linked to Podcastle (aggregator data; no primary announcement found) — [CB Insights](https://www.cbinsights.com/company/podcastle/financials)
- **Murf AI** (Bengaluru): last documented round is a $10M Series A in Sep 2022 (led by Matrix Partners India / Z47), about $11.5M total. A Stork listing claiming a Mar 2026 round looks like an error. Growth signals are product launches: Falcon (Nov 2025), Falcon 2 (Aug 2026) and on-prem (Jul 2026) — [TechCrunch 2022](https://techcrunch.com/2022/09/20/synthetic-speech-startup-murf-lends-a-voice-to-content-creators-of-all-sizes); [TNW Aug 2026](https://thenextweb.com/news/murf-ai-falcon-2-voice-model-elevenlabs-price)
- **Hume AI**: in Jan 2026, CEO Alan Cowen and several top engineers joined Google DeepMind under a licensing deal that gives Google a "non-exclusive right to certain technologies". The new CEO is Andrew Ettinger. The company continues to operate — [TechCrunch, 22 Jan 2026](https://techcrunch.com/2026/01/22/google-reportedly-snags-up-team-behind-ai-voice-startup-hume-ai)
- **Speechify** is not a young company. Its API (Simba) is a newer line of business on top of an established consumer reader app; the API is billed separately — [Speechify blog](https://speechify.com/blog/evaluating-cost-text-to-speech-apis/)
- Dubbing: young dubbing-API vendors found include Dubformer (Amsterdam, $3.6M seed in Mar 2025, platform plus API for creators and studios) and Deepdub ($20M Series A, date unconfirmed). No dubbing round clearly dated 2026 was found — [Axios, Mar 2025](https://www.axios.com/pro/media-deals/2025/03/04/ai-dubbing-firm-dubformer-raises-seed-round); [TechCrunch on Deepdub](https://techcrunch.com/?p=2269557)

### Inferences
- The best "young and growing, but not too big" profile belongs to Smallest.ai: about 3 years old, just past its Series A, moving from enterprise agents toward developers. XV would be a meaningful creator-channel customer for it.
- Gradium is young but over-capitalised (more than $100M). It is unlikely to concede much leverage, though it is unlikely to fail within 36 months.
- Murf's small capital base means it may value a distribution partner, but it does not meet "young" (operating since about 2020; the founding year was not verified this session).
- Hume carries continuity risk for a 36-month term after its core team left for Google.

### Gaps
- Rime's and Murf's founding years were not confirmed from primary sources this session.
- No revenue or ARR figures were found for any candidate.
- Funding details for BreezeBlue/RESONIA and VUI Labs were not found.

## Partnership fit: partner/affiliate programs, BYOK self-signup, sub-accounts, white-label, resale terms

### Takeaway
Only Murf publishes a documented affiliate program: 20% recurring for up to 24 months via PartnerStack, plus a Global Reseller Program. Smallest.ai and Gradium offer startup credit programs, and Smallest.ai's includes co-marketing and "partner intros". All five shortlisted vendors allow self-serve signup with a personal API key, which suits XV's BYOK model. No vendor publicly documents per-customer sub-accounts or a referral payout for API customers, so these terms would have to be negotiated.

### Cited Findings
- **Murf affiliate program**: 20% commission on paid-plan signups, recurring "for as long as 24 months". 90-day cookie window. Monthly payouts via PartnerStack (PayPal/Stripe). Open to anyone. No discounts are offered to referred users. The footer also links a Global Reseller Program and a Partnership Program (terms not shown). Signup: https://murfai.partnerstack.com/?group=affiliatepartners20. General support: support@murf.ai — [Murf affiliate page](https://murf.ai/affiliate-program)
- **Smallest.ai Startup Grants**: $10,000 in credits per selected startup ($500K program total), usable for up to 6 months. Scale-tier API access, high concurrency and early model access. Featured "Built With" showcase placement, co-marketing, **partner intros** and developer onboarding. Eligibility: voice must be core to the product, 20 or fewer employees. Apply at smallest.ai/grants-application — [Smallest.ai Grants](https://smallest.ai/grants)
- **Smallest.ai Enterprise** lists "custom branding" and custom integration. The PAYG self-serve tier exists (450M chars/month cap, 15 concurrent TTS streams) — [Smallest.ai Pricing](https://smallest.ai/pricing)
- **Gradium Startup Program**: 6 months of the M plan free (54M credits, about $2,000+, about 1,200 TTS hours). Priority technical support and direct access to engineering. Eligibility: Seed or Series A raised, fewer than 25 employees, voice core to the product, clear monetization. "Other grant options" exist for faster-scaling businesses. No partner, reseller or white-label program is mentioned — [Gradium Startups](https://gradium.ai/startups)
- Gradium self-serve tiers start at Free and XS ($8/mo). Paid overage is the plan rate plus 15%, with an optional monthly spend cap. Zero data retention from XS; EU/US data residency from S — [Gradium Pricing](https://gradium.ai/pricing)
- **async** offers "special pricing" for qualified startups, education and non-profits, plus a self-serve Developer plan (free $0.10 credit, top-ups from $1). No partner or affiliate program is listed — [async pricing](https://async.com/async-voice-api/pricing)
- **Rime** has a self-serve Free plan ($50 of usage/month, no card) and Flex PAYG. No startup or partner program is listed. Twilio Ventures is an investor (not a reseller relationship) — [Rime Pricing](https://www.rime.ai/pricing); [Rime announcement](https://www.rime.ai/resources/rime-series-a-announcement)
- Smallest.ai's CMSWire coverage describes no partner program (only the Tenstorrent hardware partnership) — [CMSWire](https://www.cmswire.com/customer-experience/smallestai-lands-13m-series-a-for-voice-ai/)

### Inferences
- In the BYOK model, each XV customer signs up on the vendor's self-serve tier (PAYG/Free/XS), which every shortlisted vendor supports. XV's revenue then depends on a negotiated referral or rev-share, or on an affiliate link. Murf already has the machinery (PartnerStack, 20%/24 months), but its affiliate program is aimed at Murf Studio plan signups. Whether it covers Falcon API usage must be confirmed.
- Smallest.ai's offer of co-marketing and partner intros, plus Enterprise "custom branding", suggests it is the most likely to agree to a creator-channel partnership. A 36-month term would need to be custom-negotiated.
- A Gradium spend cap per account (available on paid plans) is useful for BYOK customers worried about runaway costs.

### Gaps
- No vendor's Terms of Service were verified for resale, service-bureau use or BYOK clauses. Gradium's /terms returned 404. This must be checked before signing.
- No public sub-account or per-key usage-reporting API was found for any candidate.
- Murf's Reseller Program terms and whether the affiliate program covers API usage were not retrieved.
- No referral-fee or rev-share programs for API customers were found at Smallest.ai, Gradium, Rime or async.

## Service: support channels, SLA, account management, reviews

### Takeaway
Self-serve tiers get only email or community support across the board. SLAs and dedicated engineers are Enterprise-only (Smallest.ai 99.99% SLA; async under 1 h response; Rime SLA plus Forward Deployed Engineer). Review evidence is thin. Smallest.ai has a small, very positive G2 base that praises 24/7 support.

### Cited Findings
- Smallest.ai: PAYG gets email and community support with no SLA. Enterprise gets a **99.99% SLA**, priority support, prompt-engineering support and dedicated forward-deployed engineers — [Smallest.ai Pricing](https://smallest.ai/pricing)
- Smallest.ai on G2: 4.9/5 from 7 reviews, with users praising 24/7 customer support (other snapshots show 4.7/5 from 30, so counts vary) — [G2 smallest.ai](https://www.g2.com/products/smallest-ai/reviews)
- Gradium startup grantees get priority technical support and direct engineering access. The pricing page does not state SLAs — [Gradium Startups](https://gradium.ai/startups); [Gradium Pricing](https://gradium.ai/pricing). G2-attributed reviews dated late 2026 on AWS Marketplace are few but positive — [AWS Marketplace](https://aws.amazon.com/marketplace/reviews/reviews-list/prodview-jjbvzxqmhrdiw)
- Rime: Free gets docs and community; Flex/Scale get email; Enterprise gets an SLA, Forward Deployed Engineer and Linguist, HIPAA BAA and SOC 2 Type II — [Rime Pricing](https://www.rime.ai/pricing). G2 shows 0 reviews for Rime — [G2 Rime](https://www.g2.com/sellers/rime)
- async: Developer gets docs and community. Enterprise gets dedicated technical support (under 1 hour response), SOC 2 and SLA guarantees (no specifics) — [async pricing](https://async.com/async-voice-api/pricing)
- Hume: an aggregator reports 99.53% uptime May–Aug 2026 (unverified against Hume's status page) — [Contrary Research](https://research.contrary.com/report/hume-ai) (via search summary)

### Inferences
- For XV's BYOK customers on self-serve tiers, support will default to email or community unless the partner agreement includes a support escalation path for XV-referred accounts. This should be a negotiated term.

### Gaps
- No Trustpilot data was gathered. G2 data is sparse for all candidates.
- No public uptime or status history was verified for Smallest.ai, Gradium, Rime, async or Murf.

## Pricing and contacts

### Takeaway
For per-1M-character costs, async ($10.10/$20.20 per Artificial Analysis; $0.50–$1.00 per audio-hour on its own page) and Murf Falcon ($10) are cheapest. Smallest.ai is about $17.50–$19.50. Gradium is about $30–$33 on its plans ($47.78 listed on Artificial Analysis). Rime is about $40–$50 (per-minute billing). None of the vendors publishes a sales email; all use web forms.

### Cited Findings
- **Smallest.ai**: Lightning TTS V3.1 about $0.175 per 10K chars (= $17.50/1M); V3.1 Pro about $0.195 per 10K chars (= $19.50/1M). Enterprise is custom. Contact: smallest.ai/book-a-demo (no email listed) — [Smallest.ai Pricing](https://smallest.ai/pricing)
- **Gradium**: Free $0 (20k credits); XS $8/mo (180k); S $33/mo (1M); M $249/mo (8M); L $667/mo (22M); Enterprise custom. 1 credit = 1 TTS character (about 45k chars/hour). That works out to roughly $33/1M on S and $30/1M on L. Contact: gradium.ai/contact?subject=Sales (no email listed) — [Gradium Pricing](https://gradium.ai/pricing). Artificial Analysis lists $47.78/1M, which conflicts with the plan math — [Artificial Analysis](https://artificialanalysis.ai/text-to-speech/leaderboard)
- **Rime**: Flex PAYG Coda v2 $0.050/min, Mist v3 $0.030/min, Prism $0.080/min. Scale $100/mo with about 20% lower rates (Coda v2 $0.040/min). About 1,000 chars/min, so roughly $40–$50/1M for Coda v2. Contact: rime.ai/demo ("Schedule a call") — [Rime Pricing](https://www.rime.ai/pricing)
- **async**: TTS Flash $0.50/hour and TTS Pro $1.00/hour of generated audio. STT $0.50/hour. Cloning included. A fal.ai listing bills Pro at $0.01 per 1K chars instead. Contact: https://async.com/sales — [async pricing](https://async.com/async-voice-api/pricing); [async docs billing](https://docs.async.com/billing-pricing-2243956m0)
- **Murf Falcon**: about $0.01/minute headline pricing; $10/1M chars per Artificial Analysis. Affiliate signup via PartnerStack; support@murf.ai is the general support address — [TNW](https://thenextweb.com/news/murf-ai-falcon-2-voice-model-elevenlabs-price); [Artificial Analysis](https://artificialanalysis.ai/text-to-speech/leaderboard); [Murf affiliate page](https://murf.ai/affiliate-program)
- **Speechify API** (reference only, not young): Simba 3.0/3.2 at $10/$8/$6 per 1M chars on Starter/Pro/Scale. Simba 3.5 pricing conflicts across sources ($10–$20/1M). The developer platform is speechify.ai — [usagepricing.com](https://www.usagepricing.com/blueprint/speechify); [Cekura](https://www.cekura.ai/blogs/speechify-api-benchmark)
- **BreezeBlue**: listed via Stream at $15.98/1M chars (Artificial Analysis lists $34/1M). Commercial weight deployment needs written authorization from RESONIA, INC. — [Stream](https://getstream.io/agents/with/breeze/); [Hugging Face](https://huggingface.co/BreezeBlue/Breeze-TTS-2)

### Inferences
- Shortlist summary for the report writer:
  1. **Smallest.ai**: best quality-to-youth ratio (AA #9, founded 2023, Series A Jul 2026, $21M total). 5 s cloning, 15 languages, $19.50/1M, 99.99% Enterprise SLA, $10K startup grants with co-marketing. Strongest overall pick.
  2. **Gradium**: newest (Sep 2025), strong research pedigree (Kyutai), 15 languages and Pro clones, plan-based spend caps, startup program. Has more than $100M, so XV has less leverage. Quality is mid-table (#27).
  3. **Murf AI (Falcon 2)**: cheap ($10/1M), 35+ languages, AA #34. Only vendor with a live 20% recurring affiliate program plus a reseller program, which is the easiest route to XV earning referral revenue. Not "young" (last raise 2022).
  4. **async**: lowest cost ($0.50–$1/hour), cloning included, AA #38/#40, startup pricing. Thin public company info and funding dated 2024.
  5. **Rime** (conditional): fresh Series A, but cloning is Enterprise-only and the focus is contact centers. A weaker fit for a creator video studio.
  - Watch-list: BreezeBlue/RESONIA (AA #16, open weights, little company info); Speechify API (AA #7, cheapest at the top end, but not young); Hume AI (team departed to Google, AA #70).
- Recommended pair for 36-month deals: Smallest.ai (primary, quality and service) plus Murf Falcon or Gradium (secondary). Pick Murf for referral economics and languages, or Gradium for longevity and data residency.

### Gaps
- No contact emails were verified for sales at any candidate. All use web forms (listed above). Per the constraints, no emails were invented.
- Dubbing-specific pricing (per minute of translated video) was not found for young vendors (Dubformer, Deepdub not priced).
- Enterprise and volume rates for 36-month commitments are not public for any candidate.
