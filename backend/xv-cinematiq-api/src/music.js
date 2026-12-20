// Mi$ta1500 in-app music: pure rules for the playlist and audio uploads.

export const MEDIA_ORIGIN = "https://xv-media.xvindustries.workers.dev";
export const MAX_AUDIO_BYTES = 24000000; // the media store's per-file limit
const URL_HOSTS = ["xv-media.xvindustries.workers.dev", "cdn.shopify.com"];

/** Recognizes MP3 (ID3 tag or MPEG frame sync) and M4A/AAC (an MP4 "ftyp" box). */
export function sniffAudio(bytes) {
  const b = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  if (b.length < 12) return null;
  if (b[0] === 0x49 && b[1] === 0x44 && b[2] === 0x33) return "mp3";
  if (b[0] === 0xff && (b[1] & 0xe0) === 0xe0) return "mp3";
  if (b[4] === 0x66 && b[5] === 0x74 && b[6] === 0x79 && b[7] === 0x70) return "m4a";
  return null;
}

export function cleanTitle(t) {
  return String(t ?? "").replace(/\s+/g, " ").trim().slice(0, 100);
}

/** A track added by link: a title and an https audio link on XV's media store or Shopify files. */
export function validateTrack(body) {
  const title = cleanTitle(body?.title);
  const url = String(body?.url ?? "").trim();
  if (!title) return { ok: false, error: "Give the song a title." };
  let u;
  try { u = new URL(url); } catch { return { ok: false, error: "Send the song's https link." }; }
  if (u.protocol !== "https:" || !URL_HOSTS.includes(u.hostname)) {
    return { ok: false, error: "Upload the song here, or use a link from XV media or Shopify files." };
  }
  if (!/\.(mp3|m4a)$/i.test(u.pathname)) return { ok: false, error: "The link must end in .mp3 or .m4a." };
  return { ok: true, track: { title, url: u.toString() } };
}

/** Public playlist shape the app reads. */
export function trackView(r) {
  return { id: r.id, title: r.title, artist: r.artist || "Mi$ta1500", url: r.url };
}

/** New order from a list of ids: every current id exactly once. */
export function validateOrder(ids, existing) {
  if (!Array.isArray(ids) || ids.length !== existing.length) return { ok: false, error: "Send every track id once." };
  const set = new Set(ids.map(Number));
  if (set.size !== existing.length || existing.some((id) => !set.has(id))) return { ok: false, error: "Send every track id once." };
  return { ok: true, ids: ids.map(Number) };
}
