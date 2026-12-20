// Owner admin platform: the web console at /admin and the owner-only API behind it.
// Every handler here is called only after the owner key check in index.js.
import {
  keyStatus, keyOf, checkEleven, checkHeygen, checkZernio, heygenAvatars, zernioAccounts,
  buildZernioPost, zernioPost, directRenderReady, ProviderError, explain,
} from "./providers.js";
import { sniffAudio, cleanTitle, validateTrack, trackView, validateOrder, MEDIA_ORIGIN, MAX_AUDIO_BYTES } from "./music.js";
import { validateStockAvatars, MARC_AVATARS } from "./logic.js";

const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const json = (data, status = 200) => new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });
const err = (message, status) => json({ error: message }, status);

function randomHex(bytes) {
  return [...crypto.getRandomValues(new Uint8Array(bytes))].map((b) => b.toString(16).padStart(2, "0")).join("");
}

export async function getSetting(env, key, fallback) {
  const r = await env.DB.prepare("SELECT value FROM settings WHERE key = ?").bind(key).first();
  if (!r) return fallback;
  try { return JSON.parse(r.value); } catch { return fallback; }
}

async function putSetting(env, key, value) {
  await env.DB.prepare("INSERT INTO settings (key, value, updated_at) VALUES (?, ?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at")
    .bind(key, JSON.stringify(value), Date.now()).run();
}

/** Customer stock avatars, never including Marc's own. */
export async function stockAvatars(env) {
  const list = await getSetting(env, "stock_avatars", []);
  return Array.isArray(list) ? list.filter((a) => a?.id && !MARC_AVATARS.includes(a.id)) : [];
}

// ---------- Keys ----------

export function keys(env) {
  return json(keysData(env));
}

export async function checkKeys(env, f = fetch) {
  const [eleven, heygen, zernio] = await Promise.all([
    checkEleven(env, f).catch((e) => ({ ok: false, error: String(e.message ?? e).slice(0, 200) })),
    checkHeygen(env, f).catch((e) => ({ ok: false, error: String(e.message ?? e).slice(0, 200) })),
    checkZernio(env, f).catch((e) => ({ ok: false, error: String(e.message ?? e).slice(0, 200) })),
  ]);
  return json({ ELEVENLABS_API_KEY: eleven, HEYGEN_API_KEY: heygen, ZERNIO_API_KEY: zernio });
}

// ---------- Music ----------

export async function publicPlaylist(env) {
  const { results } = await env.DB.prepare("SELECT * FROM music_tracks WHERE enabled = 1 ORDER BY position, id").all();
  return new Response(JSON.stringify({ tracks: results.map(trackView) }), {
    headers: { ...JSON_HEADERS, "cache-control": "public, max-age=60" },
  });
}

export async function listMusic(env) {
  const { results } = await env.DB.prepare("SELECT * FROM music_tracks ORDER BY position, id").all();
  return json({ tracks: results.map((r) => ({ ...trackView(r), enabled: !!r.enabled, uploaded: !!r.media_key })) });
}

async function nextPosition(env) {
  const r = await env.DB.prepare("SELECT COALESCE(MAX(position), 0) + 1 AS p FROM music_tracks").first();
  return r?.p ?? 1;
}

export async function addTrack(env, body) {
  const v = validateTrack(body);
  if (!v.ok) return err(v.error, 400);
  await env.DB.prepare("INSERT INTO music_tracks (title, url, position, created_at) VALUES (?, ?, ?, ?)")
    .bind(v.track.title, v.track.url, await nextPosition(env), Date.now()).run();
  return listMusic(env);
}

/** POST /v1/admin/music/upload?title=...  body: the MP3/M4A file itself. */
export async function uploadTrack(request, env, url) {
  if (!env.MEDIA) return err("The media store isn't connected to this Worker.", 500);
  const title = cleanTitle(url.searchParams.get("title"));
  if (!title) return err("Give the song a title.", 400);
  const len = Number(request.headers.get("content-length") ?? 0);
  if (len > MAX_AUDIO_BYTES) return err("That file is over 24 MB. Upload the MP3 version.", 413);
  const buf = await request.arrayBuffer();
  if (buf.byteLength > MAX_AUDIO_BYTES) return err("That file is over 24 MB. Upload the MP3 version.", 413);
  const kind = sniffAudio(new Uint8Array(buf, 0, Math.min(16, buf.byteLength)));
  if (!kind) return err("That isn't an MP3 or M4A file. WAV files are too big: export an MP3.", 400);
  const key = `mus-${randomHex(8)}.${kind}`;
  await env.MEDIA.put(key, buf);
  const trackUrl = `${MEDIA_ORIGIN}/m/${key}`;
  await env.DB.prepare("INSERT INTO music_tracks (title, url, media_key, position, created_at) VALUES (?, ?, ?, ?, ?)")
    .bind(title, trackUrl, key, await nextPosition(env), Date.now()).run();
  return listMusic(env);
}

export async function deleteTrack(env, id) {
  const r = await env.DB.prepare("SELECT media_key FROM music_tracks WHERE id = ?").bind(id).first();
  if (!r) return err("Track not found.", 404);
  await env.DB.prepare("DELETE FROM music_tracks WHERE id = ?").bind(id).run();
  if (r.media_key && env.MEDIA) await env.MEDIA.delete(r.media_key);
  return listMusic(env);
}

export async function toggleTrack(env, id) {
  const r = await env.DB.prepare("UPDATE music_tracks SET enabled = 1 - enabled WHERE id = ?").bind(id).run();
  if (!r.meta?.changes) return err("Track not found.", 404);
  return listMusic(env);
}

