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

// Stock HeyGen avatars customers may pick.
export const STOCK_AVATARS = [
  { id: "6b435879784e41fcbdcb8c036234fef9", name: "XV Host A" },
  { id: "532f14972001496b817a866b713be7a0", name: "XV Host B" },
];

// Owner defaults: Marc's own HeyGen avatar and ElevenLabs voice clone (owner renders only).
export const OWNER_AVATAR = "c97bea51ec034a28a7ac347f83996373";
export const OWNER_VOICE = "yEf9bHTYZwVmU2tKh8yS";

const ID_RE = /^[A-Za-z0-9]{8,64}$/;

export function isLaunched(launchDate, now = new Date()) {
  // Launch is midnight US Central (UTC-6) on the launch date.
  const start = new Date(`${launchDate}T06:00:00Z`);
  return now.getTime() >= start.getTime();
}

export function utcDay(now = new Date()) {
  return now.toISOString().slice(0, 10);
}

/** Validates a render request. Returns { ok, error?, job? } with clean fields. */
export function validateRender(body, { tier, isOwner }) {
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
  if (isOwner) {
    voice ||= OWNER_VOICE;
    avatar ||= OWNER_AVATAR;
  } else {
    voice ||= STOCK_VOICES[0].id;
    avatar ||= STOCK_AVATARS[0].id;
    if (!STOCK_VOICES.some((v) => v.id === voice)) return { ok: false, error: "Pick one of the stock voices." };
    if (!STOCK_AVATARS.some((a) => a.id === avatar)) return { ok: false, error: "Pick one of the stock avatars." };
  }
  return { ok: true, job: { title, script, voice_id: voice, avatar_id: avatar } };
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
