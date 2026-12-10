# Contract Terms for AI API Reseller / White-Label / Enterprise Agreements (Voice TTS/Cloning and AI Video), Buyer-Side, 2026

Context: XV Industries LLC (app: XV Cinematiq) is a small startup that wants to resell or embed voice and video APIs. These notes collect what providers publish in their standard and enterprise terms, what early design partners typically get, and what an opening procurement email should ask for. Research was done 2026-12-10. Most providers publish only self-serve and "Enterprise" terms; reseller/white-label/MFN terms are almost never public and must be negotiated through an Order Form or MSA.

## What do published enterprise/partner terms of AI API companies (Cartesia, Resemble, D-ID, Tavus, Hedra, Luma, etc.) actually offer?

### Takeaway
The published baseline is provider-friendly. Payment is net-30 or prepaid, non-refundable and auto-renewing, with fee changes on 30–60 days' notice. There is no stated uptime percentage. Liability is capped at 12 months of fees, and every provider prohibits resale or sublicensing unless an Order Form grants embed or End User rights. The buyer-friendly exceptions worth asking for are Luma's contractual "No Train Guarantee", Luma's 30-day post-termination export window, Tavus's output ownership by the customer, and the IP indemnities from Luma and Tavus. Everything a reseller needs (volume tiers, rate locks, sub-accounts, white-label, MFN) sits in the negotiable Order Form.

### Cited Findings

