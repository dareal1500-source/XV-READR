// Identity vault: name, street address, city/state/ZIP, date of birth, email and SSN.
// Lives in its own D1 database (binding VAULT), apart from the app, AI, memory and logs.
// Envelope encryption: each record has its own random 256-bit data key (DEK). Every field is
// sealed with AES-256-GCM, a fresh 96-bit nonce and AAD = account|field|dek_version. The DEK
// is wrapped with the key-encryption key (KEK) from the Worker secret VAULT_KEK_V<n>.
// Lists show masks only; a full value needs the right role, a passkey check from the last
// 5 minutes and a reason, and every touch lands in the hash-chained audit ledger.
import { z } from "zod";
import { appendAudit } from "./audit.js";
import { b64url, fromB64url } from "./auth.js";

export const FIELDS = ["full_name", "street_address", "city_state_zip", "date_of_birth", "email", "ssn"];
export const REASONS = ["KYC_REVIEW", "SUPPORT_DISPUTE", "LEGAL_COMPLIANCE"];
export const DSR_TYPES = ["ACCESS", "DELETE", "CORRECT", "OPT_OUT"];
export const REVEAL_SECONDS = 30;
const DSR_DAYS = 45; // CCPA answer window (GDPR is 30; we track the stricter one on the record)

// ---------- Validation ----------

function validSsn(d) {
  const a = d.slice(0, 3), g = d.slice(3, 5), s = d.slice(5);
  return a !== "000" && a !== "666" && a[0] !== "9" && g !== "00" && s !== "0000";
}

const dob = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Date of birth must be YYYY-MM-DD.").refine((v) => {
  const t = Date.parse(`${v}T00:00:00Z`);
  return Number.isFinite(t) && new Date(t).toISOString().slice(0, 10) === v && t < Date.now() && v >= "1900-01-01";
}, "Date of birth isn't a real past date.");

export const recordSchema = z.object({
  full_name: z.string().trim().min(2, "Full name is too short.").max(120),
  street_address: z.string().trim().min(3, "Street address is too short.").max(160),
  city_state_zip: z.string().trim().min(3, "City, state and ZIP are too short.").max(120),
  date_of_birth: dob,
  email: z.string().trim().toLowerCase().email("Email doesn't look right.").max(254),
  ssn: z.string().transform((v) => v.replace(/[\s-]/g, "")).refine((v) => /^\d{9}$/.test(v) && validSsn(v), "SSN must be 9 valid digits."),
}).strict();

export const updateSchema = recordSchema.partial().strict();

export function firstError(result) {
  return result.error?.issues?.[0]?.message ?? "Check the fields.";
}

// ---------- Masks (computed when written, so lists never decrypt) ----------

export function maskName(v) {
  return String(v).trim().split(/\s+/).filter(Boolean).map((w) => w[0].toUpperCase() + "***").join(" ");
}
export function maskStreet(v) {
  const words = String(v).trim().split(/\s+/);
  const rest = /^\d/.test(words[0] ?? "") ? words.slice(1) : words.slice(1);
  return `••• ${rest.join(" ")}`.trim();
}
export function maskCity(v) {
  const m = String(v).match(/\b([A-Z]{2})\b/);
  return m ? `•••, ${m[1]} •••••` : "•••";
}
export function maskDob(v) {
  return `**/**/${String(v).slice(0, 4)}`;
}
export function maskEmail(v) {
  const [user, domain] = String(v).split("@");
  return `${(user ?? "").slice(0, 1)}***@${domain ?? ""}`;
}
export function maskSsn(v) {
  return `***-**-${String(v).slice(-4)}`;
}
export const MASKERS = { full_name: maskName, street_address: maskStreet, city_state_zip: maskCity, date_of_birth: maskDob, email: maskEmail, ssn: maskSsn };

// ---------- Keys ----------