export async function orderTracks(env, body) {
  const { results } = await env.DB.prepare("SELECT id FROM music_tracks").all();
  const v = validateOrder(body?.ids, results.map((r) => r.id));
  if (!v.ok) return err(v.error, 400);
  await env.DB.batch(v.ids.map((id, i) => env.DB.prepare("UPDATE music_tracks SET position = ? WHERE id = ?").bind(i + 1, id)));
  return listMusic(env);
}

// ---------- Stock avatars ----------

export async function avatars(env, f = fetch) {
  const chosen = await stockAvatars(env);
  let heygen = null;
  let heygen_error = null;
  if (keyOf(env, "HEYGEN_API_KEY")) {
    try {
      heygen = (await heygenAvatars(env, f)).map((a) => ({ ...a, marc: MARC_AVATARS.includes(a.id) }));
    } catch (e) {
      heygen_error = e instanceof ProviderError ? explain("HeyGen", e.status, e.message) : "Couldn't reach HeyGen.";
    }
  } else {
    heygen_error = "Save the HeyGen key to browse HeyGen's avatars.";
  }
  return json({ stock: chosen, heygen, heygen_error });
}

export async function saveAvatars(env, body) {
  const v = validateStockAvatars(body?.avatars);
  if (!v.ok) return err(v.error, 400);
  await putSetting(env, "stock_avatars", v.avatars);
  return json({ stock: v.avatars });
}

// ---------- Renders and devices ----------

export async function renders(env) {
  const { results } = await env.DB.prepare(
    "SELECT id, device_id, title, status, video_url, error, created_at, is_owner, provider FROM jobs ORDER BY created_at DESC LIMIT 100",
  ).all();
  return json({ renders: results });
}

export async function devices(env) {
  const { results } = await env.DB.prepare(
    "SELECT d.id, d.tier, d.created_at, (SELECT COUNT(*) FROM jobs j WHERE j.device_id = d.id) AS renders, (SELECT COUNT(*) FROM ai_usage u WHERE u.device_id = d.id) AS lil_xv FROM devices d ORDER BY d.created_at DESC LIMIT 200",
  ).all();
  return json({ devices: results.filter((d) => d.id !== OWNER_CONSOLE_DEVICE) });
}

/** A fixed device row for renders started from the admin console. */
export const OWNER_CONSOLE_DEVICE = "dev_000000000000000000000000";

export async function ensureConsoleDevice(env) {
  await env.DB.prepare("INSERT OR IGNORE INTO devices (id, token_hash, tier, created_at, ip_hash) VALUES (?, ?, 'ENTERPRISE_2500', ?, NULL)")
    .bind(OWNER_CONSOLE_DEVICE, "owner-console-no-token", Date.now()).run();
  return { id: OWNER_CONSOLE_DEVICE, tier: "ENTERPRISE_2500" };
}

// ---------- Social posting (Zernio) ----------

export async function socialAccounts(env, f = fetch) {
  if (!keyOf(env, "ZERNIO_API_KEY")) return err("Save the Zernio key first.", 409);
  try {
    return json({ accounts: await zernioAccounts(env, f) });
  } catch (e) {
    return err(e instanceof ProviderError ? explain("Zernio", e.status, e.message) : "Couldn't reach Zernio.", 502);
  }
}

export async function socialPost(env, body, f = fetch) {
  if (!keyOf(env, "ZERNIO_API_KEY")) return err("Save the Zernio key first.", 409);
  let accounts;
  try {
    accounts = await zernioAccounts(env, f);
  } catch (e) {
    return err(e instanceof ProviderError ? explain("Zernio", e.status, e.message) : "Couldn't reach Zernio.", 502);
  }
  const v = buildZernioPost(body, accounts);
  if (!v.ok) return err(v.error, 400);
  const idem = /^[A-Za-z0-9-]{16,64}$/.test(String(body?.request_id ?? "")) ? body.request_id : crypto.randomUUID();
  try {
    const out = await zernioPost(env, f, v.body, idem);
    await env.DB.prepare("INSERT INTO social_posts (post_id, video_url, caption, accounts, status, links, scheduled_for, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
      .bind(out.post_id, v.body.mediaItems[0].url, v.body.content, JSON.stringify(v.body.platforms), out.status, JSON.stringify(out.links), v.body.scheduledFor ?? null, Date.now()).run();
    return json(out, 201);
  } catch (e) {
    return err(e instanceof ProviderError ? explain("Zernio", e.status, e.message) : "Couldn't reach Zernio.", 502);
  }
}

export async function socialHistory(env) {
  const { results } = await env.DB.prepare("SELECT * FROM social_posts ORDER BY created_at DESC LIMIT 50").all();
  return json({
    posts: results.map((p) => ({ ...p, accounts: safeParse(p.accounts, []), links: safeParse(p.links, []) })),
  });
}

function safeParse(s, d) {
  try { return JSON.parse(s); } catch { return d; }
}

// ---------- Hooks into index.js (render, tier and ad handlers live there) ----------

export const hooks = {};
export const startRenderHook = (env, device, body) => hooks.startRender(env, device, true, body);
export const renderStatusHook = (env, jobId) => hooks.getRender(env, { id: OWNER_CONSOLE_DEVICE }, jobId);
export const setTierHook = (env, body) => hooks.setTier(env, body);
export const adsHook = (env, url) => hooks.listAds(env, url);
export const reviewAdHook = (env, body) => hooks.reviewAd(env, body);

export function keysData(env) {
  return { keys: keyStatus(env), direct_renders: directRenderReady(env), render_path: directRenderReady(env) ? "direct (ElevenLabs + HeyGen)" : "Make pipeline" };
}
