// Direct provider connections: ElevenLabs (voice), HeyGen (video) and Zernio (social posting).
// Keys live only in Worker secrets: ELEVENLABS_API_KEY, HEYGEN_API_KEY, ZERNIO_API_KEY.
// Every function takes `f` (fetch) so Node tests can run them against fakes.

export const HEYGEN = "https://api.heygen.com";
export const HEYGEN_UPLOAD = "https://upload.heygen.com";
export const ELEVEN = "https://api.elevenlabs.io";
export const ZERNIO = "https://zernio.com/api";
export const ELEVEN_MODEL = "eleven_multilingual_v2";

/** The provider keys the platform uses, with where each is made. Never returns a key's value. */
export const KEYS = [
  { name: "ANTHROPIC_API_KEY", label: "Lil XV (Claude)", where: "console.anthropic.com → API Keys" },
  { name: "ELEVENLABS_API_KEY", label: "Voice (ElevenLabs)", where: "elevenlabs.io → Developers → API Keys" },
  { name: "HEYGEN_API_KEY", label: "Video (HeyGen)", where: "app.heygen.com → Settings → API" },
  { name: "ZERNIO_API_KEY", label: "Social posting (Zernio)", where: "zernio.com → Settings → API Keys" },
  { name: "MAKE_GATEWAY_KEY", label: "Make backup pipeline", where: "already set" },
];

export function keyOf(env, name) {
  const k = String(env?.[name] ?? "").trim();
  return k && !/^(YOUR_|MY_|PLACEHOLDER|DEFAULT_VALUE)/i.test(k) ? k : "";
}

export function keyStatus(env) {
  return KEYS.map((k) => ({ name: k.name, label: k.label, where: k.where, set: !!keyOf(env, k.name) }));
}

/** Direct renders need both the voice and the video key; otherwise renders use the Make pipeline. */
export function directRenderReady(env) {
  return !!(keyOf(env, "ELEVENLABS_API_KEY") && keyOf(env, "HEYGEN_API_KEY"));
}

export class ProviderError extends Error {
  constructor(provider, status, message) {
    super(`${provider}: ${message}`);
    this.provider = provider;
    this.status = status;
  }
}

async function failText(res) {
  const t = await res.text().catch(() => "");
  try {
    const j = JSON.parse(t);
    const m = j?.error?.message ?? j?.detail?.message ?? j?.detail ?? j?.message ?? j?.error;
    return String(typeof m === "string" ? m : JSON.stringify(m ?? j)).slice(0, 240);
  } catch {
    return t.slice(0, 240) || `HTTP ${res.status}`;
  }
}

/** Plain words for a provider failure the owner can act on. */
export function explain(provider, status, message = "") {
  if (status === 401 || status === 403) return `${provider} refused the key. Make a new key and save it again.`;
  if (status === 402 || /credit|quota|insufficient|balance/i.test(message)) return `${provider} is out of credits.`;
  if (status === 429) return `${provider} is busy (rate limit). Try again in a minute.`;
  return `${provider} error${status ? ` ${status}` : ""}: ${message}`.slice(0, 260);
}

// ---------- ElevenLabs ----------

/** Text to speech. Returns MP3 bytes. */
export async function elevenTts(env, f, { voice_id, text }) {
  const res = await f(`${ELEVEN}/v1/text-to-speech/${encodeURIComponent(voice_id)}?output_format=mp3_44100_128`, {
    method: "POST",
    headers: { "xi-api-key": keyOf(env, "ELEVENLABS_API_KEY"), "content-type": "application/json", accept: "audio/mpeg" },
    body: JSON.stringify({ text, model_id: ELEVEN_MODEL }),
  });
  if (!res.ok) throw new ProviderError("ElevenLabs", res.status, await failText(res));
  const buf = await res.arrayBuffer();
  if (buf.byteLength < 1000) throw new ProviderError("ElevenLabs", 0, "returned no audio");
  return buf;
}

export async function checkEleven(env, f) {
  if (!keyOf(env, "ELEVENLABS_API_KEY")) return { ok: false, error: "Not set." };
  const res = await f(`${ELEVEN}/v1/user/subscription`, { headers: { "xi-api-key": keyOf(env, "ELEVENLABS_API_KEY") } });
  if (!res.ok) {
    const msg = await failText(res);
    // A key limited to text-to-speech can't read the subscription but still works for renders.
    if (res.status === 401 && /permission|missing_permissions/i.test(msg)) return { ok: true, note: "Key works for voice only (can't read the plan)." };
    return { ok: false, error: explain("ElevenLabs", res.status, msg) };
  }
  const j = await res.json();
  const left = Number(j.character_limit ?? 0) - Number(j.character_count ?? 0);
  return { ok: true, plan: j.tier ?? null, characters_left: Number.isFinite(left) ? left : null };
}