export function activeKekVersion(env) {
  const n = Number(env.VAULT_KEK_ACTIVE ?? 1);
  return Number.isInteger(n) && n > 0 ? n : 1;
}

async function kek(env, version) {
  const raw = env[`VAULT_KEK_V${version}`];
  if (!raw) throw new VaultError(503, `The vault key (version ${version}) isn't set.`);
  const bytes = Uint8Array.from(atob(String(raw).trim()), (c) => c.charCodeAt(0));
  if (bytes.length !== 32) throw new VaultError(503, "The vault key is the wrong size.");
  return crypto.subtle.importKey("raw", bytes, "AES-GCM", false, ["encrypt", "decrypt"]);
}

async function pepper(env) {
  const raw = String(env.VAULT_BIDX_PEPPER ?? "").trim();
  if (raw.length < 32) throw new VaultError(503, "The vault search key isn't set.");
  return crypto.subtle.importKey("raw", new TextEncoder().encode(raw), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
}

export class VaultError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}

const enc = (s) => new TextEncoder().encode(s);

export async function sealBytes(key, plain, aad) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv, additionalData: enc(aad), tagLength: 128 }, key, plain));
  return `${b64url(iv)}.${b64url(ct)}`;
}

export async function openBytes(key, sealed, aad) {
  const [iv, ct] = String(sealed).split(".");
  return new Uint8Array(await crypto.subtle.decrypt({ name: "AES-GCM", iv: fromB64url(iv), additionalData: enc(aad), tagLength: 128 }, key, fromB64url(ct)));
}

export async function newDek() {
  const raw = crypto.getRandomValues(new Uint8Array(32));
  return { raw, key: await crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt", "decrypt"]) };
}

export async function wrapDek(env, accountId, raw, version = activeKekVersion(env)) {
  return `v${version}.${await sealBytes(await kek(env, version), raw, `${accountId}|dek|${version}`)}`;
}

export async function unwrapDek(env, accountId, wrapped) {
  const m = /^v(\d+)\.(.+)$/.exec(String(wrapped ?? ""));
  if (!m) throw new VaultError(410, "This record's key is gone (shredded).");
  const version = Number(m[1]);
  const raw = await openBytes(await kek(env, version), m[2], `${accountId}|dek|${version}`);
  return { version, key: await crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["encrypt", "decrypt"]), raw };
}

export const fieldAad = (accountId, field, dekVersion) => `${accountId}|${field}|${dekVersion}`;

export async function blindIndex(env, kind, value) {
  const sig = new Uint8Array(await crypto.subtle.sign("HMAC", await pepper(env), enc(`${kind}:${value}`)));
  return b64url(sig);
}

// ---------- Records ----------

function newAccountId() {
  return "acct_" + [...crypto.getRandomValues(new Uint8Array(12))].map((b) => b.toString(16).padStart(2, "0")).join("");
}

export function maskedView(r) {
  return {
    account_id: r.account_id, status: r.status,
    full_name: r.m_full_name, street_address: r.m_street_address, city_state_zip: r.m_city_state_zip,
    date_of_birth: r.m_date_of_birth, email: r.m_email, ssn: r.m_ssn,
    retention_until: r.retention_until, legal_hold: !!r.legal_hold, created_at: r.created_at, updated_at: r.updated_at,
  };
}

async function sealFields(env, accountId, dekKey, dekVersion, values) {
  const out = {};
  for (const f of FIELDS) {
    if (values[f] === undefined) continue;
    out[`c_${f}`] = await sealBytes(dekKey, enc(values[f]), fieldAad(accountId, f, dekVersion));
    out[`m_${f}`] = MASKERS[f](values[f]);
  }
  if (values.email !== undefined) out.email_bidx = await blindIndex(env, "email", values.email);
  if (values.ssn !== undefined) {
    out.ssn_bidx = await blindIndex(env, "ssn", values.ssn);
    out.ssn4_bidx = await blindIndex(env, "ssn4", values.ssn.slice(-4));
  }
  return out;
}

