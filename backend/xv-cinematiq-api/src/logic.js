// Pure rules for the XV Cinematiq API. No Cloudflare APIs here, so Node can test them.

export const TIERS = {
  LITE_FREE: { rendersPerDay: 1, maxScriptChars: 600 },
  CREATOR_SUPREME_500: { rendersPerDay: 10, maxScriptChars: 3000 },
  ENTERPRISE_2500: { rendersPerDay: 40, maxScriptChars: 6000 },
};

// Stock ElevenLabs premade voices customers may pick. The owner's own clone is never offered.
export const STOCK_VOICES = [
  { id: "TX3LPaxmHKxFdv7VOQHJ", name: "Liam (energetic creator)" },
  { id: "EXAVITQu4vr4xnSDxMaL", name: "Sarah (confident)" },
  { id: "CwhRBWXzGAHq8TQ4Fs17", name: "Roger (laid-back)" },
  { id: "FGY2WhTYpPnrIDTdsKH5", name: "Laura (upbeat)" },
  { id: "JBFqnCBsd6RMkjVDRZzb", name: "George (storyteller)" },
  { id: "SAz9YHcvj6GT2YYXdXww", name: "River (neutral)" },
];

// Marc's own HeyGen avatars (MISTA1500, Northside 1500, DA ONE5). Owner renders only, and only
// with Marc's own voice clone. They can never be offered to customers.
export const MARC_AVATARS = [
  "6b435879784e41fcbdcb8c036234fef9",
  "532f14972001496b817a866b713be7a0",
  "c97bea51ec034a28a7ac347f83996373",
];

// Customer avatars are HeyGen stock avatars the owner picks in the admin console (saved in D1).
// None are built in, so a customer can never be handed one of Marc's avatars by default.
export const STOCK_AVATARS = [];

/** Cleans the owner's stock-avatar list: at most 12, valid IDs, never one of Marc's avatars. */
export function validateStockAvatars(list) {
  if (!Array.isArray(list)) return { ok: false, error: "Send avatars as a list." };
  if (list.length > 12) return { ok: false, error: "Pick at most 12 stock avatars." };
  const out = [];
  for (const a of list) {
    const id = String(a?.id ?? "");
    const name = String(a?.name ?? "").trim().slice(0, 40);
    const type = a?.type === "talking_photo" ? "talking_photo" : "avatar";
    if (!/^[A-Za-z0-9_-]{8,80}$/.test(id) || !name) return { ok: false, error: "Each avatar needs an ID and a name." };
    if (MARC_AVATARS.includes(id)) return { ok: false, error: "Marc's own avatars can't be stock avatars." };
    if (!out.some((x) => x.id === id)) out.push({ id, name, type });
  }
  return { ok: true, avatars: out };
}

// Owner defaults: Marc's own HeyGen avatar and ElevenLabs voice clone (owner renders only).
export const OWNER_AVATAR = "c97bea51ec034a28a7ac347f83996373";
export const OWNER_VOICE = "yEf9bHTYZwVmU2tKh8yS";

const ID_RE = /^[A-Za-z0-9_-]{8,80}$/;

export function isLaunched(launchDate, now = new Date()) {
  // Launch is midnight US Central (UTC-6) on the launch date.
  const start = new Date(`${launchDate}T06:00:00Z`);
  return now.getTime() >= start.getTime();
}

export function utcDay(now = new Date()) {
  return now.toISOString().slice(0, 10);
}

/** Validates a render request. Returns { ok, error?, job? } with clean fields. */
export function validateRender(body, { tier, isOwner, stockAvatars = STOCK_AVATARS }) {
  if (!body || typeof body !== "object") return { ok: false, error: "Send JSON." };
  const title = String(body.title ?? "").trim().replace(/\s+/g, " ");
  const script = String(body.script ?? "").trim();
  if (title.length < 1 || title.length > 120) return { ok: false, error: "Title must be 1 to 120 characters." };
  if (script.length < 10) return { ok: false, error: "Script must be at least 10 characters." };
  const limits = TIERS[tier] ?? TIERS.LITE_FREE;
  const maxChars = isOwner ? 10000 : limits.maxScriptChars;
  if (script.length > maxChars) return { ok: false, error: `Script is too long for your tier (max ${maxChars} characters).` };

  let voice = body.voice_id ? String(body.voice_id) : "";
  let avatar = body.avatar_id ? String(body.avatar_id) : "";
  if ((voice && !ID_RE.test(voice)) || (avatar && !ID_RE.test(avatar))) return { ok: false, error: "Bad voice or avatar ID." };
  let avatarType = "avatar";
  if (isOwner) {
    avatar ||= OWNER_AVATAR;
    voice ||= MARC_AVATARS.includes(avatar) ? OWNER_VOICE : STOCK_VOICES[0].id;
    if (MARC_AVATARS.includes(avatar) && voice !== OWNER_VOICE) {
      return { ok: false, error: "Your own avatars only speak with your own voice clone." };
    }
    avatarType = stockAvatars.find((a) => a.id === avatar)?.type ?? "avatar";
  } else {
    const usable = stockAvatars.filter((a) => !MARC_AVATARS.includes(a.id));
    if (!usable.length) return { ok: false, error: "Stock avatars are still being set up. Try again soon." };
    voice ||= STOCK_VOICES[0].id;
    avatar ||= usable[0].id;
    if (!STOCK_VOICES.some((v) => v.id === voice)) return { ok: false, error: "Pick one of the stock voices." };
    const pick = usable.find((a) => a.id === avatar);
    if (!pick) return { ok: false, error: "Pick one of the stock avatars." };
    avatarType = pick.type ?? "avatar";
  }
  return { ok: true, job: { title, script, voice_id: voice, avatar_id: avatar, avatar_type: avatarType } };
}

/** Maps the Airtable Status to what the app shows. */
export function mapStatus(airtableStatus) {
  switch (airtableStatus) {
    case "Render": return "queued";
    case "Processing": return "rendering";
    case "Ready_For_Distribution":
    case "Published": return "ready";
    case "Render_Failed": return "failed";
    default: return "queued";
  }
}

export function isFinal(status) {
  return status === "ready" || status === "failed";
}

export function isTier(t) {
  return Object.prototype.hasOwnProperty.call(TIERS, t);
}