// ---------- HeyGen ----------

export async function heygenUploadAudio(env, f, bytes) {
  const res = await f(`${HEYGEN_UPLOAD}/v1/asset`, {
    method: "POST",
    headers: { "x-api-key": keyOf(env, "HEYGEN_API_KEY"), "content-type": "audio/mpeg" },
    body: bytes,
  });
  if (!res.ok) throw new ProviderError("HeyGen", res.status, await failText(res));
  const j = await res.json();
  const id = j?.data?.id;
  if (!id) throw new ProviderError("HeyGen", 0, "upload returned no asset id");
  return id;
}

/** Body for a 1080x1920 captioned talking video from an avatar (or photo avatar) and an audio asset. */
export function heygenVideoBody({ avatar_id, avatar_type, audio_asset_id, title }) {
  const character = avatar_type === "talking_photo"
    ? { type: "talking_photo", talking_photo_id: avatar_id }
    : { type: "avatar", avatar_id, avatar_style: "normal" };
  return {
    title: String(title).slice(0, 100),
    caption: true,
    dimension: { width: 1080, height: 1920 },
    video_inputs: [{ character, voice: { type: "audio", audio_asset_id } }],
  };
}

export async function heygenGenerate(env, f, job) {
  const post = (body) => f(`${HEYGEN}/v2/video/generate`, {
    method: "POST",
    headers: { "x-api-key": keyOf(env, "HEYGEN_API_KEY"), "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  let res = await post(heygenVideoBody(job));
  if (!res.ok) {
    const msg = await failText(res);
    // An ID saved as a regular avatar may really be a photo avatar: try once the other way.
    if (res.status === 400 && /avatar|talking.?photo|not.?found/i.test(msg)) {
      const other = job.avatar_type === "talking_photo" ? "avatar" : "talking_photo";
      res = await post(heygenVideoBody({ ...job, avatar_type: other }));
      if (!res.ok) throw new ProviderError("HeyGen", res.status, await failText(res));
    } else {
      throw new ProviderError("HeyGen", res.status, msg);
    }
  }
  const j = await res.json();
  const id = j?.data?.video_id;
  if (!id) throw new ProviderError("HeyGen", 0, "no video id returned");
  return id;
}

export function mapHeygenStatus(s) {
  switch (s) {
    case "completed": return "ready";
    case "failed": return "failed";
    case "processing": return "rendering";
    default: return "queued"; // pending, waiting
  }
}

export async function heygenStatus(env, f, videoId) {
  const res = await f(`${HEYGEN}/v1/video_status.get?video_id=${encodeURIComponent(videoId)}`, {
    headers: { "x-api-key": keyOf(env, "HEYGEN_API_KEY") },
  });
  if (!res.ok) throw new ProviderError("HeyGen", res.status, await failText(res));
  const d = (await res.json())?.data ?? {};
  const status = mapHeygenStatus(d.status);
  const raw = d.video_url_caption || d.video_url || "";
  const url = typeof raw === "string" && raw.startsWith("https://") ? raw : null;
  const error = d.error ? String(d.error.message ?? d.error.detail ?? JSON.stringify(d.error)).slice(0, 200) : null;
  return { status: status === "ready" && !url ? "rendering" : status, url, error };
}

export async function checkHeygen(env, f) {
  if (!keyOf(env, "HEYGEN_API_KEY")) return { ok: false, error: "Not set." };
  const res = await f(`${HEYGEN}/v2/user/remaining_quota`, { headers: { "x-api-key": keyOf(env, "HEYGEN_API_KEY") } });
  if (!res.ok) return { ok: false, error: explain("HeyGen", res.status, await failText(res)) };
  const d = (await res.json())?.data ?? {};
  return { ok: true, remaining_quota: d.remaining_quota ?? null };
}

/** HeyGen's avatar list (stock + the account's own), for picking customer stock avatars. */
export async function heygenAvatars(env, f) {
  const res = await f(`${HEYGEN}/v2/avatars`, { headers: { "x-api-key": keyOf(env, "HEYGEN_API_KEY") } });
  if (!res.ok) throw new ProviderError("HeyGen", res.status, await failText(res));
  const d = (await res.json())?.data ?? {};
  const avatars = (d.avatars ?? []).slice(0, 400).map((a) => ({
    id: a.avatar_id, name: a.avatar_name, type: "avatar", preview: a.preview_image_url ?? null,
  }));
  const photos = (d.talking_photos ?? []).slice(0, 100).map((a) => ({
    id: a.talking_photo_id, name: a.talking_photo_name, type: "talking_photo", preview: a.preview_image_url ?? null,
  }));
  return [...avatars, ...photos].filter((a) => a.id && a.name);
}

/** Full direct render: voice from ElevenLabs, then a HeyGen video. Returns the HeyGen video id. */
export async function directRender(env, f, job) {
  const audio = await elevenTts(env, f, { voice_id: job.voice_id, text: job.script });
  const assetId = await heygenUploadAudio(env, f, audio);
  return heygenGenerate(env, f, { avatar_id: job.avatar_id, avatar_type: job.avatar_type, audio_asset_id: assetId, title: job.title });
}

// ---------- Zernio ----------

const PLATFORMS = ["tiktok", "instagram", "youtube", "facebook", "twitter", "threads", "linkedin", "pinterest", "bluesky", "snapchat", "googlebusiness", "reddit"];
export const AI_LABEL = "Made with AI";

function zHeaders(env) {
  return { authorization: `Bearer ${keyOf(env, "ZERNIO_API_KEY")}`, "content-type": "application/json" };
}

export async function zernioAccounts(env, f) {
  const res = await f(`${ZERNIO}/v1/accounts`, { headers: zHeaders(env) });
  if (!res.ok) throw new ProviderError("Zernio", res.status, await failText(res));
  const j = await res.json();
  return (j.accounts ?? []).map((a) => ({
    id: a._id ?? a.id, platform: a.platform, name: a.username ?? a.displayName ?? a.name ?? "",
  })).filter((a) => a.id && PLATFORMS.includes(a.platform));
}

export async function checkZernio(env, f) {
  if (!keyOf(env, "ZERNIO_API_KEY")) return { ok: false, error: "Not set." };
  try {
    const accounts = await zernioAccounts(env, f);
    return { ok: true, accounts: accounts.length };
  } catch (e) {
    return { ok: false, error: explain("Zernio", e.status, e.message) };
  }
}

/**
 * Builds a Zernio post from the admin console's form. AI content always carries the
 * "Made with AI" label. `accounts` is the live account list, so each id gets its platform.
 */
export function buildZernioPost(input, accounts) {
  const video = String(input?.video_url ?? "").trim();
  if (!/^https:\/\/[^\s]+$/.test(video)) return { ok: false, error: "Send the video's https link." };
  let caption = String(input?.caption ?? "").trim();
  if (!caption) return { ok: false, error: "Write a caption." };
  if (input?.ai !== false && !caption.toLowerCase().includes(AI_LABEL.toLowerCase())) caption = `${caption}\n\n${AI_LABEL}`;
  if (caption.length > 2200) return { ok: false, error: "Caption is too long (2,200 characters max)." };
  const ids = Array.isArray(input?.account_ids) ? [...new Set(input.account_ids.map(String))] : [];
  if (!ids.length) return { ok: false, error: "Pick at least one account." };
  const platforms = [];
  for (const id of ids) {
    const a = accounts.find((x) => x.id === id);
    if (!a) return { ok: false, error: "One of the picked accounts isn't connected in Zernio." };
    platforms.push({ platform: a.platform, accountId: a.id });
  }
  const body = { content: caption, mediaItems: [{ type: "video", url: video }], platforms };
  const when = String(input?.schedule_at ?? "").trim();
  if (when) {
    if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2})?$/.test(when)) return { ok: false, error: "Schedule time looks wrong." };
    body.scheduledFor = when.length === 16 ? `${when}:00` : when;
    body.timezone = "America/Chicago";
  } else {
    body.publishNow = true;
  }
  return { ok: true, body };
}

export async function zernioPost(env, f, body, idempotencyKey) {
  const res = await f(`${ZERNIO}/v1/posts`, {
    method: "POST",
    headers: { ...zHeaders(env), "idempotency-key": idempotencyKey },
    body: JSON.stringify(body),
  });
  if (!res.ok && res.status !== 409) throw new ProviderError("Zernio", res.status, await failText(res));
  const j = await res.json().catch(() => ({}));
  const p = j.post ?? {};
  return {
    post_id: p._id ?? null,
    status: res.status === 409 ? "duplicate" : (p.status ?? "submitted"),
    links: (p.platforms ?? []).map((x) => ({ platform: x.platform, status: x.status, url: x.platformPostUrl ?? null })),
  };
}
