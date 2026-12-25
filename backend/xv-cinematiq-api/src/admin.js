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

export const DEFAULT_SPOTIFY = "https://open.spotify.com/artist/4peY5jEqAYQtYiBcKdaaRL";
const SPOTIFY_RE = /^https:\/\/open\.spotify\.com\/(artist|playlist|album|track)\/[A-Za-z0-9]{22}$/;

export async function publicPlaylist(env) {
  const { results } = await env.DB.prepare("SELECT * FROM music_tracks WHERE enabled = 1 ORDER BY position, id").all();
  const spotify = await getSetting(env, "spotify_url", DEFAULT_SPOTIFY);
  const yt = await getYoutube(env);
  const byId = new Map(yt.candidates.map((c) => [c.id, c]));
  const youtube = yt.picked.filter((id) => byId.has(id)).map((id) => ({ id, title: byId.get(id).title, url: `https://www.youtube.com/watch?v=${id}` }));
  return new Response(JSON.stringify({ tracks: results.map(trackView), spotify_url: spotify, youtube }), {
    headers: { ...JSON_HEADERS, "cache-control": "public, max-age=60" },
  });
}

export async function listMusic(env) {
  const { results } = await env.DB.prepare("SELECT * FROM music_tracks ORDER BY position, id").all();
  const week = new Date(Date.now() - 6 * 864e5).toISOString().slice(0, 10);
  const stats = await env.DB.prepare(`SELECT track_id, COUNT(*) AS plays, SUM(CASE WHEN muted = 0 THEN 1 ELSE 0 END) AS audible,
    SUM(CASE WHEN day >= ? THEN 1 ELSE 0 END) AS week, COUNT(DISTINCT device_id) AS listeners FROM music_plays GROUP BY track_id`).bind(week).all();
  const by = new Map(stats.results.map((r) => [r.track_id, r]));
  const z = { plays: 0, audible: 0, week: 0, listeners: 0 };
  return json({
    spotify_url: await getSetting(env, "spotify_url", DEFAULT_SPOTIFY),
    tracks: results.map((r) => { const st = by.get(r.id) || z; return { ...trackView(r), enabled: !!r.enabled, uploaded: !!r.media_key,
      plays: st.plays, audible: st.audible || 0, muted: st.plays - (st.audible || 0), week: st.week || 0, listeners: st.listeners }; }),
  });
}

// ---------- YouTube music videos (owner picks which ones the app links to) ----------

const YT_ID = /^[A-Za-z0-9_-]{11}$/;
export function youtubeId(url) {
  const u = String(url ?? "").trim();
  if (YT_ID.test(u)) return u;
  const m = u.match(/^https:\/\/(?:www\.|m\.|music\.)?(?:youtube\.com\/(?:watch\?(?:[^#]*&)?v=|shorts\/|live\/|embed\/)|youtu\.be\/)([A-Za-z0-9_-]{11})(?:[?&#/].*)?$/);
  return m ? m[1] : null;
}

export async function getYoutube(env) {
  return { candidates: await getSetting(env, "youtube_candidates", []), picked: await getSetting(env, "youtube_picked", []) };
}

export async function youtubeData(env) {
  const y = await getYoutube(env);
  return json(y);
}

export async function saveYoutube(env, body) {
  const ids = Array.isArray(body?.picked) ? body.picked.map(String) : null;
  if (!ids) return err("Send picked as a list of video IDs.", 400);
  if (ids.length > 30) return err("Pick at most 30 videos.", 400);
  const { candidates } = await getYoutube(env);
  const known = new Set(candidates.map((c) => c.id));
  if (ids.some((id) => !known.has(id))) return err("Add a video before picking it.", 400);
  await putSetting(env, "youtube_picked", [...new Set(ids)]);
  return json(await getYoutube(env));
}

/** Adds any public YouTube video by link; its title comes from YouTube's public oEmbed. */
export async function addYoutube(env, body, f = fetch) {
  const id = youtubeId(body?.url);
  if (!id) return err("Paste a YouTube video link.", 400);
  const { candidates } = await getYoutube(env);
  if (candidates.some((c) => c.id === id)) return json(await getYoutube(env));
  if (candidates.length >= 200) return err("The list is full (200 videos).", 400);
  let title = String(body?.title ?? "").trim().slice(0, 120), channel = "";
  try {
    const r = await f(`https://www.youtube.com/oembed?format=json&url=${encodeURIComponent("https://www.youtube.com/watch?v=" + id)}`);
    if (r.ok) { const o = await r.json(); title = title || String(o.title ?? "").slice(0, 120); channel = String(o.author_name ?? "").slice(0, 60); }
    else if (r.status === 404 || r.status === 401) return err("That video isn't public on YouTube.", 400);
  } catch {}
  candidates.push({ id, title: title || id, channel });
  await putSetting(env, "youtube_candidates", candidates);
  return json(await getYoutube(env));
}

/** Owner sets the Spotify link the app shows ("Listen on Spotify"). */
export async function setSpotify(env, body) {
  const url = String(body?.url ?? "").trim().split("?")[0];
  if (!SPOTIFY_RE.test(url)) return err("Use an open.spotify.com artist, playlist, album or track link.", 400);
  await putSetting(env, "spotify_url", url);
  return json({ spotify_url: url });
}

/** The app reports each song start (muted or not). Capped per phone so counts stay honest. */
export async function recordPlay(env, device, body) {
  const trackId = Number(body?.track_id);
  if (!Number.isInteger(trackId) || trackId < 1) return err("Send track_id.", 400);
  const t = await env.DB.prepare("SELECT id FROM music_tracks WHERE id = ? AND enabled = 1").bind(trackId).first();
  if (!t) return err("Unknown song.", 404);
  const now = Date.now();
  const recent = await env.DB.prepare("SELECT COUNT(*) AS n FROM music_plays WHERE device_id = ? AND at > ?").bind(device.id, now - 864e5).first();
  if ((recent?.n ?? 0) >= 300) return json({ counted: false, reason: "daily cap" });
  const dup = await env.DB.prepare("SELECT id FROM music_plays WHERE device_id = ? AND track_id = ? AND at > ?").bind(device.id, trackId, now - 30_000).first();
  if (dup) return json({ counted: false, reason: "duplicate" });
  await env.DB.prepare("INSERT INTO music_plays (track_id, device_id, muted, day, at) VALUES (?, ?, ?, ?, ?)")
    .bind(trackId, device.id, body?.muted === true ? 1 : 0, new Date(now).toISOString().slice(0, 10), now).run();
  return json({ counted: true }, 201);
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