export async function createRecord(env, admin, body) {
  const parsed = recordSchema.safeParse(body);
  if (!parsed.success) throw new VaultError(400, firstError(parsed));
  const v = parsed.data;
  const dup = await env.VAULT.prepare("SELECT account_id FROM vault_records WHERE (email_bidx = ? OR ssn_bidx = ?) AND status = 'active'")
    .bind(await blindIndex(env, "email", v.email), await blindIndex(env, "ssn", v.ssn)).first();
  if (dup) throw new VaultError(409, `A record with that email or SSN already exists (${dup.account_id}).`);
  const accountId = newAccountId();
  const dek = await newDek();
  const cols = await sealFields(env, accountId, dek.key, 1, v);
  const now = Date.now();
  const names = ["account_id", "status", "wrapped_dek", "dek_version", "created_at", "updated_at", ...Object.keys(cols)];
  const vals = [accountId, "active", await wrapDek(env, accountId, dek.raw), 1, now, now, ...Object.values(cols)];
  await env.VAULT.prepare(`INSERT INTO vault_records (${names.join(", ")}) VALUES (${names.map(() => "?").join(", ")})`).bind(...vals).run();
  dek.raw.fill(0);
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "CREATE", target: accountId, ip_hash: admin.ip_hash });
  return maskedView(await getRow(env, accountId));
}

async function getRow(env, accountId) {
  if (!/^acct_[a-f0-9]{24}$/.test(String(accountId))) throw new VaultError(400, "Bad account id.");
  const r = await env.VAULT.prepare("SELECT * FROM vault_records WHERE account_id = ?").bind(accountId).first();
  if (!r) throw new VaultError(404, "Record not found.");
  return r;
}

export async function updateRecord(env, admin, accountId, body) {
  const parsed = updateSchema.safeParse(body);
  if (!parsed.success) throw new VaultError(400, firstError(parsed));
  const v = parsed.data;
  if (!Object.keys(v).length) throw new VaultError(400, "Nothing to change.");
  const row = await getRow(env, accountId);
  if (row.status !== "active") throw new VaultError(410, "This record was shredded.");
  const { key } = await unwrapDek(env, accountId, row.wrapped_dek);
  const cols = await sealFields(env, accountId, key, row.dek_version, v);
  const sets = Object.keys(cols).map((c) => `${c} = ?`).join(", ");
  await env.VAULT.prepare(`UPDATE vault_records SET ${sets}, updated_at = ? WHERE account_id = ?`).bind(...Object.values(cols), Date.now(), accountId).run();
  for (const f of Object.keys(v)) {
    await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "UPDATE", target: accountId, field: f, ip_hash: admin.ip_hash });
  }
  return maskedView(await getRow(env, accountId));
}

/** Masked search: exact email, last 4 of SSN, or account id. Never decrypts. */
export async function searchRecords(env, admin, { q, page = 0 }) {
  const term = String(q ?? "").trim();
  let rows;
  let kind = "recent";
  if (/^acct_[a-f0-9]{24}$/.test(term)) {
    kind = "account";
    rows = (await env.VAULT.prepare("SELECT * FROM vault_records WHERE account_id = ?").bind(term).all()).results;
  } else if (term.includes("@")) {
    kind = "email";
    rows = (await env.VAULT.prepare("SELECT * FROM vault_records WHERE email_bidx = ?").bind(await blindIndex(env, "email", term.toLowerCase())).all()).results;
  } else if (/^\d{4}$/.test(term)) {
    kind = "ssn_last4";
    rows = (await env.VAULT.prepare("SELECT * FROM vault_records WHERE ssn4_bidx = ? LIMIT 50").bind(await blindIndex(env, "ssn4", term)).all()).results;
  } else if (!term) {
    rows = (await env.VAULT.prepare("SELECT * FROM vault_records ORDER BY created_at DESC LIMIT 50 OFFSET ?").bind(Math.max(0, Number(page) || 0) * 50).all()).results;
  } else {
    throw new VaultError(400, "Search by full email, last 4 of SSN, or account id.");
  }
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "READ_MASKED", target: kind, detail: `${rows.length} rows`, ip_hash: admin.ip_hash });
  return rows.map(maskedView);
}

