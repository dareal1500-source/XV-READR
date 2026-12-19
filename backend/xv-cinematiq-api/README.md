# XV Cinematiq API (Cloudflare Worker)

Live at **https://xv-cinematiq-api.xvindustries.workers.dev**

The server between the Android app and the render pipeline. The app holds only a random
device token. Provider keys (HeyGen, ElevenLabs, Airtable) stay in Make, and the Make
webhook URL and its key stay in this Worker.

```
App ──HTTPS──> Worker (D1: devices, jobs) ──> Make gateway 7378476 ──> Airtable Episodes_Master (Status=Render)
                                                          Make 7372121 (hourly): ElevenLabs voice ──> HeyGen 9:16 video
                                                          Make 7372122 (hourly): collect finished video URL
App polls GET /v1/renders/:id ──> Worker asks the gateway for status (at most once a minute per job)
```

## Endpoints

| Method | Path | Who | What |
|---|---|---|---|
| GET | `/` | public | Landing page |
| GET | `/privacy` | public | Privacy policy (use this URL in the Play listing) |
| GET | `/annex` | public | Web portal annex (checkout opens when a Stripe link is set) |
| GET | `/v1/health` | public | Launch date and whether it has launched |
| GET | `/v1/catalog` | public | Stock voices, stock avatars, tier limits |
| POST | `/v1/devices` | public | Issues a device ID and token (5 new devices per network per day) |
| POST | `/v1/renders` | device | Queues a render |
| GET | `/v1/renders` | device | Last 20 renders for this device |
| GET | `/v1/renders/{job_id}` | device | One render's status and video URL |
| POST | `/v1/admin/tier` | owner | Sets a device's tier (until Stripe checkout is wired) |
| POST | `/v1/chat` | device | Lil XV chat, streamed as server-sent events (`text` pieces, then `done` or `error`) |
| POST | `/v1/chat/summarize` | device | Folds older messages into a short summary (Haiku 5.5) |
| POST | `/v1/chat/report` | device | Report an AI reply (Google Play AI-generated content policy) |
| POST | `/v1/ai/{script,hooks,captions,clips,monetize}` | device | Studio tools; return structured JSON |
| GET/PUT | `/v1/memory` | device | The creator's Lil XV memory (pins + summary), stored per device |
| GET | `/v1/admin/ai` | owner | AI usage by model (for the 70/30 split), reports, whether the key is set |
| POST | `/v1/admin/ai/check` | owner | Live test that the Anthropic key works |

Owner requests add the header `X-Owner-Key`. The key is a Worker secret, `OWNER_KEY`.

## Rules the Worker enforces

- **Private until launch:** before midnight US Central on `LAUNCH_DATE` (2026-12-31), only owner renders are accepted.
- **Stock likeness only for customers:** 6 premade ElevenLabs voices and 2 stock HeyGen avatars. The owner's own avatar and voice clone are owner-only.
- **Tier limits:** Lite 1 render/day and 600 characters; Creator Supreme 10/day and 3,000; Enterprise 40/day and 6,000. Owner: no daily limit, 10,000 characters.
- **Spend cap:** `DAILY_GLOBAL_CAP` (20) customer renders per day across all devices. Each render costs about $0.50 of HeyGen API credit.
- Tokens are stored only as SHA-256 hashes, and owner-key checks use a constant-time compare.

## Configuration

| Binding | Type | Value |
|---|---|---|
| `DB` | D1 | `xv-cinematiq-api` (`8caad4cf-8b5d-45e4-87fe-6f9d196c2478`) |
| `LAUNCH_DATE` | var | `2026-12-31` |
| `DAILY_GLOBAL_CAP` | var | `20` |
| `MAKE_GATEWAY_URL` | var | Make webhook 3165819 |
| `MAKE_GATEWAY_KEY` | secret | shared with the Make gateway's filter |
| `OWNER_KEY` | secret | the owner's key (pasted into the app's Owner Motherboard) |
| `ANTHROPIC_API_KEY` | secret | Claude key for Lil XV. Must be a **Secret**, never plain text |
| `AI_DAILY_GLOBAL_CAP` | var | `5000` customer Lil XV calls per day across all devices |

## Lil XV (Claude)

`src/lilxv.js` holds the rules (tested in Node), `src/claude.js` the handlers (official `@anthropic-ai/sdk`).

- Model by tier, chosen on the server: Lite → `claude-haiku-5-5` (effort low, 30 chats/day),
  Creator Supreme → `claude-sonnet-5-5` (medium, 400/day), Enterprise Empire → `claude-opus-5-5` (medium, 2,000/day). Owner: any of the three, no cap.
- The frozen Lil XV system prompt is the cached prefix of every request; mode, depth, pins and the thread summary go after it.
- Sonnet and Opus requests opt into server-side refusal fallbacks (`fallbacks: "default"`).
- Every call writes a row to `ai_usage` (tokens incl. cache reads/writes) for tier caps and the revenue split.

## Build and deploy

The Worker is bundled because it imports the SDK:

```
npm install
npm test
npx esbuild src/index.js --bundle --format=esm --platform=neutral --target=es2022 \
  --main-fields=module,main --conditions=worker,browser --loader:.html=text --minify --outfile=dist/worker.js
```

Upload `dist/worker.js` as module `worker.js` with the bindings above and `keep_bindings: ["secret_text"]`
so the secrets survive the upload.

Schema: `schema.sql`. Tests: `npm test` (Node 20+, no dependencies).

The Worker was deployed through the Cloudflare API (script upload with the bindings above).
To redeploy from a computer, create a `cf` project or upload `src/` again with the same
bindings; do not commit the secrets.
