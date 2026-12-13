# Video AI API partner candidates for XV Cinematiq (as of 13 Dec 2026)

Scope: young, growing video AI API providers (avatars/talking heads, lip-sync, text/image-to-video) suited to a 36-month partnership in which each paying XV customer holds their own API key. Excluded because XV already contacted or ruled them out: HeyGen, Synthesia, D-ID, Hedra, Tavus, sync., Runway, Luma, Pika, Kling, MiniMax/Hailuo, Captions/Mirage, OpusClip, Lightricks LTX, Creatify.

Proposed shortlist (details under each question below):
1. **AKOOL** (avatars, lip-sync, face swap, translation, streaming avatars). Best overall fit. Founded 2022 and largely bootstrapped. It has formal Technology, Startup, Agency and Affiliate partner programs.
2. **VEED, Fabric 1.0 and Lip Sync 2.0 APIs** (talking image-to-video and lip-sync). Public per-second pricing, an official affiliate program and a modest funding base. Founded 2018, so it is older than the others.
3. **Argil** (avatar clones and a video agent). The youngest and smallest option (YC, about €4.9M raised), so XV would have the most leverage. It is also the riskiest.
4. **Sand.ai, MAGI-2** (text/image-to-video). Founded January 2024. Its model ranks in the top 10 on Artificial Analysis at $4.80/min. It is based in Beijing, which brings compliance risk.
5. **Sapiens AI, Agnes Video** (text/image-to-video with audio). Ranked #1 on Artificial Analysis text-to-video with audio in Dec 2026 at $4.80/min. Very little is known about the company.
6. **Magic Hour** (YC W24; a multi-model API with lip-sync and talking photo). It resells other labs' models, so it suits XV as a "one key, many models" partner rather than as a model owner.

Watchlist, not shortlisted: Lemon Slice (real-time only, the same mismatch as Tavus), Pruna AI P-Video (cheap and fast, thin funding), PixVerse (young but now valued above $2B), Video Rebirth Hyperflow (API "coming soon").

---

## Quality: model quality signals, avatar realism, lip-sync, languages