/** Full value of one field. The router has already checked role and passkey freshness. */
export async function revealField(env, admin, accountId, field, reason) {
  if (!FIELDS.includes(field)) throw new VaultError(400, "Unknown field.");
  if (!REASONS.includes(reason)) throw new VaultError(400, "Pick a reason code.");
  const row = await getRow(env, accountId);
  if (row.status !== "active") throw new VaultError(410, "This record was shredded.");
  const { key } = await unwrapDek(env, accountId, row.wrapped_dek);
  const value = new TextDecoder().decode(await openBytes(key, row[`c_${field}`], fieldAad(accountId, field, row.dek_version)));
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "REVEAL", target: accountId, field, reason, ip_hash: admin.ip_hash, ua: admin.ua });
  return { field, value, expires_in: REVEAL_SECONDS };
}

/** Crypto-shred: the DEK and every ciphertext are destroyed; a tombstone keeps the id. */
export async function shredRecord(env, admin, accountId, reason, actor = admin) {
  const row = await getRow(env, accountId);
  if (row.status === "shredded") return { account_id: accountId, status: "shredded" };
  if (row.legal_hold) throw new VaultError(409, "This record is on legal hold.");
  const blanks = FIELDS.flatMap((f) => [`c_${f} = NULL`, `m_${f} = '[shredded]'`]).join(", ");
  await env.VAULT.prepare(`UPDATE vault_records SET ${blanks}, wrapped_dek = NULL, email_bidx = NULL, ssn_bidx = NULL, ssn4_bidx = NULL, status = 'shredded', shredded_at = ?, updated_at = ? WHERE account_id = ?`)
    .bind(Date.now(), Date.now(), accountId).run();
  await appendAudit(env, { actor: actor?.email ?? "system", actor_role: actor?.role ?? null, action: "DELETE", target: accountId, reason, detail: "crypto-shred", ip_hash: actor?.ip_hash });
  return { account_id: accountId, status: "shredded" };
}

export async function setRetention(env, admin, accountId, body) {
  const row = await getRow(env, accountId);
  const until = body?.retention_until ? Date.parse(String(body.retention_until)) : null;
  if (body?.retention_until && !Number.isFinite(until)) throw new VaultError(400, "Retention date looks wrong.");
  const hold = body?.legal_hold ? 1 : 0;
  await env.VAULT.prepare("UPDATE vault_records SET retention_until = ?, legal_hold = ?, updated_at = ? WHERE account_id = ?").bind(until, hold, Date.now(), row.account_id).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "RETENTION_SET", target: accountId, detail: { until, hold }, ip_hash: admin.ip_hash });
  return maskedView(await getRow(env, accountId));
}

/** Daily job: shred records past their retention date that aren't on legal hold. */
export async function retentionSweep(env, now = Date.now()) {
  const { results } = await env.VAULT.prepare("SELECT account_id FROM vault_records WHERE status = 'active' AND legal_hold = 0 AND retention_until IS NOT NULL AND retention_until < ? LIMIT 100").bind(now).all();
  for (const r of results) await shredRecord(env, null, r.account_id, "RETENTION_EXPIRED", null);
  return results.length;
}

// ---------- Data-subject requests (GDPR / CCPA) ----------

