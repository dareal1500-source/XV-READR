# Best AI TTS / voice-clone models for 20–30s sales & promo voiceovers (as of Dec 11, 2026)

Scope note: Research done 2026-12-11. Leaderboard numbers change weekly; each snapshot below is dated. Items marked **[OLDER]** predate Sept 2026 and may be superseded.

## Q1. Which models rank highest on quality (Artificial Analysis / TTS Arena / blind tests)?

### Takeaway
On the live Artificial Analysis (AA) Provider-Voice Speech Arena (read Dec 11, 2026), the top three are effectively tied: Alibaba Qwen-Audio-3.1-TTS-Plus (1355), **Eleven v4 Turbo (1346)** and **Eleven v4 (1341)**, with Fish Audio S3 Pro (1337) a new December entrant. Cartesia Sonic 3.6 and Google Gemini 3.8 Flash TTS sit one tier lower (~1286–1296). Legacy names (OpenAI TTS-1, Hume Octave 2, ElevenLabs Multilingual v2, Microsoft Azure, Resemble Chatterbox) are 150–300 Elo behind.

### Cited Findings
- **Live AA Provider-Voice leaderboard (read 2026-12-11), Elo / $ per 1M chars:** 1. Qwen-Audio-3.1-TTS-Plus (Alibaba) 1355, $19.31, Oct 2026; 2. Eleven v4 Turbo 1346, $40; 3. Eleven v4 1341, $80; 4. Fish Audio S3 Pro 1337, $15, Dec 2026; 5. StepAudio 3 TTS (StepFun) 1308, $14; 6. Cartesia Sonic 3.6 1296, $49; 7. Speechify Simba 3.5 1296, $6.58; 8. Google Gemini 3.8 Flash TTS 1286, $16.49; 9. Smallest.ai Lightning V3.1 Pro 1282; 10. Fish Audio Drama 3 1280; 11. Inworld Realtime TTS-2 1275 — [Artificial Analysis](https://artificialanalysis.ai/text-to-speech/leaderboard)
- Same board, other vendors named in the brief: ElevenLabs v3 Conversational 1218 (#18); Eleven v3 1197 (#23); Cartesia Sonic 3.5 1197; Microsoft Azure HD 2.5 1159 (#33); Resemble Chatterbox HD 1111 (#46); OpenAI TTS-1 HD 1109 (#48); ElevenLabs Turbo v2.5 1094; **ElevenLabs Multilingual v2 1089 (#56)**; OpenAI TTS-1 1089; Google Chirp 3 HD 1062; ElevenLabs Flash v2.5 1074; OpenAI GPT-Realtime-2 1069; **Hume Octave 2 1061 (#70)**; Microsoft MAI-Voice-1 1026; Resemble Chatterbox (open) 1021 — [Artificial Analysis](https://artificialanalysis.ai/text-to-speech/leaderboard)
- The page shows no "last updated" date; each Elo has a 95% CI (not captured). Filters exist for category (incl. "Entertainment", "Knowledge Sharing") and US/UK accent — [Artificial Analysis](https://artificialanalysis.ai/text-to-speech/leaderboard)
- At launch (read Sept 30, 2026) Eleven v4 was #1 Provider Voice at 1316 Elo, ahead of Sonic 3.6 (1275) and Gemini 3.8 Flash TTS (1268); on the **Controlled (cloned) Voice** board it was #2 (1154) behind Qwen-Audio-3.1-TTS-Plus (1184). ElevenLabs' "Ranked #1 by Artificial Analysis" claim held only for Provider Voice — [On The Wire](https://onthewire.ai/article/elevenlabs-releases-eleven-v4-speech-models-v4-leads-one-artificial-analysis-are)
- **[OLDER, Sept 25 2026, pre-v4]** AA top 5: Sonic 3.6 1279±17, Gemini 3.8 Flash TTS 1265±17, Qwen-Audio-3.0 1259±16, Inworld TTS-2 1246±18, Simba 3.2 1239±14; Eleven v3 was #17 (1169). The top four overlapped within CIs. On the separate Voice Arena US-English board, Gemini 3.8 Flash-Lite TTS ranked first and Sonic 3.6 second; OpenAI gpt-4o-mini-tts ranked 19th there (929±7, 812 ms median latency) and is not on the AA board — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)
- ElevenLabs vendor claim: ~75% listener preference for v4 in its own blind tests (vendor figure, unverified) — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)
- Hugging Face TTS Arena now runs as "TTS Arena V2"; I could not retrieve a current V2 ranking — [Hugging Face tts-arena](https://huggingface.co/tts-arena)
- An independent naturalness test reported ElevenLabs 89.6% vs Hume 78.5% (vendor-adjacent blog; model versions unclear, likely **[OLDER]**) — [Murf blog](https://murf.ai/blog/hume-ai-vs-elevenlabs)

### Inferences
- For English promo reads, Eleven v4 / v4 Turbo, Qwen-Audio-3.1 and Fish Audio S3 Pro are a statistical tie at the top; ElevenLabs' differentiator is its ecosystem (voice library, PVC, Studio, tags), not a decisive quality gap.
- Switching from Multilingual v2 to v4 is roughly a +250 Elo jump on AA, the single biggest quality upgrade available to an existing ElevenLabs user.
- Arena prompts are general content, not ad copy; no leaderboard specifically measures "persuasive/sales" delivery.

### Gaps
- No public blind test specifically on 20–30s ad/promo scripts was found.
- Current HF TTS Arena V2 standings and AA confidence intervals were not captured.
- Fish Audio S3 Pro (Dec 2026) and Qwen-Audio-3.1 controllability/licensing for ads were not researched.

## Q2. How do models compare on emotion/energy control, pronunciation control and speed control?

### Takeaway
ElevenLabs v4 has the richest inline direction (stackable audio tags plus caps/ellipses) but **drops the Style and Speed sliders and SSML**, so speed must come from text or post-production. Gemini 3.8 Flash TTS uses natural-language style prompts plus inline tags; Cartesia Sonic 3.6 has SSML-like speed/volume/emotion tags (emotion is beta, English-only). For exact speed control and phoneme tags inside ElevenLabs, the older Multilingual v2 / Flash v2 still win.

### Cited Findings
- **Eleven v4 audio tags:** `[laughs]`, `[whispers]`, `[sighs]`, `[sarcastic]`, `[curious]`, `[excited]`, `[mischievously]`, etc.; sound-effect tags (`[applause]`); experimental `[strong X accent]`, `[sings]`, `[woo]`. Tags can be combined; descriptive tags like `[low, gravelly voice]` work; serious voices may not respond to playful tags. Ellipses add pauses, CAPS add emphasis — [ElevenLabs v4 prompting docs](https://elevenlabs.io/docs/best-practices/prompting/eleven-v4)
- v4 lets users stack multiple tags in sequence and keeps text context in mind when choosing expression; holds voice identity over longer passages; 90+ languages (up from 70) — [TechCrunch](https://techcrunch.com/2026/09/28/elevenlabs-new-v4-speech-model-supports-more-expression-control-and-90-languages/)
- **v4 pronunciation:** inline IPA wrapped in slashes (e.g. `/ˌbaɪoʊˈkemɪstri/`); phoneme tags documented only for v2 models (`eleven_flash_v2`); alias rules and pronunciation dictionaries work (case-sensitive). No SSML `<break>` on v3/v4 — [ElevenLabs v4 prompting docs](https://elevenlabs.io/docs/best-practices/prompting/eleven-v4)
- **v4 speed — sources conflict:** the v4 prompting page says speed ranges 0.7–1.2 (default 1.0) — [ElevenLabs v4 prompting docs](https://elevenlabs.io/docs/best-practices/prompting/eleven-v4); contradicted by the v4 capabilities page ("Style and Speed sliders are not available in v4") — [ElevenLabs v4 capabilities](https://elevenlabs.io/docs/overview/capabilities/text-to-speech/eleven-v4), the OpenAI-migration guide ("Eleven v4 doesn't apply voice_settings.speed; use eleven_multilingual_v2 or eleven_flash_v2_5") — [ElevenLabs migration guide](https://elevenlabs.io/docs/eleven-api/guides/how-to/text-to-speech/migrate-from-openai), and ElevenLabs' official skills reference — [elevenlabs/skills voice-settings](https://github.com/elevenlabs/skills/blob/main/text-to-speech/references/voice-settings.md)
- **v4 voice settings accepted:** only `stability`, `similarity_boost`, and `clone_strength` (v4-fine-tuned PVCs). `style` is v2/v3 only; `speed` (0.25–4.0 REST, 0.7–1.2 Agents) not supported on v4; `use_speaker_boost` default true — [elevenlabs/skills voice-settings](https://github.com/elevenlabs/skills/blob/main/text-to-speech/references/voice-settings.md)
- Stability on v4: lower = more expressive/varied, higher = closer to a fixed baseline; Similarity: higher adheres closer to reference but can reduce naturalness; Clone Strength (PVC): start at 0% — [ElevenLabs v4 capabilities](https://elevenlabs.io/docs/overview/capabilities/text-to-speech/eleven-v4)
- v4 voice types: PVC is the best fit for consistency; IVC improved; **Voice Design voices "may be less performative" on v4**; v4 reproduces recording flaws so clean source audio matters; cross-language output loses the source accent — [ElevenLabs v4 capabilities](https://elevenlabs.io/docs/overview/capabilities/text-to-speech/eleven-v4)
- Model IDs: `eleven_v4` (quality, 100k char limit), `eleven_v4_turbo` (~100 ms, real-time, audio tags), `eleven_v3`, `eleven_v3_conversational`, `eleven_multilingual_v2` (29 langs, "natural, consistent", recommended for corporate/e-learning and number normalization), `eleven_flash_v2_5`; `eleven_turbo_v2_5`/`eleven_turbo_v2` deprecated — [ElevenLabs models docs](https://elevenlabs.io/docs/overview/models)
- **Cartesia Sonic 3.6:** speed tag 0.6–1.5 (default 1.0); applies to IVCs, not PVCs; emotion tags beta, English-only, only work when consistent with transcript; mid-generation emotion shifts "highly experimental" (use separate contexts); 3.6 behaves like 3.5 for SSML/speed/volume; pin `sonic-3.6-2026-08-27` for production; inaudible AI watermark — [Cartesia docs (search summary)](https://docs.cartesia.ai/build-with-cartesia/sonic-3/volume-speed-emotion), [Cartesia changelog](https://docs.cartesia.ai/changelog)
- **Gemini 3.8 Flash TTS:** text field treated as a verbatim transcript; sustained delivery set via a style annotation (e.g. "whispered urgently", "speaking slowly"); inline vocal tags like `<short pause>`, `<chuckle>`; voice design and line-by-line direction — [Google Cloud Gemini TTS docs](https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/text-to-speech/overview), [zyvop](https://zyvop.com/gemini-3-8-flash-tts-arrives-with-voice-design-and-line-by-line-direction-blt32). GA Sept 22, 2026; cloning requires recorded verbal consent; output SynthID-marked; promo pricing ends Dec 31, 2026 and rates double Jan 1, 2027 — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)
- **OpenAI:** gpt-4o-mini-tts takes an `instructions` field for tone/pace/accent/emotion **[OLDER model]** — [Pipecat docs](https://docs.pipecat.ai/api-reference/server/services/tts/openai); custom voices require a consent phrase and are limited to eligible customers — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)
- **Hume Octave:** takes plain-language direction ("warm and confident", "urgent") — [dupple](https://dupple.com/learn/best-ai-voice-generators); Octave 2 not on either board per Sept review, cloning on plan — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced) (note: the Dec AA board does list Octave 2 at 1061)
- **Microsoft:** Azure from $22/1M chars, Azure Dragon HD Omni 15th on Voice Arena, cloning gated — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)
- **PlayHT:** team acqui-hired by Meta (July 2025); service shut down by end of 2025 with no migration path (aggregator sources, dates approximate) — [killedbyai](https://killedbyai.net/dead/playai-playht/), [Rinzara](https://rinzara.com/articles/playht-alternatives-2026)

### Inferences
- For a punchy ad read on v4, energy is directed through `[excited]`/descriptive tags, CAPS on the offer word, and ellipses before the CTA, plus a lower stability value; pacing must be fixed in the edit (time-stretch 3–8%) or by tighter copy, since v4 ignores `speed`.
- Gemini 3.8 Flash TTS's sustained style prompt ("upbeat, confident radio-ad announcer, fast pace") is arguably the most direct way to set an ad "register" for a whole read and is ~5x cheaper than v4.
- Voice Design voices are a weaker fit for v4 ads; a strong library voice or PVC is safer.

### Gaps
- No vendor publishes ad-specific delivery guidance; Hume Octave 2's current API status and Resemble's hosted (non-Chatterbox) service were not verified.
- Whether `eleven_v4` silently ignores or rejects a `speed` value was not tested.

## Q3. Commercial-use licensing and disclosure

### Takeaway
ElevenLabs: all paid plans carry a commercial licence; the free plan does not and needs attribution. Several top competitors watermark output (Cartesia inaudible watermark, Google SynthID). EU AI Act Art. 50 marking/disclosure duties apply from Aug 2, 2026.

### Cited Findings
- ElevenLabs free plan has no commercial licence; all paid plans include one (not for Beta services); attribution is governed by your agreement — [ElevenLabs Help Center](https://elevenlabs.io/docs/help-center/legal/can-i-publish-the-content-i-generate-on-the-platform)
- Third-party guide lists ads, product demos, sales videos and client work as uses requiring a paid plan; free-tier attribution means crediting "elevenlabs.io"/"11.ai" — [licenseorg](https://licenseorg.com/blog/elevenlabs-licensing-guide-ai-voices)
- v4 pricing: $80/1M chars ($0.08/1k) on API; v4 Turbo $40/1M — [Artificial Analysis](https://artificialanalysis.ai/text-to-speech/leaderboard); launch promo (expired Oct 12, 2026) — [On The Wire](https://onthewire.ai/article/elevenlabs-releases-eleven-v4-speech-models-v4-leads-one-artificial-analysis-are)
- Open-weight licensing: Chatterbox (Resemble) MIT and commercially usable; Kokoro Apache 2.0; Breeze TTS 2 and Mistral Voxtral 4B (CC BY-NC) not commercially usable; Fish Audio S2 Pro open weights need a paid commercial licence — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)
- EU AI Act Article 50 machine-readable marking of synthetic audio applies since Aug 2, 2026 (as reported by the article) — [Digital Applied](https://www.digitalapplied.com/blog/best-text-to-speech-models-september-2026-ranked-priced)

### Inferences
- For paid social ads, any paid ElevenLabs tier suffices; cloning a real person's voice still needs that person's consent and rights.

### Gaps
- Full Cartesia, Google, OpenAI and Hume commercial terms for ad use were not reviewed in detail.

## Q4. Practical recommendation for an ElevenLabs user (20–30s vertical ads)

### Takeaway
Use **`eleven_v4`** (not Turbo; latency doesn't matter for pre-rendered ads) with a PVC or a strong library voice, **stability ~0.35–0.45, similarity_boost ~0.75, speaker boost on, clone_strength 0 (PVC only)**, and direct energy with tags, CAPS and punctuation. Keep `eleven_multilingual_v2` as a fallback when you need exact speed control, phoneme tags, or a "clean announcer" read with no surprises.

### Cited Findings
- ElevenLabs' own v4 presets: Conversational stability 0.4 / similarity 0.75; Character/Drama 0.3 / 0.8; Narration 0.7 / 0.5; News/Professional 0.8 / 0.6 — [elevenlabs/skills voice-settings](https://github.com/elevenlabs/skills/blob/main/text-to-speech/references/voice-settings.md)
- Lower stability if it sounds monotonous; reduce similarity if you hear artifacts; leave speaker boost on — [elevenlabs/skills voice-settings](https://github.com/elevenlabs/skills/blob/main/text-to-speech/references/voice-settings.md)
- `eleven_v4` = quality-first content/voiceovers; `eleven_v4_turbo` = real-time agents — [ElevenLabs v4 capabilities](https://elevenlabs.io/docs/overview/capabilities/text-to-speech/eleven-v4)
- Multilingual v2 supports `style` (0–1) and `speed` (0.7–1.2 in-app) and is recommended for stable professional content — [ElevenLabs models docs](https://elevenlabs.io/docs/overview/models), [elevenlabs/skills voice-settings](https://github.com/elevenlabs/skills/blob/main/text-to-speech/references/voice-settings.md)

### Inferences (settings are my synthesis, not vendor-published ad presets)
- **Primary ad recipe — `eleven_v4`:** stability 0.4 (drop to 0.3 for hype/UGC-style energy; raise to 0.5–0.55 for premium/luxury calm), similarity_boost 0.75, use_speaker_boost true, clone_strength 0.0 (PVC). No style/speed fields. Script tips: open with `[excited]` or a descriptive tag like `[upbeat, confident]`; CAPS the one key word ("FIFTY percent off"); ellipsis before the CTA; short sentences. Generate 3–5 takes and pick; adjust pace in the editor if it runs over 30s.
- **Fallback recipe — `eleven_multilingual_v2`:** stability 0.4–0.5, similarity_boost 0.75, style 0.2–0.35 (higher reduces stability), speed 1.05–1.10, speaker boost on. Use when you need hard timing, phoneme tags for brand names, or v4 takes are inconsistent.
- **Pronunciation:** a pronunciation dictionary with alias rules for brand/product names works on v4; use inline IPA `/.../` for tricky words.
- **Outside ElevenLabs, worth an A/B test:** Gemini 3.8 Flash TTS (style prompt control, ~$16/1M, price doubles Jan 1, 2027) and Cartesia Sonic 3.6 (explicit speed 0.6–1.5). PlayHT is gone; Hume Octave 2, OpenAI TTS and Microsoft trail well behind on AA.

### Gaps
- No vendor or independent source publishes v4 settings specifically for advertising; the ad presets above are inferred from ElevenLabs' general presets and need listening tests.
- Conflict on whether v4 accepts `speed` (one ElevenLabs page says 0.7–1.2; three others say unsupported) is unresolved; test before relying on it.