### Takeaway
On text/image-to-video, the Artificial Analysis (AA) arena in Dec 2026 puts two young, non-excluded labs near the top: Sapiens AI (Agnes Video 3.0 Preview, #1) and Sand.ai (MAGI-2, #10), both at $4.80/min. Neither AA nor any other independent leaderboard covers avatar or talking-head realism. Avatar quality for AKOOL, VEED Fabric and Argil is supported only by vendor claims and reviews, so XV needs to test them side by side.

### Cited Findings
- AA Text-to-Video leaderboard (AA-Video-T2V v2.1, with audio). The page has no as-of date, but it lists Dec 2026 releases and "8 models added in the last 30 days". Relevant ranks: #1 Agnes Video 3.0 Preview (Sapiens AI), Elo 1173, Dec 2026, $4.80/min API; #2 Utopai X (Utopai Studios), 1172, no API; #6 Hyperflow H3 (Video Rebirth), 1155, API "coming soon"; #10 MAGI-2 (Sand.ai), 1148, Nov 2026, $4.80/min; #12 HeyGen Video 1, 1147, $2.40/min (excluded vendor, listed for reference); #16 SkyReels V4 (Skywork AI), 1133, $21.00/min; #17 P-Video-2-Pro (Pruna AI), 1126, $5.70/min; #21 Agnes-Video-2.5 (Sapiens AI), 1068, $2.40/min; #24 PixVerse V6 Max, 1042, $7.47/min. Big-lab references: Wan 3.0 (Alibaba) #3 at $12.00/min; MiniMax H3 #5 at $4.80/min; Seedance 2.5 #7 at $34.12/min. — [Artificial Analysis T2V leaderboard](https://artificialanalysis.ai/video/leaderboard/text-to-video)
- An earlier AA image-to-video snapshot put Seedance 2.0 first (Elo 1191), ahead of MiniMax H3 (1184) and Gemini Omni Flash (1182). It is older than the T2V page above. — [AA I2V leaderboard](https://artificialanalysis.ai/video/leaderboard/image-to-video)
- AA has no talking-avatar or lip-sync leaderboard. The nearest independent ranking is OpenArt Arena's lip-sync board (24 Sep 2026), led by Seedance 2.5 (1,123), Seedance 2.0 (1,060) and Seedance 2.0 Mini (1,054). The arena warns that its scores show relative standing only. — [OpenArt Arena lip-sync ranking](https://openart.ai/blog/openart-arena-lip-sync-ranking/)
- VEED Fabric 1.0 is VEED's own image-to-video "talking" model (one photo plus audio produces a talking video). VEED markets it as the "world's first-ever AI talking video model". This is a vendor claim. — [VEED Fabric 1.0 API launch](https://www.veed.io/learn/fabric-1-0-api); VEED's comparison of itself with other lip-sync models is vendor-authored — [VEED best lip-sync API](https://www.veed.io/learn/best-lipsync-api)
- VEED Fabric is also listed on fal.ai, which suggests third-party developers use it. — [fal.ai VEED Fabric](https://fal.ai/models/fal-ai/veed/fabric)
- AKOOL's API covers talking avatars (1080p and 4K), streaming (real-time) avatars, talking photo, lip-sync, video translation, image and video face swap, voice generation and voice changing. — [AKOOL API pricing](https://www.akool.com/api-pricing)
- AKOOL says its AI avatars have been used by Coca-Cola, Amazon, Google and Nvidia (via press coverage). — [Benzinga](https://www.benzinga.com/news/topics/25/08/47174894/coca-cola-amazon-google-and-nvidia-have-used-this-startups-ai-avatars-inside-jeff-lus-40m-rise-to-ame)
- Argil now describes itself as a video agent that "writes, generates, and edits videos (ads, explainers, news videos, short films, music videos)". Its MCP docs show avatar speech in other languages (for example French). — [Argil docs](https://docs.argil.ai/)
- The YouTuber Kwebbelkop uses Argil's API for his AI clone and reportedly generates about 1,000 shorts a month. This figure is secondhand. — [Tech Funding News](https://techfundingnews.com/argil-taps-e4-9m-funding-meet-the-ai-video-engine-backed-by-top-youtuber-kwebbelkop-and-mistral-ai-cofounder/)
- Sand.ai released MAGI-2 Preview in August 2026 as open weights: a 114B-parameter mixture-of-experts model with about 6B active parameters, published with inference code and a technical report. — [ARR Club](https://www.arr.club/sand-ai/sand-ai-raised-200m-series-a-unicorn-vidmuse-10m-arr)
- The Agnes Video family offers text-to-video and image-to-video with synchronized audio. No avatar product is mentioned. — [WaveSpeed: What is Agnes AI (22 Jun 2026)](https://wavespeed.ai/blog/posts/what-is-agnes-ai/)
- Magic Hour's API offers text-to-video, image-to-video, talking photo, lip-sync and face swap. It also serves third-party models: Veo 3.1, Seedance, Kling 3.0, MiniMax H3, Wan, LTX-2.5 and Flux. — [Magic Hour API](https://magichour.ai/api)

### Inferences
- For cinematic text/image-to-video quality per dollar, Agnes Video 3.0 and MAGI-2 currently match or beat MiniMax H3 at the same $4.80/min. Both are young, non-excluded labs.
- XV probably needs two partners covering different jobs: one avatar/lip-sync partner (AKOOL or VEED, with Argil as a leverage play) and one generative-video partner (Sand.ai or Sapiens AI, with Magic Hour as a multi-model fallback).
- Because no independent avatar benchmark exists, XV should run a blind test before signing: the same script and photo through AKOOL Talking Avatar, AKOOL Talking Photo, VEED Fabric and Argil, scored on lip-sync accuracy, identity drift and multilingual output.

### Gaps
- No independent quality ranking for AKOOL, Argil or VEED Fabric avatars and lip-sync. No language counts were confirmed for any avatar vendor in this pass.
- Sapiens AI's own docs did not load. Agnes model details come from third-party listings.
- The AA leaderboard page shows no explicit as-of date. Rankings move monthly.

---

## Youth and growth: founding year, funding (2025-2026), growth signals

### Takeaway
All six shortlisted firms are young (founded 2022-2024), except VEED (2018), which has raised modestly. Funding ranges from bootstrapped or small (AKOOL, Argil, Magic Hour) to unicorn (Sand.ai, more than $1B after Nov 2026). The bootstrapped or small firms leave XV the most leverage. The unicorn has the most runway but gives XV less leverage.

### Cited Findings
- **AKOOL:** founded 2022 in Palo Alto by Jiajun "Jeff" Lu (it began as a 2020 side project). In a July 2026 interview, Lu put revenue at about $25M for 2025 (up from $12-13M in 2024) and expected about $60M in 2026, describing that as revenue, not ARR. — [Latka founder interview 2026](https://getlatka.com/companies/akool.com/interviews/akool-jeff-lu-2026). An earlier AKOOL press release (Nov 2024) claimed "$40M in invoiced ARR". — [BusinessWire](https://www.businesswire.com/news/home/20241112319659/en/AKOOL-Achieves-%2440M-in-Invoiced-ARR-Accelerating-Growth-in-AI-Driven-Content-Creation-for-Diverse-Industries). These revenue claims conflict and have not been audited.
- AKOOL's funding is unclear. CB Insights shows only $250K across two rounds, the latest a Sep 2023 convertible note ([CB Insights](https://www.cbinsights.com/company/akool)), while Latka lists $10M. In other words, the company is mostly bootstrapped.
- AKOOL co-presented work with Microsoft in Nov 2025 ("Breaking bottlenecks: how AKOOL and Microsoft are shaping the future of AI video"). — [Microsoft blog](https://blogs.microsoft.com/bayarea/2025/11/20/breaking-bottlenecks-how-akool-and-microsoft-are-shaping-the-future-of-ai-video/)
- **VEED:** launched in 2018 and bootstrapped until early 2022, when it raised a $35M round (Sequoia). Sacra puts total funding at about $35M. No 2026 round was found. — [Sacra](https://sacra.com/c/veed); [Sequoia](https://sequoiacap.com/companies/veed)
- VEED's API business reportedly grew from "about a million dollars in January to over 7 million this April". The quote is unattributed, undated and from an aggregator, so it is weak evidence. — [Starter Story](https://www.starterstory.com/businesses/veed-673208/monetization)
- **Argil:** a YC company (Paris) that raised €4.9M in combined pre-seed and seed funding in Nov 2024, led by EQT Ventures with Kwebbelkop participating. A €1M pre-seed from Seedcamp and Axeleo came earlier. No 2025-2026 round was found. — [Tech Funding News](https://techfundingnews.com/argil-taps-e4-9m-funding-meet-the-ai-video-engine-backed-by-top-youtuber-kwebbelkop-and-mistral-ai-cofounder/); [YC profile](https://www.ycombinator.com/companies/argil)
- **Sand.ai:** founded January 2024 in Beijing by Cao Yue, a former Microsoft Research Asia researcher and co-author of Swin Transformer. On 5 Nov 2026 it raised a $200M Series A+ at a valuation above $1B, co-led by CoStone Capital and Wangsu Science & Technology. It was the company's third raise of 2026, for about $300M across the year. Its consumer product VidMuse passed $10M ARR within two months of its January launch. — [ARR Club](https://www.arr.club/sand-ai/sand-ai-raised-200m-series-a-unicorn-vidmuse-10m-arr); [TechNode Global](https://technode.global/2026/11/06/sand-ai-series-a-funding/?amp=1); [Dealroom](https://dealroom.co/news/169818-sand-ai-raises-200m-series-a-extension-joins-unicorn-ranks/)
- **Sapiens AI (Agnes):** a Singapore-based "venture-funded startup". Its founding year, founders and funding were not disclosed in any source found. — [WaveSpeed](https://wavespeed.ai/blog/posts/what-is-agnes-ai/)
- **Magic Hour:** YC Winter 2024 and founded in 2023. Its YC profile lists a team size of 2, which may be out of date. — [YC Magic Hour](https://ycombinator.com/companies/magic-hour)
- **Watchlist firms:**
  - Lemon Slice: $10.5M seed in Dec 2025 from YC and Matrix. — [TechCrunch](https://techcrunch.com/2025/12/23/lemon-slice-nabs-10-5m-from-yc-and-matrix-to-build-out-its-digital-avatar-tech/)
  - Pruna AI: $6.5M across two rounds, the latest a seed round in Nov 2024 led by EQT Ventures. — [CB Insights](https://www.cbinsights.com/company/pruna-ai/financials)
  - PixVerse: founded 2023 in Singapore. It raised a $439M Series C (closed Jul 2026), is valued above $2B, and has more than 150M registered and 15M monthly active users. — [TechCrunch](https://techcrunch.com/2026/07/13/video-generation-startup-pixverse-raises-439m-valuation-soars-past-2b/)

### Inferences
- **Best leverage:** AKOOL (profitable-looking, mostly bootstrapped, about $25M growing to an expected $60M), Argil (tiny) and Magic Hour (tiny). These firms are most likely to value a 36-month channel partner and to accept negotiated terms.
- **Least leverage among the shortlist:** Sand.ai, freshly a unicorn with a large consumer product of its own. PixVerse, now worth more than $2B, has moved past "young and hungry" and has been left off the shortlist for that reason.
- **Concentration risk:** Argil and Magic Hour are small enough that a 36-month agreement should include continuity protections (termination-for-convenience notice, data-export rights, and a change-of-control clause).

### Gaps
- No primary source confirmed AKOOL's institutional funding or its 2026 revenue.
- Sapiens AI's corporate details are unknown.
- Argil's founding year was not captured from its own site. No source in this pass confirmed whether Argil raised in 2025-2026.

---

## Partnership fit: partner programs, customer-held keys, sub-accounts, white-label, resale terms

### Takeaway
AKOOL is the only shortlisted vendor with a formal, multi-track partner program: Technology Partners (API integration), a Startup Partner track with "revenue opportunities" and "reseller commission", Agency Partners, and an Affiliate program. VEED has an official affiliate program (20% via Impact.com). Every shortlisted API issues keys per account or workspace, so XV's "customer holds their own key" model works by default. No vendor documents partner sub-accounts, per-key usage reporting for a referrer, or white-label rights. Those terms must be negotiated.

### Cited Findings
- **AKOOL partner tracks** — [AKOOL Partner Programs](https://akool.com/partner):
  - Affiliate: "Earn commission when customers subscribe through your referral link" ([akool.com/affiliate-program](https://akool.com/affiliate-program)).
  - Agency Partners, for agencies, studios and consultants ([akool.com/agency-partner](https://akool.com/agency-partner)).
  - Technology Partners, for "Platforms & product teams" integrating through APIs and SDKs with the AKOOL team ([akool.com/technology-partner](https://akool.com/technology-partner)).
  - Startup Partner, which offers a "$3,000 Business Plan, Free for 3 Months", a 40% discount on annual subscriptions, "priority API integration support", and "Official Partner Status and Revenue Opportunities" ([akool.com/startup-partner](https://akool.com/startup-partner)).
  - The partner page gives no commission rates, payout terms, cookie windows or white-label terms.
- A third-party summary of AKOOL's startup program mentions "reseller commission opportunities". — [AKOOL Startup Partner (via search summary)](https://akool.com/startup-partner)
- AKOOL caps API concurrency by plan: Pro Max 3, Business 5, Enterprise 10. Enterprise adds "Enterprise-level private deployment". — [AKOOL API pricing](https://www.akool.com/api-pricing)
- VEED's affiliate program pays "20% on sales + subscriptions, bonuses up to 50%" and is tracked through Impact.com, with commissions moving from Pending to Locked after a validation period. Third-party sites quote other terms (25% for 12 months with a 30-day cookie, or 20% plus 20% recurring), so the terms should be confirmed. — [VEED Affiliate](https://www.veed.io/affiliate)
- VEED's Fabric API bills per second with no minimums and is also sold through fal.ai. — [VEED Fabric 1.0 API](https://www.veed.io/tools/fabric-1.0-api); [fal.ai](https://fal.ai/models/fal-ai/veed/fabric)
- Argil API keys are created per workspace ("Workspace settings → API keys"), and generations draw on that workspace's credits "at the same prices as in the app". — [Argil docs](https://docs.argil.ai/)
- Magic Hour offers free API keys with sign-up credits, credit-based billing and pay-as-you-go auto-reload. Its API page mentions no affiliate, partner or reseller program. — [Magic Hour API](https://magichour.ai/api). Magic Hour links seen with "?via=" referral parameters suggest some referral tracking exists, but it is unconfirmed. — [example link](https://magichour.ai/?via=topaitools)
- Sapiens AI offers an OpenAI-compatible API (base URL apihub.agnes-ai.com/v1) with keys issued at platform.agnes-ai.com. API access was "currently free" as of Jun 2026. — [WaveSpeed](https://wavespeed.ai/blog/posts/what-is-agnes-ai/)
- Sand.ai: account top-ups were reportedly not yet available on its own API, and MAGI-2 is also sold through Higgsfield's API at $0.08/s. — [DomoAI MAGI-2 pricing](https://www.domoai.app/blog/magi-2-pricing); [LLM Reference](https://www.llmreference.com/model/magi-2/higgsfield-api)
- Lemon Slice (watchlist) offers an embeddable widget and a hosted avatar API. Its pricing page lists no partner program and no white-label terms. — [Lemon Slice pricing](https://lemonslice.com/pricing)

### Inferences
- **AKOOL's** Technology plus Startup partner tracks come closest to XV's model: a formal relationship, referred customers who buy their own plans and keys, and some revenue share. Ask AKOOL for a co-branded referral link or partner code tied to the Technology Partner agreement, plus monthly attribution reports.
- **VEED's** Impact.com affiliate program gives XV ready-made tracking and payouts for referred customers. The 20% rate is a floor to negotiate from, but VEED has no published API-specific partner tier.
- **Embedding:** for every vendor, XV calls the API from its app using the customer's own key, which means storing or proxying customer keys. Each vendor's API terms should be checked for clauses against key sharing or third-party apps holding user keys. None was found in this pass.
- **Sand.ai and Sapiens AI** have immature commerce layers (no top-ups; free API). That gives XV leverage to shape terms, but billing could change abruptly during a 36-month term.

### Gaps
- No vendor's API terms of service were reviewed for resale, white-label or key-custody clauses.
- No sub-account or "partner dashboard" API was found for any vendor.
- AKOOL's commission percentages and payout schedule are not published.
- No partner program was found for Argil, Sand.ai, Sapiens AI or Magic Hour.

---

## Service: support, SLA, account management, reviews

### Takeaway
None of the shortlisted vendors publishes an SLA on its pricing pages. AKOOL has the most visible support infrastructure: a help center, contact sales, and a 3.5/5 Trustpilot rating from about 155 reviews, with mixed support comments. Lemon Slice (watchlist) is the only one offering a private Slack and dedicated onboarding at its enterprise tier. Service quality is the weakest-evidenced criterion overall.

### Cited Findings
- **AKOOL on Trustpilot:** a TrustScore of 3.5/5 from about 155 reviews. Positive reviews describe a responsive team. Negative reviews cite long queues, unanswered messages, refund problems and charges after cancelling. AKOOL replies typically direct users to info@akool.com with a 72-hour response promise. These findings come from search snippets. — [Trustpilot AKOOL](https://nl.trustpilot.com/review/akool.com)
- Capterra lists phone, chat and "24/7 live rep" support channels for AKOOL. — [Capterra AKOOL](https://www.capterra.com/p/10013539/Akool/reviews/)
- AKOOL's API pricing page lists no SLA. Support runs through /support and help.akool.com, and Enterprise is via "Contact Sales". — [AKOOL API pricing](https://www.akool.com/api-pricing)
- Magic Hour lists no SLA. It offers a Help Center, Discord and a status page, with support at support@magichour.ai. — [Magic Hour API](https://magichour.ai/api)
- Argil's pricing page offers only a "Talk to us" link to briva@argil.ai (subject "Argil plans"). — [Argil pricing](https://www.argil.ai/pricing)
- VEED says high-volume enterprise teams can contact sales for volume pricing. No SLA was found. — [VEED lip-sync API](https://www.veed.io/tools/lip-sync-api)
- Lemon Slice gives all plans Community Slack and email support. Enterprise adds a private Slack channel, dedicated onboarding and video calls. No SLA is mentioned. — [Lemon Slice pricing](https://lemonslice.com/pricing)

### Inferences
- Because none publishes an SLA, XV should write uptime, support response times and a named account manager into the 36-month agreement. Small vendors (Argil, Magic Hour, Sand.ai's young API team) are likelier to agree in return for a committed channel.
- AKOOL's mixed billing and refund reviews matter because XV's customers would pay AKOOL directly. Ask for a dedicated escalation path for XV-referred customers.

### Gaps
- No G2 or Trustpilot data was gathered for Argil, VEED's API, Sand.ai, Sapiens AI or Magic Hour.
- No published SLA was found for any shortlisted vendor.

---

## Pricing per second or minute and who to contact

### Takeaway
Text/image-to-video costs about $0.08/s ($4.80/min) at Sand.ai and Sapiens AI. Avatar and lip-sync APIs run about $0.07-0.15/s at VEED and are credit-based at AKOOL (dollar value per credit unconfirmed). All contacts below come from vendor pages, except where marked.

### Cited Findings
- **AKOOL** (credits per 10 s on Pro Max/Business): Talking Avatar 1080p 5 cr; 4K 10 cr; LipSync 10 cr; Talking Photo 10 cr per 5 s; Streaming Avatar 1080p 1.2 cr (Pro Max) or 1 cr (Business); Video Translation 1 cr per 5 s (limited time); Face Swap video 10 cr. Enterprise is custom. The page showed "$0" placeholders for plan prices, so the dollar value per credit is unconfirmed. — [AKOOL API pricing](https://www.akool.com/api-pricing). A third-party listing (Nov 2026) puts seat prices at Pro Max $59/mo and Business $249/mo. — [WaveSpeed AKOOL pricing 2026](https://wavespeed.ai/blog/cost-and-billing/akool-pricing-2026/)
  - Contact: partner team at [info.akool.com/partner](https://info.akool.com/partner); Technology Partners at [akool.com/technology-partner](https://akool.com/technology-partner). info@akool.com appears in AKOOL's Trustpilot replies (secondary source).
- **VEED Fabric 1.0:** 480p $0.08/s, 720p $0.15/s, per second with no minimums. Lip Sync 2.0 is $0.07/s at any resolution. Another VEED page quotes $0.05/s for Fabric, so prices may have changed. — [VEED Fabric 1.0 API](https://www.veed.io/tools/fabric-1.0-api); [VEED Lip Sync 2.0 API](https://www.veed.io/tools/lip-sync-2-0-api); [VEED API](https://veed.io/api)
  - Contact: [veed.io/api](https://veed.io/api) (contact sales); affiliate sign-up at [veed.io/affiliate](https://www.veed.io/affiliate).
- **Argil:** credit-based, priced per model "at the same prices as in the app". The plan list did not load, so no per-minute API price was captured. — [Argil pricing](https://www.argil.ai/pricing)
  - Contact: briva@argil.ai, from the "Talk to us" link on argil.ai/pricing.
- **Sand.ai MAGI-2:** $4.80/min on Sand.ai's API, according to AA ([AA](https://artificialanalysis.ai/video/leaderboard/text-to-video)). Third parties quote $0.08/s at 1080p ([DomoAI](https://www.domoai.app/blog/magi-2-pricing)). Cut.pro resells it at $0.20/s ([cut.pro](https://cut.pro/en/models/sand/magi-2)).
  - Contact: no vendor contact was captured in this pass.
- **Sapiens AI Agnes Video:** 3.0 Preview at $4.80/min and 2.5 at $2.40/min on its API, per AA ([AA](https://artificialanalysis.ai/video/leaderboard/text-to-video)). An older V2.0 was listed at about $0.30/min, or about $0.005/s ([WaveSpeed](https://wavespeed.ai/blog/posts/agnes-video-v2-0-price-disruptor-leaderboard/)).
  - Contact: developer platform at platform.agnes-ai.com ([WaveSpeed](https://wavespeed.ai/blog/posts/what-is-agnes-ai/)). No sales email was found.
- **Magic Hour:** video models from $0.023/s (LTX-2.5) to $0.091/s (Veo 3.1). Credit subscriptions on yearly billing: Creator $144/yr, Pro $300/yr, Business $792/yr (Business is $99/mo if billed monthly). Pay-as-you-go is available. — [Magic Hour API](https://magichour.ai/api)
  - Contact: support@magichour.ai; developer sign-up at magichour.ai/developer.
- **Lemon Slice (watchlist):** real-time avatar API from $0.048/min at scale. Starter is $8/mo with 41 min included at $0.16/min. — [Lemon Slice pricing](https://lemonslice.com/pricing)
  - Contact: support@lemonslice.com, plus a demo/contact-sales page.
- **PixVerse (watchlist):** $4.80/min for image-to-video, per TechCrunch. — [TechCrunch](https://techcrunch.com/2026/07/13/video-generation-startup-pixverse-raises-439m-valuation-soars-past-2b/)
- **Pruna P-Video (watchlist):** from about $0.02/s via Eden AI ([Eden AI](https://www.edenai.co/expert-models/pruna-p-video)). P-Video-2-Pro is $5.70/min on AA.

### Inferences
- At $4.80/min, both generative-video candidates leave room for an XV referral margin on top of customer spend. Avatar or lip-sync minutes at VEED cost $4.20-9.00/min.
- XV should convert AKOOL's credits into dollars before quoting customers, by asking the partner team for a credit rate card.

### Gaps
- AKOOL's dollar-per-credit rate could not be confirmed (the page showed placeholder plan prices).
- Argil's and Sand.ai's direct API prices were not confirmed from vendor pages.
- No sales emails were found for Sand.ai, Sapiens AI or VEED. Only contact forms or platform URLs are listed.

### Data-quality notes
- Some coverage said a video API would "sunset 24 Sep 2026". It is ambiguous whether this refers to PixVerse or to OpenAI's Sora: the PixVerse co-founder said "OpenAI exited the business when they shut down Sora 2", and PixVerse's own site still lists an API platform. Treat any claim that PixVerse's API was discontinued as unconfirmed. — [TechTimes](https://www.techtimes.com/articles/320557/20260715/pixverse-closes-439m-round-targets-ai-game-engines-after-sora-exits-market.htm); [TechCrunch](https://techcrunch.com/2026/07/13/video-generation-startup-pixverse-raises-439m-valuation-soars-past-2b/)
- **Older information:**
  - Argil's funding: Nov 2024.
  - Pruna's funding: Nov 2024.
  - AKOOL's $40M ARR claim: Nov 2024.
  - Lemon Slice's seed: Dec 2025.
  - The Agnes V2.0 price: mid-2026.
