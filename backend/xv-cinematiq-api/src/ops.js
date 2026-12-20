// Admin operations: switches (AI kill, vault lockdown, public launch), admin team, sessions,
// launch control room, VIP waitlist and the Anthropic partnership desk.
import { z } from "zod";
import { appendAudit, sha256Hex } from "./audit.js";
import { ROLES } from "./auth.js";
import { newDek, wrapDek, unwrapDek, sealBytes, openBytes, blindIndex, maskEmail, maskName, toCsv, VaultError } from "./vault.js";

// ---------- Settings and switches ----------

export async function getFlag(env, key, fallback = false) {
  const r = await env.DB.prepare("SELECT value FROM settings WHERE key = ?").bind(key).first();
  if (!r) return fallback;
  try { return JSON.parse(r.value); } catch { return fallback; }
}

export async function setFlag(env, key, value) {
  await env.DB.prepare("INSERT INTO settings (key, value, updated_at) VALUES (?, ?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at")
    .bind(key, JSON.stringify(value), Date.now()).run();
}

export const SWITCHES = {
  ai_kill: { on: "AI_KILL_ON", off: "AI_KILL_OFF" },
  vault_lockdown: { on: "VAULT_LOCK_ON", off: "VAULT_LOCK_OFF" },
  public_launch: { on: "PUBLIC_LAUNCH_ON", off: "PUBLIC_LAUNCH_OFF" },
};

export async function switches(env) {
  const [ai_kill, vault_lockdown, public_launch] = await Promise.all(Object.keys(SWITCHES).map((k) => getFlag(env, k, false)));
  return { ai_kill: !!ai_kill, vault_lockdown: !!vault_lockdown, public_launch: !!public_launch };
}

/** Public launch needs the typed words "GO LIVE"; the router already required a fresh passkey. */
export async function flipSwitch(env, admin, name, on, confirm) {
  if (!SWITCHES[name]) throw new VaultError(400, "Unknown switch.");
  if (name === "public_launch" && on && confirm !== "GO LIVE") throw new VaultError(400, 'Type GO LIVE to confirm.');
  await setFlag(env, name, !!on);
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: on ? SWITCHES[name].on : SWITCHES[name].off, ip_hash: admin.ip_hash });
  return switches(env);
}

// ---------- Admin team ----------

const inviteSchema = z.object({ email: z.string().trim().toLowerCase().email().max(254), role: z.enum(ROLES) }).strict();

export async function listAdmins(env) {
  const { results } = await env.DB.prepare(
    "SELECT u.email, u.role, u.status, u.created_at, u.last_login_at, (SELECT COUNT(*) FROM admin_passkeys p WHERE p.email = u.email) AS passkeys FROM admin_users u ORDER BY u.created_at",
  ).all();
  return results;
}

export async function inviteAdmin(env, admin, body) {
  const v = inviteSchema.safeParse(body);
  if (!v.success) throw new VaultError(400, "Send an email and a role.");
  const r = await env.DB.prepare("INSERT OR IGNORE INTO admin_users (email, role, status, invited_by, created_at) VALUES (?, ?, 'active', ?, ?)")
    .bind(v.data.email, v.data.role, admin.email, Date.now()).run();
  if (!r.meta?.changes) throw new VaultError(409, "That person is already on the team.");
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "ADMIN_INVITED", target: v.data.email, detail: v.data.role, ip_hash: admin.ip_hash });
  return listAdmins(env);
}

export async function changeAdmin(env, admin, email, body) {
  const target = String(email).toLowerCase();
  if (target === admin.email) throw new VaultError(400, "You can't change your own access.");
  const u = await env.DB.prepare("SELECT * FROM admin_users WHERE email = ?").bind(target).first();
  if (!u) throw new VaultError(404, "Admin not found.");
  if (body?.status === "disabled") {
    await env.DB.prepare("UPDATE admin_users SET status = 'disabled' WHERE email = ?").bind(target).run();
    await env.DB.prepare("UPDATE admin_sessions SET revoked_at = ? WHERE email = ? AND revoked_at IS NULL").bind(Date.now(), target).run();
    await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "ADMIN_DISABLED", target, ip_hash: admin.ip_hash });
  } else if (ROLES.includes(body?.role)) {
    await env.DB.prepare("UPDATE admin_users SET role = ?, status = 'active' WHERE email = ?").bind(body.role, target).run();
    await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "ADMIN_ROLE_CHANGED", target, detail: body.role, ip_hash: admin.ip_hash });
  } else {
    throw new VaultError(400, "Send a role or status.");
  }
  return listAdmins(env);
}