export async function openDsr(env, admin, body) {
  const type = String(body?.type ?? "");
  if (!DSR_TYPES.includes(type)) throw new VaultError(400, "Pick a request type.");
  const account = body?.account_id ? (await getRow(env, body.account_id)).account_id : null;
  const now = Date.now();
  const r = await env.VAULT.prepare("INSERT INTO dsr_requests (type, account_id, channel, status, received_at, due_at, note) VALUES (?, ?, ?, 'open', ?, ?, ?)")
    .bind(type, account, String(body?.channel ?? "email").slice(0, 30), now, now + DSR_DAYS * 864e5, String(body?.note ?? "").slice(0, 300)).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "DSR_OPENED", target: account, detail: type, ip_hash: admin.ip_hash });
  return { id: r.meta?.last_row_id ?? null };
}

export async function closeDsr(env, admin, id, body) {
  const outcome = String(body?.outcome ?? "").slice(0, 300);
  if (!outcome) throw new VaultError(400, "Write what was done.");
  const r = await env.VAULT.prepare("UPDATE dsr_requests SET status = 'closed', closed_at = ?, outcome = ? WHERE id = ? AND status = 'open'").bind(Date.now(), outcome, Number(id)).run();
  if (!r.meta?.changes) throw new VaultError(404, "Open request not found.");
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "DSR_CLOSED", target: String(id), ip_hash: admin.ip_hash });
  return { id: Number(id), status: "closed" };
}

export async function listDsr(env) {
  const { results } = await env.VAULT.prepare("SELECT * FROM dsr_requests ORDER BY status = 'open' DESC, due_at ASC LIMIT 100").all();
  return results;
}

// ---------- Exports ----------

function csvCell(v) {
  let s = v == null ? "" : String(v);
  if (/^[=+\-@\t\r]/.test(s)) s = `'${s}`; // stop spreadsheet formula injection
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}
export function toCsv(rows, cols) {
  return [cols.join(","), ...rows.map((r) => cols.map((c) => csvCell(r[c])).join(","))].join("\n");
}

/** Masked export: safe by default. */
export async function exportMasked(env, admin) {
  const { results } = await env.VAULT.prepare("SELECT * FROM vault_records ORDER BY created_at").all();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "EXPORT", detail: `masked ${results.length} rows`, ip_hash: admin.ip_hash });
  return toCsv(results.map(maskedView), ["account_id", "status", ...FIELDS, "created_at"]);
}

/** Unmasked export needs a second admin to approve; then the requester downloads once within 15 min. */
export async function requestUnmaskedExport(env, admin, reason) {
  if (!REASONS.includes(reason)) throw new VaultError(400, "Pick a reason code.");
  const r = await env.DB.prepare("INSERT INTO export_requests (requested_by, reason, status, created_at) VALUES (?, ?, 'pending', ?)").bind(admin.email, reason, Date.now()).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "EXPORT_REQUESTED", reason, ip_hash: admin.ip_hash });
  return { id: r.meta?.last_row_id ?? null, status: "pending" };
}

export async function approveExport(env, admin, id) {
  const req = await env.DB.prepare("SELECT * FROM export_requests WHERE id = ?").bind(Number(id)).first();
  if (!req || req.status !== "pending") throw new VaultError(404, "Pending request not found.");
  if (req.requested_by === admin.email) throw new VaultError(403, "A different admin has to approve this.");
  await env.DB.prepare("UPDATE export_requests SET status = 'approved', approved_by = ?, approved_at = ? WHERE id = ?").bind(admin.email, Date.now(), req.id).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "EXPORT_APPROVED", target: String(req.id), reason: req.reason, ip_hash: admin.ip_hash });
  return { id: req.id, status: "approved" };
}