**Cartesia (voice TTS/STT)**
- Public tiers are Free $0, Pro $5/mo, Startup $49/mo, Scale $299/mo and Enterprise custom. Scale includes 8M credits/month and 15 concurrent TTS requests. The Free tier has no commercial use. Overage per 1M credits is $65 on Pro, $45 on Startup and $38 on Scale. The price drop per tier is a built-in volume discount of about 42% from Pro to Scale overage. — [Cartesia Pricing](https://cartesia.ai/pricing)
- Enterprise adds custom credits and volume pricing, custom concurrency limits, DPAs and BAAs, a shared Slack channel, SSO and security-questionnaire support. The pricing page mentions no uptime SLA. — [Cartesia Pricing](https://cartesia.ai/pricing)
- Third-party sources disagree on the Scale price ($239/mo on annual billing vs. $299/mo). — [Activepieces](https://www.activepieces.com/blog/cartesia-pricing-plans-credits-and-limits-2026); [Cartesia Pricing](https://cartesia.ai/pricing) shows $299
- One aggregator says enterprise deals typically include volume discounts, dedicated infrastructure and uptime SLAs, negotiated directly. This is secondary and unverified. — [CloudTalk](https://www.cloudtalk.io/blog/cartesia-pricing/)
- A Cartesia Startups Grant exists. It gives 12 months on the Scale plan: 8M Sonic/Ink credits per month, $299/month in Managed Agents credits, rollover of unused credits up to 2x the monthly allowance, and Scale concurrency. Startups at any stage are eligible. In exchange, Cartesia may use the startup's name and logo in marketing, and the startup posts about the grant on social media if asked. After 12 months the account converts to $299/mo Scale, or the startup can cancel or downgrade. — [Cartesia Startups](https://cartesia.ai/startups)

**Resemble AI (voice cloning)**
- Access rights are "non-transferable, non-sublicensable (except with prior written approval of Resemble AI)". §14 prohibits reselling, sublicensing, renting and "service bureau use". There is no white-label clause. — [Resemble ToS](https://www.resemble.ai/terms-of-service)
- On consent: "Resemble AI may require consent from the individual... whose voice is being cloned". Consent "must be verbal and captured in the form we specify". — [Resemble ToS §2(a)](https://www.resemble.ai/terms-of-service)
- On data and training, Detection Media is not used for training without written opt-in. Customers grant Resemble a royalty-free licence to use, modify and process their Content. Resemble owns Aggregated Data. The terms do not expressly assign output ownership to the customer. — [Resemble ToS §2](https://www.resemble.ai/terms-of-service)
- On pricing and renewal, billing rates can change "at any time upon 30 days' written notice" unless the Order Form says otherwise. Subscriptions auto-renew for an equal term unless cancelled with 30 business days' notice. Late fees are 1.5% per month. — [Resemble ToS §§10–11](https://www.resemble.ai/terms-of-service)
- On support, there is no SLA. Support uses "commercially reasonable efforts", with tickets answered "within one (1) business day". Resemble may terminate on 30 days' notice. Deletion requests are handled within 30 days. — [Resemble ToS §§12, 15, 2(e)](https://www.resemble.ai/terms-of-service)
- Liability is capped at amounts paid in the prior year. The cap does not apply to liability under data-protection law. — [Resemble ToS §18](https://www.resemble.ai/terms-of-service)
- A DPA exists and references either the ToS or an executed Enterprise Agreement, which suggests negotiated terms live in an Enterprise Agreement. — [Resemble search result: DPA](https://docs.google.com/document/d/1rlgjFE6sN0mB5MCuE_erMgMuXmPu-e_E/export?format=pdf)
- Resemble markets reselling and white-label models in a blog post. This is marketing, not contract. — [Resemble blog](https://www.resemble.ai/resources/resell-ai-voice-agents-profit)

**Tavus (AI video avatars / replicas)**
- On ownership, §6.3 says the customer (or its End Users) owns all Customer Content. Customer avatars "are not made available for download, transfer, or independent use outside the Tavus Platform". — [Tavus Enterprise ToS](https://www.tavus.io/enterprise-terms-of-service)
- On training, §6.4 licenses Customer Content to Tavus to "improve Tavus' products and services". There is no explicit no-training promise, so this is a negotiation point. — [Tavus Enterprise ToS](https://www.tavus.io/enterprise-terms-of-service)
- On consent, the customer must obtain "explicit consents required for the processing of biometric data" and written releases from individuals whose likeness or voice is used. No output may impersonate anyone without consent. — [Tavus Enterprise ToS §§6.1–6.2](https://www.tavus.io/enterprise-terms-of-service)
- On resale, §4.1 allows incorporation "into Customer's own products or services that are made available to End Users". §4.2(c) prohibits sublicensing or reselling the platform itself, and §4.2 says not to remove proprietary notices. — [Tavus Enterprise ToS](https://www.tavus.io/enterprise-terms-of-service)
- White-label is offered commercially at the enterprise tier: a "100% white-labeled experience", including replacing Tavus branding in the replica consent-script workflow, plus custom concurrency and guaranteed SLAs. — [Tavus Pricing](https://www.tavus.io/pricing); [Tavus demo page](https://tavus.io/demo)
- On payment and renewal, access can be suspended if fees are more than 30 days overdue, and late fees are 1.5% per month. Fees may change on written notice at least 60 days before the term ends, unless the Order Form says otherwise. Auto-renewal is for 1-year terms with 30 days' non-renewal notice. — [Tavus Enterprise ToS §§5.1, 5.4, 11.1](https://www.tavus.io/enterprise-terms-of-service)
- On SLA, the base terms only promise "commercially reasonable efforts" to keep the platform available, with no uptime percentage. Details are deferred to the Order Form. — [Tavus Enterprise ToS §3.2](https://www.tavus.io/enterprise-terms-of-service)
- On exit, Media Files can be downloaded during the Term. After expiry Tavus "may, but is not required to, allow" downloads. Tavus is not obligated to back up Customer Content. — [Tavus Enterprise ToS §§11.4, 6.6](https://www.tavus.io/enterprise-terms-of-service)
- Liability is capped at 12 months of fees. Tavus provides an IP indemnity for the platform, but the customer indemnifies Tavus for claims that its Media Files infringe. — [Tavus Enterprise ToS §§8.2, 10](https://www.tavus.io/enterprise-terms-of-service)

**Hedra (AI video / avatar lip-sync)**
- The API is pay-as-you-go from a prepaid dollar balance, with "no subscription, no seats, no minimum". Rates start at about 1.13¢/sec for generation and 2.5¢/sec for avatar and lip-sync. Volume discounts and custom contracts are available only at the Enterprise tier. — [Hedra pricing docs](https://hedra.com/docs/pages/getting_started/pricing); [UsagePricing tracker](https://www.usagepricing.com/blueprint/activity/hedra-2026-10-22-api-pay-per-use-rates)
- The Enterprise API License sets several restrictions:
  - §1.4(c) bars any sublicensing or resale.
  - §1.5 allows End User integration only where an Order grants it. End Users must accept terms "materially consistent" with Hedra's ToS, and the customer is "liable... for all acts and omissions of its End Users".
  - §1.4(f) bars building competing products.
  - [Hedra Enterprise API License](https://www.hedra.com/enterprise-lite-api-terms)
- On training, §2.3 lets Hedra use Customer Content to "improve the Solution, including improving and training any algorithmic models". This is a licence grant with no opt-out in the base terms. — [Hedra Enterprise API License](https://www.hedra.com/enterprise-lite-api-terms)
- On outputs, Hedra "does not claim ownership of any Customer Content", but it also "does not represent or warrant that the Customer is the legal owner of the Output". There is no Hedra indemnity in the customer's favour. The customer indemnifies Hedra for its use of Output and for End User acts. — [Hedra Enterprise API License §§2.3, 6.1, 7.1](https://www.hedra.com/enterprise-lite-api-terms)
- On consent, the customer must provide notices, obtain consents for identifiable individuals, keep auditable consent records and produce them on request. — [Hedra Enterprise API License §2.4](https://www.hedra.com/enterprise-lite-api-terms)
- On payment, fees are "non-cancellable, non-refundable, and non-recoupable". Invoices are due within 30 days, with late interest of 1.5% per month. Orders auto-renew. — [Hedra Enterprise API License §§3.1, 5](https://www.hedra.com/enterprise-lite-api-terms)
- On termination, Hedra may terminate "at any time without cause upon written notice", with a pro-rated refund of unused prepaid fees. This is a material continuity risk for a reseller. — [Hedra Enterprise API License §3.3](https://www.hedra.com/enterprise-lite-api-terms)
- Liability is capped at the greater of 12 months of fees or $1,000. Hedra disclaims liability for the third-party AI Services it uses. The text also contains a cross-reference error, referring to "Section 7" for indemnity when the indemnity is in Section 6. — [Hedra Enterprise API License §8](https://www.hedra.com/enterprise-lite-api-terms)

**Luma AI (AI video)**
- On output, §2.2(a) says "Customer owns and retains all right, title, and interest in and to the Output", and Luma assigns its rights in the Output to the customer. — [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- On training, §2.4 gives a "No Train Guarantee": "Luma will not train its artificial intelligence or machine learning models on Input or Output". — [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- On resale, §1.4(b) bars selling or sublicensing the Services to third parties. Service-bureau use is restricted, except connecting the customer's own services via the APIs to serve its Authorized Users. — [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- The API Terms supplement the Enterprise ToS, and the API Terms win if the two conflict. — [Luma API Terms](https://lumalabs.ai/legal/api-terms-of-use)
- On payment, invoices are net-30. Prepaid committed Services are invoiced in full at signing, and overage is invoiced monthly in arrears. Fees are non-cancellable and non-refundable. Renewals are "at Luma's then-current rates", with no advance-notice cap in the base terms. — [Luma Enterprise ToS §4.1](https://lumalabs.ai/legal/enterprise-terms-of-service)
- On SLA, there is no uptime percentage and no service credits. Support uses "commercially reasonable efforts" and applies only "if indicated in an Order Form". The warranty remedy is termination plus a refund of prepaid unused fees. — [Luma Enterprise ToS §§1.5, 5.1–5.2](https://lumalabs.ai/legal/enterprise-terms-of-service)
- On exit, the customer can export Input during the term and for 30 days after it ends. After that Luma may delete it, and on written request Luma deletes Customer Content. — [Luma Enterprise ToS §6.3](https://lumalabs.ai/legal/enterprise-terms-of-service)
- On liability, the general cap is 12 months of fees. There is a 2x "supercap" for data-security or confidentiality breaches. IP indemnities and payment obligations are excluded from the cap. Luma's IP indemnity covers the Services, including the training data behind its models. It excludes Inputs, third-party AI tools and trademark claims from using Output in commerce. — [Luma Enterprise ToS §§8–9](https://lumalabs.ai/legal/enterprise-terms-of-service)

**D-ID (AI video avatars)**
- D-ID sells through AWS Marketplace as a 12-month contract. The Enterprise plan is 500 credit units for $18,000/year, with priority support. — [AWS Marketplace D-ID](https://aws.amazon.com/marketplace/pp/prodview-p5bm3pguupmbe)
- The API requires a recorded voice consent inside submitted audio. Video length is capped at 5 minutes, and streaming API customers pay half-price credits. This comes from search-result snippets of D-ID help pages, which I did not fetch directly. — [D-ID docs index](https://docs.d-id.com/llms.txt)
- D-ID's reseller and white-label terms were not found publicly.

**Incumbent benchmarks (for context)**
- The ElevenLabs OEM Terms are the only published reseller-style addendum I found among voice providers:
  - The right to bundle Services is non-exclusive and non-transferable. Services "cannot be used independent of the Customer Solution".
  - Only Business Entities may use the Services, and government use requires consent. Free, Starter, Creator and Pro plans may not resell.
  - The customer must bind End Users to terms at least as restrictive as ElevenLabs' ToS, and ElevenLabs is a third-party beneficiary.
  - Orders are non-cancellable and non-refundable, and the customer cannot withhold fees even if End Users don't pay.
  - ElevenLabs has audit rights once a year on 10 business days' notice, lasting 3 years after the relationship ends.
  - No public statements about the relationship are allowed without approval.
  - [ElevenLabs OEM Terms](https://elevenlabs.io/oem-terms)
- HeyGen's ToS bars white-labeling any portion of its services without permission. — [HeyGen Terms](https://www.heygen.com/terms?via=samantha)

### Inferences
- Across all six providers, standard terms block resale, sublicensing and service-bureau use. The workable structure for XV Cinematiq is "embedded in our product for our End Users" (Tavus §4.1, Hedra §1.5, Luma's Authorized Users via the API, the ElevenLabs OEM model), not "reselling API access". Procurement emails should frame the deal as embedding or OEM, not raw reselling.
- Provider pass-through obligations are standard and should be expected:
  - End User terms at least as restrictive as the provider's.
  - The reseller is liable for End User acts.
  - The reseller collects consents for voice and likeness.
- Building the XV Cinematiq ToS and consent flows to satisfy the strictest of these (Hedra's auditable consent records, Resemble's verbal consent, Tavus's biometric consent) makes them reusable across vendors.
- Luma's terms show what good looks like on data and exit (no-train, output assignment, 30-day export, IP indemnity including training data). Asking other vendors to match Luma is a credible, precedent-based request.
- Hedra's termination-for-convenience right (§3.3) is the biggest continuity risk in the set. A reseller should ask for it to be removed, or for a long notice period (e.g., 90–180 days) plus transition assistance.
- No provider's base terms include an uptime percentage or service credits. Any SLA must be put in the Order Form. Tavus and Cartesia say SLAs or "guaranteed SLAs" are an enterprise feature, so they are negotiable at the enterprise tier.

### Gaps
- No provider publishes per-customer sub-keys, sub-accounts or per-end-user usage reporting as a contract term. Technical support for these (workspaces, multiple API keys) was not verified in this research. Ask each vendor directly.
- I found no public MFN clauses, revenue-share or referral rates, or exclusivity terms for any of the named providers.
- No public uptime figures (e.g., 99.9%) or support response-time SLAs were found for Cartesia, Tavus, Luma, Hedra or D-ID enterprise tiers.
- D-ID's own API ToS and Hedra's full DPA and Biometric Data Policy were not retrieved.
- Vendr's Cartesia marketplace page, which may have deal-size and discount benchmarks, returned 403.

## Which terms are commonly granted to early design partners, and which are unrealistic?

### Takeaway
Young providers commonly grant three kinds of incentive:
- **Discounts:** time-limited discounts of 20–50%, or startup credits on the order of a year of mid-tier usage, as with Cartesia's 12 months on Scale.
- **Price protection:** rate locks of 1–3 years, plus renewal-increase caps.
- **Contract mechanics:** the right to embed for End Users, a DPA or no-training commitment, and net-30 terms after a prepaid start.

In return they want case studies, logos and feedback. Asks that are unrealistic for a small, low-volume reseller include:
- Broad MFN.
- Vendor-side exclusivity.
- Guaranteed ≥15% price cuts at renewal without a volume commitment.
- Uncapped indemnities.
- Uptime SLAs with meaningful credits at self-serve spend levels.
- Removal of the "powered by" or attribution rights the vendor needs for co-marketing.

### Cited Findings
- SaaStr's benchmarks for design partner incentives are listed below. SaaStr also says to keep the design partner group to 3–5 companies, so slots are scarce and XV should position itself as a valuable one. — [SaaStr](https://www.saastr.com/dear-saastr-what-incentives-are-given-to-design-partners-and-other-super-early-customers)
  - 30–50% off standard pricing for 12–24 months, for example 50% off for the first 12 months after launch.
  - A 40% discount locked for 3 years in exchange for quarterly feedback and a case study.
  - Free or reduced access for about 6 months, then 30% off for the first year.
  - For consumption products, about $10,000 in usage credits during the design phase, then 20% off usage for year one.
  - Flexible payment terms (deferred or milestone billing) and co-marketing.
- SaaStr flags equity or revenue-share incentives (e.g., 0.5% equity, or revenue share for 2 years) as risky. — [SaaStr](https://www.saastr.com/dear-saastr-what-incentives-are-given-to-design-partners-and-other-super-early-customers)
- Common Paper's standard Design Partner Agreement (CC BY 4.0, v1.3) pairs early access and favourable or free pricing with partner feedback. It includes a fee-discount line for feedback and participation, and earlier versions included a discount if the partner later signs a long-term agreement. — [Common Paper DPA standard](https://commonpaper.com/standards/design-partner-agreement/); [Common Paper blog](https://commonpaper.com/blog/design-partner)
- The quid pro quo for startup credits is marketing. Cartesia's grant requires the startup's logo, permission to use its name in marketing, and a social post on request. — [Cartesia Startups](https://cartesia.ai/startups)
- On multi-year locks, Vendr recommends asking for the option to lock pricing at renewal, and for language that locks rates and discounts for usage pricing. Multi-year contracts bring "significant discounts" but reduce optionality. If multi-year isn't possible, Vendr suggests capping renewal increases at a set percentage. — [Vendr: negotiating SaaS contracts](https://vendr.com/blog/negotiating-saas-contracts); [Vendr: contract renewal](https://vendr.com/blog/contract-renewal)
- A non-Vendr source calls a CPI-based uplift of no more than 5% a standard, defensible renewal-cap ask. This is secondary. — [search summary of Zylo/Rework guidance](https://zylo.com/blog/better-buyer-saas-pricing)
- On timing, start renewal negotiations at least one quarter ahead for annual contracts and one year ahead for multi-year deals. — [Vendr contract renewal guide](https://vendr.com/blog/contract-renewal)
- Mayer Brown advises startups (as vendors) to narrow customer MFNs to the same product, comparable quantities and similarly situated customers. Vendors' counsel will push back on broad MFNs in the same way. — [Mayer Brown](https://www.mayerbrown.com/en/insights/publications/2023/12/proactive-contracting-for-tech-startups-will-your-commercial-and-ip-agreements-help-or-hinder-an-exit)
- Base-term notice periods for price changes are short: Resemble gives 30 days, Tavus 60 days before term end, and Luma renews at "then-current rates" with no notice. A lock or cap is therefore a material improvement that has to be negotiated. — [Resemble ToS](https://www.resemble.ai/terms-of-service); [Tavus Enterprise ToS](https://www.tavus.io/enterprise-terms-of-service); [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- Enterprise tiers already include DPAs, BAAs and SSO at Cartesia, and a no-train guarantee at Luma. These are standard at enterprise level, not special concessions. — [Cartesia Pricing](https://cartesia.ai/pricing); [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- White-label is a paid enterprise feature at Tavus, and HeyGen prohibits it without permission. It is grantable, but usually tied to the top tier. — [Tavus Pricing](https://www.tavus.io/pricing); [HeyGen Terms](https://www.heygen.com/terms?via=samantha)
- Prepaid, non-refundable commitments are the norm: Luma invoices committed Services in full at signing, and Hedra and ElevenLabs OEM orders are non-refundable. — [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service); [Hedra Enterprise API License](https://www.hedra.com/enterprise-lite-api-terms); [ElevenLabs OEM Terms](https://elevenlabs.io/oem-terms)

### Inferences
These are realism ratings for XV Cinematiq as a small, early reseller. They combine the findings above and are judgement calls, not sourced facts.

**Likely grantable (common or precedent exists)**
- Startup or partner credits: Cartesia's grant is effectively about $3.6K of plan value plus 96M credits over 12 months. Ask each vendor whether a startup program exists.
- A volume-tier discount: 20–40% off list in exchange for a committed or prepaid annual spend.
- A 12–36 month rate lock on unit prices, especially when paired with a case study, logo rights or feedback calls, as in SaaStr's 40%-for-3-years example.
- A cap on renewal increases, e.g., the lesser of CPI or 5%, and longer notice of any price change (60–90 days).
- Express permission to embed in XV Cinematiq for End Users, with flow-down terms.
- A DPA and written confirmation of no training on customer inputs and outputs. Luma already does this, Tavus and Hedra would need to change their defaults, and Resemble partially does it.
- Output ownership and commercial-use rights assigned to the customer.
- Net-30 invoicing after an initial prepaid period.
- A post-termination export window of 30–90 days and a deletion certificate.
- A shared Slack channel or named support contact.

**Possible but harder (needs volume or leverage)**
- True white-label, with no vendor branding in consent flows: paid enterprise at Tavus.
- An uptime SLA (e.g., 99.5–99.9%) with service credits.
- Removal of the vendor's termination-for-convenience right (Hedra) or a longer cure and transition period.
- Per-customer sub-keys or sub-accounts with usage reporting. This depends on product capability.
- Narrow MFN on unit price, limited to the same product, similar volume and similar customers.
- Referral or revenue share for deals XV sends to the vendor.

**Likely unrealistic at startup volume**
- A guaranteed ≥15% price reduction at each renewal with no committed growth. A volume-tied step-down ("rate drops X% when annual spend exceeds $Y") is more realistic.
- Broad MFN across all customers and terms.
- Vendor-side exclusivity, i.e., the vendor not selling to XV's competitors.
- An uncapped IP indemnity covering outputs. Luma explicitly excludes trademark use of Output, and Hedra gives no indemnity.
- Removing the right to use XV's logo when credits are granted.
- Fully refundable prepaid credits.

**Exclusivity trade-off.** XV giving exclusivity, e.g., "sole TTS provider in XV Cinematiq for 12 months", is a lever that can buy a bigger discount or rate lock. But it reduces optionality, the same risk Vendr flags for multi-year deals. Keep any exclusivity short, category-specific and terminable if SLA or price terms are breached.

### Gaps
- I found no published data on typical percentage discounts that AI voice or video API vendors specifically grant to resellers. The SaaStr figures are generic SaaS design-partner benchmarks.
- No source quantified how often young AI vendors accept MFN, renewal price-reduction clauses or exclusivity.
- I found no public revenue-share or referral percentages for Cartesia, Resemble, D-ID, Tavus, Hedra or Luma partner programs.

## What should the opening procurement email include to get a fast, serious response?

### Takeaway
The vendors' enterprise terms show what sales teams need to quote: committed volume, the use case (embedding for End Users), the compliance needs (DPA, consent handling) and the timeline. A credible opening email gives those facts up front and names the specific terms XV wants in the Order Form. It also offers the vendor what young providers value (case study, logo, feedback, social post) so the discount requests read as a trade rather than an ask.

### Cited Findings
- Enterprise pricing at Cartesia, Hedra, Tavus and Luma is custom and set in an Order Form. Volume pricing, concurrency, SLAs and white-label are all Order-Form items. — [Cartesia Pricing](https://cartesia.ai/pricing); [Hedra pricing docs](https://hedra.com/docs/pages/getting_started/pricing); [Tavus Pricing](https://www.tavus.io/pricing); [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- Several standard terms explicitly yield to the Order Form: Tavus on fees and SLA (§§3.2, 5.1), Resemble on billing changes (§10), Hedra on End User rights (§1.5) and Luma on support (§1.5). The email should ask for these items to be written into the Order Form. — [Tavus Enterprise ToS](https://www.tavus.io/enterprise-terms-of-service); [Resemble ToS](https://www.resemble.ai/terms-of-service); [Hedra Enterprise API License](https://www.hedra.com/enterprise-lite-api-terms); [Luma Enterprise ToS](https://lumalabs.ai/legal/enterprise-terms-of-service)
- Vendors expect co-marketing in exchange for incentives: Cartesia wants logo and social posts, and SaaStr cites case studies and quarterly feedback. — [Cartesia Startups](https://cartesia.ai/startups); [SaaStr](https://www.saastr.com/dear-saastr-what-incentives-are-given-to-design-partners-and-other-super-early-customers)
- Vendr advises asking for a renewal price lock and rate-lock language early, and capping increases if a multi-year deal isn't possible. — [Vendr](https://vendr.com/blog/negotiating-saas-contracts)
- Consent obligations are strict and vendor-specific (verbal consent at Resemble, a consent recording in the audio at D-ID, auditable records at Hedra, biometric consent at Tavus). Showing an existing consent workflow reduces vendor risk review. — [Resemble ToS](https://www.resemble.ai/terms-of-service); [D-ID docs](https://docs.d-id.com/llms.txt); [Hedra Enterprise API License](https://www.hedra.com/enterprise-lite-api-terms); [Tavus Enterprise ToS](https://www.tavus.io/enterprise-terms-of-service)
- The ElevenLabs OEM terms bar free and low-tier plans from reselling and limit use to Business Entities. Identifying XV Industries LLC as a business entity with a paid or enterprise relationship is a precondition. — [ElevenLabs OEM Terms](https://elevenlabs.io/oem-terms)

### Inferences
This is a suggested checklist for the opening email, synthesised from the findings above. It is not a sourced template.

1. **Who and what.** Give the legal entity (XV Industries LLC), the product (XV Cinematiq), and a one-line use case: "embedding your TTS, cloning or video API in our app for our end users; not raw API resale". This avoids the resale prohibitions.
2. **Volume and commitment.** Give the current monthly usage, a 12-month forecast (characters or minutes, or seconds of video), the concurrency needed, and an offer of an annual prepaid commitment or a committed-spend tier. Sales teams prioritise leads with numbers.
3. **Timeline.** Give the target integration and launch date and a decision date. Say XV is evaluating 2–3 vendors, naming categories rather than competitors if preferred.
4. **Commercial asks.** List them so the reply addresses each one:
   - Volume or committed-spend tier pricing.
   - A 24–36 month unit-rate lock.
   - A renewal increase cap, or a volume-based step-down at renewal (e.g., "≥15% lower rate if annual spend exceeds $X").
   - Startup or partner credits.
   - Net-30 after the first prepaid period.
   - Narrow MFN on unit price.
   - Referral or revenue share if offered.
5. **Product and ops asks.** Per-customer sub-keys or sub-accounts with usage reporting or API, an uptime SLA and support response times (named Slack channel), and concurrency limits.
6. **Legal and data asks.** A DPA, written no-training on inputs and outputs (citing Luma's "No Train Guarantee" as precedent), output ownership and commercial-use rights, and an IP indemnity.
7. **White-label and attribution.** Ask whether vendor branding can be removed from end-user surfaces and consent flows. Tavus offers this at enterprise. Ask what attribution is required.
8. **Exit.** Ask for a post-termination export window (30–90 days), deletion confirmation, no vendor termination for convenience (or 90–180 days' notice), and transition help.
9. **Consent and safety.** Describe XV's consent capture, content moderation and abuse-reporting process, and ask for the vendor's consent and watermarking requirements so XV can comply.
10. **What XV gives in return.** Offer a case study, logo use, launch co-marketing, a social post, quarterly product feedback, and possibly short category exclusivity.
11. **The specific ask.** Request a call this week plus an Order Form draft, MSA, DPA and pricing sheet.

### Gaps
- I found no empirical source (e.g., Vendr data) on which email elements speed up vendor response times for AI API vendors. The checklist is inferred from what the vendors' terms say must be set in the Order Form.
- I could not verify whether Resemble, D-ID, Hedra or Luma run formal startup credit programs comparable to Cartesia's. Ask each vendor.