// ---------- Sessions ----------

export async function listSessions(env) {
  const { results } = await env.DB.prepare(
    "SELECT substr(id_hash, 1, 12) AS id, email, created_at, last_seen_at, expires_at, ip_hash, ua FROM admin_sessions WHERE revoked_at IS NULL AND expires_at > ? ORDER BY last_seen_at DESC LIMIT 100",
  ).bind(Date.now()).all();
  return results;
}

export async function revokeSession(env, admin, shortId) {
  if (!/^[a-f0-9]{12}$/.test(String(shortId))) throw new VaultError(400, "Bad session id.");
  const r = await env.DB.prepare("UPDATE admin_sessions SET revoked_at = ? WHERE substr(id_hash, 1, 12) = ? AND revoked_at IS NULL").bind(Date.now(), shortId).run();
  if (!r.meta?.changes) throw new VaultError(404, "Session not found.");
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "SESSION_REVOKED", target: shortId, ip_hash: admin.ip_hash });
  return listSessions(env);
}

export async function revokeAllOthers(env, admin) {
  await env.DB.prepare("UPDATE admin_sessions SET revoked_at = ? WHERE id_hash != ? AND revoked_at IS NULL").bind(Date.now(), admin.sessionHash).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "SESSION_REVOKED", target: "all others", ip_hash: admin.ip_hash });
  return listSessions(env);
}

// ---------- Launch control room ----------

export const LAUNCH_CHECKLIST = [
  { id: "play_account", text: "Google Play developer account is under XV Industries LLC (organization account; needs the D-U-N-S number)" },
  { id: "play_testing_rule", text: "Closed testing: personal accounts need 12+ testers for 14 days; organization accounts skip that rule" },
  { id: "upload_key", text: "App signing upload key made and stored safely (never in Git)" },
  { id: "closed_testing", text: "Closed testing track live with the tester list" },
  { id: "managed_publishing", text: "Managed publishing ON so the release waits for Dec 31" },
  { id: "data_safety", text: "Data safety form and privacy policy match what the app collects" },
  { id: "testflight", text: "Apple TestFlight internal testing set up (if shipping iOS)" },
  { id: "credits", text: "Claude, HeyGen and ElevenLabs credits loaded (Dec 30)" },
  { id: "keys", text: "Video, voice and social keys pass the live test" },
  { id: "music", text: "Mi$ta1500 songs uploaded" },
  { id: "avatars", text: "Customer stock presenters picked" },
  { id: "bio_links", text: "Bio links point to the waitlist until launch" },
  { id: "teasers", text: "Teasers scheduled Dec 21 to Dec 30" },
  { id: "warning_24h", text: "Dec 30: 24-hour warning sent to the waitlist" },
  { id: "go_live", text: "Dec 31, 7 PM CT: flip Public Launch ON" },
];

export async function checklist(env) {
  const done = new Set(await getFlag(env, "launch_checklist", []));
  return LAUNCH_CHECKLIST.map((i) => ({ ...i, done: done.has(i.id) }));
}

export async function toggleChecklist(env, admin, id) {
  if (!LAUNCH_CHECKLIST.some((i) => i.id === id)) throw new VaultError(400, "Unknown item.");
  const done = new Set(await getFlag(env, "launch_checklist", []));
  if (done.has(id)) done.delete(id); else done.add(id);
  await setFlag(env, "launch_checklist", [...done]);
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "SETTING_CHANGED", target: "launch_checklist", detail: `${id}=${done.has(id)}`, ip_hash: admin.ip_hash });
  return checklist(env);
}

export const DROP_AT = Date.parse("2027-01-01T01:00:00Z"); // Dec 31, 7 PM Central

