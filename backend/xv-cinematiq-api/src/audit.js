// Append-only, hash-chained audit ledger. Every admin action lands here. Database triggers
// refuse UPDATE and DELETE on the table, and each row's hash covers the row before it, so
// any edit made outside the Worker breaks the chain and shows up in verifyChain().

export const GENESIS = "0".repeat(64);

export async function sha256Hex(text) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

const FIELDS = ["seq", "at", "actor", "actor_role", "action", "target", "field", "reason", "ip_hash", "ua", "detail"];

/** The exact text a row's hash covers (fixed field order, nulls as empty). */
export function canonical(row, prevHash) {
  return JSON.stringify([prevHash, ...FIELDS.map((f) => (row[f] == null ? "" : String(row[f])))]);
}

export async function rowHash(row, prevHash) {
  return sha256Hex(canonical(row, prevHash));
}

/** Allowed actions (anything else is refused, so the ledger stays readable). */
export const ACTIONS = new Set([
  "LOGIN", "LOGIN_FAILED", "LOGOUT", "STEP_UP", "STEP_UP_FAILED", "PASSKEY_ADDED", "PASSKEY_REMOVED", "DEVICE_LINK_CREATED", "SESSION_REVOKED",
  "ADMIN_INVITED", "ADMIN_ROLE_CHANGED", "ADMIN_DISABLED",
  "READ_MASKED", "REVEAL", "REVEAL_DENIED", "CREATE", "UPDATE", "DELETE", "EXPORT", "EXPORT_REQUESTED", "EXPORT_APPROVED",
  "DSR_OPENED", "DSR_CLOSED", "RETENTION_SET", "KEY_REWRAP", "KEY_RECOVERY_VIEWED",
  "AI_KILL_ON", "AI_KILL_OFF", "VAULT_LOCK_ON", "VAULT_LOCK_OFF", "PUBLIC_LAUNCH_ON", "PUBLIC_LAUNCH_OFF",
  "SETTING_CHANGED", "WAITLIST_ADDED", "WAITLIST_INVITED", "SOCIAL_POSTED", "RENDER_STARTED", "MUSIC_CHANGED",
  "PARTNER_UPDATED", "ENTERPRISE_CHANGED", "AD_PARTNER_ADDED", "AD_PARTNER_UPDATED",
]);

/**
 * Appends one row. `seq` is UNIQUE, so two writers racing for the same slot can't fork the
 * chain: the loser retries on top of the winner.
 */
export async function appendAudit(env, entry) {
  if (!ACTIONS.has(entry.action)) throw new Error(`unknown audit action ${entry.action}`);
  for (let attempt = 0; attempt < 5; attempt++) {
    const last = await env.DB.prepare("SELECT seq, hash FROM audit_log ORDER BY seq DESC LIMIT 1").first();
    const row = {
      seq: (last?.seq ?? 0) + 1,
      at: Date.now(),
      actor: entry.actor ?? "system",
      actor_role: entry.actor_role ?? null,
      action: entry.action,
      target: entry.target ?? null,
      field: entry.field ?? null,
      reason: entry.reason ?? null,
      ip_hash: entry.ip_hash ?? null,
      ua: entry.ua ? String(entry.ua).slice(0, 160) : null,
      detail: entry.detail == null ? null : String(typeof entry.detail === "string" ? entry.detail : JSON.stringify(entry.detail)).slice(0, 500),
    };
    const prev = last?.hash ?? GENESIS;
    const hash = await rowHash(row, prev);
    try {
      await env.DB.prepare(
        "INSERT INTO audit_log (seq, at, actor, actor_role, action, target, field, reason, ip_hash, ua, detail, prev_hash, hash) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
      ).bind(row.seq, row.at, row.actor, row.actor_role, row.action, row.target, row.field, row.reason, row.ip_hash, row.ua, row.detail, prev, hash).run();
      return { seq: row.seq, hash };
    } catch (e) {
      if (!/UNIQUE|constraint/i.test(String(e?.message ?? e))) throw e;
    }
  }
  throw new Error("audit ledger is busy");
}

/** Walks the whole chain. Returns { ok, rows, broken_at? }. */
export async function verifyChain(env) {
  let prev = GENESIS;
  let expectedSeq = 1;
  let after = 0;
  let count = 0;
  for (;;) {
    const { results } = await env.DB.prepare("SELECT * FROM audit_log WHERE seq > ? ORDER BY seq LIMIT 500").bind(after).all();
    if (!results.length) break;
    for (const r of results) {
      if (r.seq !== expectedSeq || r.prev_hash !== prev || (await rowHash(r, prev)) !== r.hash) {
        return { ok: false, rows: count, broken_at: r.seq };
      }
      prev = r.hash;
      expectedSeq++;
      count++;
      after = r.seq;
    }
  }
  return { ok: true, rows: count, head: prev };
}

/** Filtered timeline for the Security Center (newest first). */
export async function listAudit(env, { action, actor, before, limit = 100 } = {}) {
  const where = [];
  const args = [];
  if (action) { where.push("action = ?"); args.push(action); }
  if (actor) { where.push("actor = ?"); args.push(actor); }
  if (before) { where.push("seq < ?"); args.push(Number(before)); }
  const sql = `SELECT seq, at, actor, actor_role, action, target, field, reason, ip_hash, detail, hash FROM audit_log ${where.length ? "WHERE " + where.join(" AND ") : ""} ORDER BY seq DESC LIMIT ?`;
  const { results } = await env.DB.prepare(sql).bind(...args, Math.min(Math.max(1, limit), 200)).all();
  return results;
}

/** Simple anomaly rules over the last hour. */
export async function anomalies(env, now = Date.now()) {
  const hour = now - 3600_000;
  const out = [];
  const { results: reveals } = await env.DB.prepare("SELECT actor, COUNT(*) AS n FROM audit_log WHERE action = 'REVEAL' AND at > ? GROUP BY actor").bind(hour).all();
  for (const r of reveals) if (r.n >= 5) out.push({ level: "high", text: `${r.actor} revealed ${r.n} vault fields in the last hour.` });
  const fails = await env.DB.prepare("SELECT COUNT(*) AS n FROM audit_log WHERE action IN ('LOGIN_FAILED','STEP_UP_FAILED') AND at > ?").bind(hour).first();
  if ((fails?.n ?? 0) >= 5) out.push({ level: "high", text: `${fails.n} failed sign-in or step-up attempts in the last hour.` });
  const denied = await env.DB.prepare("SELECT COUNT(*) AS n FROM audit_log WHERE action = 'REVEAL_DENIED' AND at > ?").bind(hour).first();
  if ((denied?.n ?? 0) >= 3) out.push({ level: "medium", text: `${denied.n} refused reveal attempts in the last hour.` });
  const exports = await env.DB.prepare("SELECT COUNT(*) AS n FROM audit_log WHERE action IN ('EXPORT','EXPORT_REQUESTED') AND at > ?").bind(hour).first();
  if ((exports?.n ?? 0) >= 3) out.push({ level: "medium", text: `${exports.n} exports in the last hour.` });
  return out;
}