export async function downloadUnmasked(env, admin, id) {
  const req = await env.DB.prepare("SELECT * FROM export_requests WHERE id = ?").bind(Number(id)).first();
  if (!req || req.status !== "approved" || req.requested_by !== admin.email) throw new VaultError(403, "This export isn't approved for you.");
  if (Date.now() - req.approved_at > 15 * 60_000) throw new VaultError(410, "The approval expired. Request again.");
  await env.DB.prepare("UPDATE export_requests SET status = 'used', used_at = ? WHERE id = ? AND status = 'approved'").bind(Date.now(), req.id).run();
  const { results } = await env.VAULT.prepare("SELECT * FROM vault_records WHERE status = 'active' ORDER BY created_at").all();
  const out = [];
  for (const r of results) {
    const { key } = await unwrapDek(env, r.account_id, r.wrapped_dek);
    const row = { account_id: r.account_id };
    for (const f of FIELDS) row[f] = new TextDecoder().decode(await openBytes(key, r[`c_${f}`], fieldAad(r.account_id, f, r.dek_version)));
    out.push(row);
  }
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "EXPORT", target: String(req.id), reason: req.reason, detail: `UNMASKED ${out.length} rows (approved by ${req.approved_by})`, ip_hash: admin.ip_hash });
  return toCsv(out, ["account_id", ...FIELDS]);
}

// ---------- Key rotation ----------

export async function keyStatus(env) {
  const active = activeKekVersion(env);
  const versions = [];
  for (let v = 1; v <= 9; v++) if (env[`VAULT_KEK_V${v}`]) versions.push(v);
  const { results } = await env.VAULT.prepare("SELECT substr(wrapped_dek, 1, instr(wrapped_dek, '.') - 1) AS v, COUNT(*) AS n FROM vault_records WHERE wrapped_dek IS NOT NULL GROUP BY v").all();
  const since = await env.DB.prepare("SELECT value FROM settings WHERE key = 'vault_kek_set_at'").first();
  const setAt = since ? Number(JSON.parse(since.value)) : null;
  const ageDays = setAt ? Math.floor((Date.now() - setAt) / 864e5) : null;
  return {
    active_version: active, versions_available: versions, search_key_set: String(env.VAULT_BIDX_PEPPER ?? "").length >= 32,
    records_by_version: Object.fromEntries(results.map((r) => [r.v, r.n])), key_age_days: ageDays, rotation_due: ageDays != null && ageDays >= 90,
  };
}

/** Re-wraps every DEK under the active KEK (after a new VAULT_KEK_V<n> is added and made active). */
export async function rewrapAll(env, admin) {
  const active = activeKekVersion(env);
  const { results } = await env.VAULT.prepare("SELECT account_id, wrapped_dek FROM vault_records WHERE wrapped_dek IS NOT NULL AND wrapped_dek NOT LIKE ?").bind(`v${active}.%`).all();
  for (const r of results) {
    const d = await unwrapDek(env, r.account_id, r.wrapped_dek);
    await env.VAULT.prepare("UPDATE vault_records SET wrapped_dek = ? WHERE account_id = ?").bind(await wrapDek(env, r.account_id, d.raw, active), r.account_id).run();
  }
  await env.DB.prepare("INSERT INTO settings (key, value, updated_at) VALUES ('vault_kek_set_at', ?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at")
    .bind(JSON.stringify(Date.now()), Date.now()).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "KEY_REWRAP", detail: `${results.length} keys to v${active}`, ip_hash: admin.ip_hash });
  return { rewrapped: results.length, active_version: active };
}

/** Break-glass recovery sheet: the active vault keys, for the owner to keep offline. */
export async function recoverySheet(env, admin) {
  const v = activeKekVersion(env);
  const kekB64 = String(env[`VAULT_KEK_V${v}`] ?? "").trim();
  const pep = String(env.VAULT_BIDX_PEPPER ?? "").trim();
  if (!kekB64 || !pep) throw new VaultError(503, "The vault keys aren't set.");
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "KEY_RECOVERY_VIEWED", detail: `v${v}`, ip_hash: admin.ip_hash, ua: admin.ua });
  return { version: v, kek_name: `VAULT_KEK_V${v}`, kek: kekB64, pepper_name: "VAULT_BIDX_PEPPER", pepper: pep, expires_in: 60 };
}