/** Ready-to-send launch messages. No fake prices, no fake scarcity. */
export function launchMessages(waitlistUrl, storeUrl) {
  const wl = waitlistUrl || "the link in our bio";
  const store = storeUrl || "the link in our bio";
  return {
    invite_reply: `You're on the list. XV Cinematiq drops Dec 31 at 7 PM Central. Get your spot here: ${wl}`,
    warning_24h: `24 hours. XV Cinematiq goes public tomorrow, Dec 31, at 7 PM Central. Turn on notifications so you're first in: ${wl}`,
    go_live: `XV Cinematiq is LIVE. Make AI films, music videos and shorts with Lil XV. Download now: ${store}`,
  };
}

// ---------- VIP waitlist (emails encrypted with the vault keys) ----------

const waitSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(254),
  name: z.string().trim().max(80).optional().default(""),
  source: z.string().trim().max(40).optional().default("admin"),
}).strict();

export async function addWaitlist(env, body, actor) {
  const v = waitSchema.safeParse(body);
  if (!v.success) throw new VaultError(400, "Send a valid email.");
  const bidx = await blindIndex(env, "wl-email", v.data.email);
  const exists = await env.DB.prepare("SELECT id FROM waitlist WHERE email_bidx = ?").bind(bidx).first();
  if (exists) return { id: exists.id, duplicate: true };
  const id = "wl_" + [...crypto.getRandomValues(new Uint8Array(8))].map((b) => b.toString(16).padStart(2, "0")).join("");
  const dek = await newDek();
  const te = new TextEncoder();
  await env.DB.prepare("INSERT INTO waitlist (id, email_enc, email_bidx, email_mask, name_enc, name_mask, wrapped_dek, source, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'waiting', ?)")
    .bind(id, await sealBytes(dek.key, te.encode(v.data.email), `${id}|email|1`), bidx, maskEmail(v.data.email),
      v.data.name ? await sealBytes(dek.key, te.encode(v.data.name), `${id}|name|1`) : null, v.data.name ? maskName(v.data.name) : null,
      await wrapDek(env, id, dek.raw), v.data.source, Date.now()).run();
  dek.raw.fill(0);
  await appendAudit(env, { actor: actor?.email ?? "public", actor_role: actor?.role ?? null, action: "WAITLIST_ADDED", target: id, detail: v.data.source, ip_hash: actor?.ip_hash });
  return { id, duplicate: false };
}

export async function listWaitlist(env) {
  const { results } = await env.DB.prepare("SELECT id, email_mask, name_mask, source, status, created_at, invited_at FROM waitlist ORDER BY created_at DESC LIMIT 500").all();
  const counts = await env.DB.prepare("SELECT status, COUNT(*) AS n FROM waitlist GROUP BY status").all();
  return { entries: results, counts: Object.fromEntries(counts.results.map((r) => [r.status, r.n])) };
}

export async function markInvited(env, admin, id) {
  const r = await env.DB.prepare("UPDATE waitlist SET status = 'invited', invited_at = ? WHERE id = ?").bind(Date.now(), String(id)).run();
  if (!r.meta?.changes) throw new VaultError(404, "Not on the waitlist.");
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "WAITLIST_INVITED", target: String(id), ip_hash: admin.ip_hash });
  return listWaitlist(env);
}

/** Masked CSV by default. */
export async function exportWaitlist(env, admin) {
  const { results } = await env.DB.prepare("SELECT id, email_mask, name_mask, source, status, created_at FROM waitlist ORDER BY created_at").all();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "EXPORT", target: "waitlist", detail: `masked ${results.length} rows`, ip_hash: admin.ip_hash });
  return toCsv(results, ["id", "email_mask", "name_mask", "source", "status", "created_at"]);
}

/** Full emails for sending the launch email, for SUPER_ADMIN with a fresh passkey. */
export async function waitlistEmails(env, admin, reason) {
  const { results } = await env.DB.prepare("SELECT id, email_enc, wrapped_dek FROM waitlist WHERE status != 'removed'").all();
  const out = [];
  for (const r of results) {
    const { key } = await unwrapDek(env, r.id, r.wrapped_dek);
    out.push(new TextDecoder().decode(await openBytes(key, r.email_enc, `${r.id}|email|1`)));
  }
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "EXPORT", target: "waitlist", reason, detail: `UNMASKED ${out.length} emails`, ip_hash: admin.ip_hash });
  return out;
}

/** Public waitlist sign-up with a per-network daily limit. */
export async function publicWaitlist(request, env, body) {
  const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
  const day = new Date().toISOString().slice(0, 10);
  const ipH = (await sha256Hex(`wl|${ip}|${day}`)).slice(0, 24);
  const n = await env.DB.prepare("SELECT COUNT(*) AS n FROM auth_attempts WHERE ip_hash = ? AND at > ?").bind(ipH, Date.now() - 864e5).first();
  if ((n?.n ?? 0) >= 5) throw new VaultError(429, "Too many sign-ups from this network today.");
  await env.DB.prepare("INSERT INTO auth_attempts (ip_hash, at, ok) VALUES (?, ?, 1)").bind(ipH, Date.now()).run();
  const r = await addWaitlist(env, { email: body?.email, name: body?.name ?? "", source: "web" }, { ip_hash: ipH });
  return { ok: true, duplicate: r.duplicate };
}

// ---------- Anthropic partnership desk ----------

export const PARTNER_STAGES = ["drafting", "sent", "replied", "call_scheduled", "term_sheet", "legal_review", "signed", "declined"];

const dealSchema = z.object({
  partner: z.string().trim().min(2).max(80),
  stage: z.enum(PARTNER_STAGES),
  contact: z.string().trim().max(120).optional().default(""),
  channel: z.string().trim().max(120).optional().default(""),
  term_months: z.number().int().min(1).max(120).optional().default(36),
  offer: z.string().trim().max(2000).optional().default(""),
  ask: z.string().trim().max(2000).optional().default(""),
  revenue_split: z.string().trim().max(200).optional().default(""),
  tools: z.array(z.string().trim().min(1).max(60)).max(40).optional().default([]),
  notes: z.string().trim().max(4000).optional().default(""),
  next_step: z.string().trim().max(300).optional().default(""),
  next_date: z.string().trim().max(20).optional().default(""),
}).strict();

export async function listDeals(env) {
  const { results } = await env.DB.prepare("SELECT * FROM partner_deals ORDER BY updated_at DESC").all();
  return results.map((d) => ({ ...JSON.parse(d.data), id: d.id, created_at: d.created_at, updated_at: d.updated_at }));
}

export async function saveDeal(env, admin, id, body) {
  const v = dealSchema.safeParse(body);
  if (!v.success) throw new VaultError(400, v.error.issues[0]?.message ?? "Check the deal fields.");
  const now = Date.now();
  let dealId = id ? Number(id) : null;
  if (dealId) {
    const r = await env.DB.prepare("UPDATE partner_deals SET partner = ?, stage = ?, data = ?, updated_at = ? WHERE id = ?").bind(v.data.partner, v.data.stage, JSON.stringify(v.data), now, dealId).run();
    if (!r.meta?.changes) throw new VaultError(404, "Deal not found.");
  } else {
    const r = await env.DB.prepare("INSERT INTO partner_deals (partner, stage, data, created_at, updated_at) VALUES (?, ?, ?, ?, ?)").bind(v.data.partner, v.data.stage, JSON.stringify(v.data), now, now).run();
    dealId = r.meta?.last_row_id ?? null;
  }
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "PARTNER_UPDATED", target: String(dealId), detail: `${v.data.partner}: ${v.data.stage}`, ip_hash: admin.ip_hash });
  return listDeals(env);
}

/** Term sheet JSON for a deal. Marked as a draft for legal review, never a signed offer. */
export function termSheet(deal, company = {}) {
  return {
    document: "Non-binding term sheet (draft for discussion)",
    parties: { company: company.name || "XV Industries LLC", company_contact: company.email || null, partner: deal.partner, partner_contact: deal.contact || null },
    term_months: deal.term_months,
    xv_provides: deal.offer,
    partner_provides: deal.ask,
    revenue_split: deal.revenue_split || null,
    tools_requested: deal.tools,
    stage: deal.stage,
    next_step: deal.next_step || null,
    prepared_at: new Date().toISOString(),
    note: "Not an offer or a contract. Nothing here binds either party until both sign a final agreement reviewed by counsel.",
  };
}
