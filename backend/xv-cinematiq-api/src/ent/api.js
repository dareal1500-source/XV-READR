// /enterprise/api/*: the XV Cinematiq Enterprise workspace API. Every query is scoped to the
// signed-in member's workspace id (ws_id) on the server; a client can never pick another tenant.
import { z } from "zod";
import * as eauth from "./auth.js";
import {
  ENT_TIERS, ENT_MODES, WS_ROLES, WS_PERMS, wsCan, tierOf, credits, buildEntRequest, checkUpload, chunkText,
  WRAP, wrapDue, snapshotHash, verifySnapshots, safeWebhookUrl,
} from "./rules.js";
import { client, keyMissing, apiStatus } from "../claude.js";
import { friendlyError, REFUSAL_TEXT, usageRow } from "../lilxv.js";
import { redactPii } from "../pii.js";
import { getFlag } from "../ops.js";
import { sameOriginWrite } from "../auth.js";

const JSONH = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const json = (d, s = 200) => new Response(JSON.stringify(d), { status: s, headers: JSONH });
const err = (m, s) => json({ error: m }, s);
const id = (p) => p + "_" + [...crypto.getRandomValues(new Uint8Array(10))].map((b) => b.toString(16).padStart(2, "0")).join("");
const month = (t = Date.now()) => new Date(t).toISOString().slice(0, 7);
export const EMBED_MODEL = "@cf/baai/bge-m3";

class Stop extends Error { constructor(s, m) { super(m); this.status = s; } }

async function body(request, max = 200000) {
  if (!(request.headers.get("content-type") ?? "").includes("application/json")) return {};
  const t = await request.text();
  if (t.length > max) throw new Stop(413, "Too big.");
  try { return JSON.parse(t) ?? {}; } catch { return {}; }
}

export async function handle(request, env, ctx, url) {
  try {
    return await route(request, env, ctx, url);
  } catch (e) {
    if (e instanceof Stop || e?.status) return err(e.message, e.status);
    console.error("enterprise api", e?.message);
    return err("Something went wrong. Try again.", 500);
  }
}

async function route(request, env, ctx, url) {
  const path = url.pathname.replace(/^\/enterprise\/api/, "");
  const m = request.method;
  if (!sameOriginWrite(request, env)) return err("Blocked: this request didn't come from the workspace app.", 403);

  if (m === "POST" && path === "/join/start") return eauth.joinStart(env, await body(request));
  if (m === "POST" && path === "/join/finish") return eauth.joinFinish(request, env, await body(request));
  if (m === "POST" && path === "/login/start") return eauth.loginStart(env);
  if (m === "POST" && path === "/login/finish") return eauth.loginFinish(request, env, await body(request));

  const me = await eauth.currentMember(request, env);
  if (!me) return err("Sign in again.", 401);
  const need = (p) => { if (!wsCan(me.role, p)) throw new Stop(403, "Your workspace role can't do that."); };
  const tier = tierOf(me);

  if (m === "POST" && path === "/logout") return eauth.logout(env, me);
  if (m === "GET" && path === "/me") {
    const used = await monthUsage(env, me.ws_id);
    const seats = await env.DB.prepare("SELECT COUNT(*) AS n FROM ent_members WHERE ws_id = ? AND status != 'disabled'").bind(me.ws_id).first();
    return json({
      member: { id: me.id, email: me.email, role: me.role }, perms: WS_PERMS[me.role] ?? [],
      workspace: { id: me.ws_id, name: me.ws_name, tier: me.tier, tier_label: tier.label, billing: me.billing, branding: safeParse(me.branding, {}) },
      limits: { seats: tier.seats, seats_used: seats?.n ?? 0, ai_credits: tier.ai_credits, ai_used: used, rag_gb: tier.rag_gb, cold_days: tier.cold_days, webhooks: tier.webhooks },
      modes: Object.fromEntries(Object.entries(ENT_MODES).map(([k, v]) => [k, v.label])), ai_paused: !!me.ai_paused,
    });
  }

  // ---- Lil XV ----
  if (m === "GET" && path === "/threads") {
    need("chat");
    const { results } = await env.DB.prepare("SELECT id, title, mode, folder, shared, member_id, updated_at FROM ent_threads WHERE ws_id = ? AND (member_id = ? OR shared = 1) ORDER BY updated_at DESC LIMIT 200").bind(me.ws_id, me.id).all();
    return json({ threads: results });
  }
  const tm = path.match(/^\/threads\/(thr_[a-f0-9]{20})$/);
  if (tm && m === "GET") {
    need("chat");
    const t = await thread(env, me, tm[1]);
    const { results } = await env.DB.prepare("SELECT role, content, created_at, sources FROM ent_messages WHERE ws_id = ? AND thread_id = ? ORDER BY created_at LIMIT 500").bind(me.ws_id, t.id).all();
    return json({ thread: t, messages: results.map((r) => ({ ...r, sources: safeParse(r.sources, []) })) });
  }
  if (tm && m === "PATCH") {
    need("chat");
    const t = await thread(env, me, tm[1], true);
    const b = await body(request);
    await env.DB.prepare("UPDATE ent_threads SET title = COALESCE(?, title), folder = COALESCE(?, folder), shared = COALESCE(?, shared) WHERE id = ? AND ws_id = ?")
      .bind(b.title ? String(b.title).slice(0, 80) : null, b.folder != null ? String(b.folder).slice(0, 40) : null, b.shared == null ? null : (b.shared ? 1 : 0), t.id, me.ws_id).run();
    return json({ ok: true });
  }
  if (tm && m === "DELETE") {
    need("chat");
    const t = await thread(env, me, tm[1], true);
    await env.DB.prepare("DELETE FROM ent_messages WHERE ws_id = ? AND thread_id = ?").bind(me.ws_id, t.id).run();
    await env.DB.prepare("DELETE FROM ent_threads WHERE ws_id = ? AND id = ?").bind(me.ws_id, t.id).run();
    return json({ ok: true });
  }
  if (m === "POST" && path === "/chat") { need("chat"); return chat(request, env, ctx, me, tier, await body(request)); }

  // ---- Team memory and the 30-second wrap ----
  if (m === "GET" && path === "/memory") {
    need("chat");
    const pins = (await env.DB.prepare("SELECT id, text, created_at FROM ent_pins WHERE ws_id = ? ORDER BY created_at").bind(me.ws_id).all()).results;
    const snaps = (await env.DB.prepare("SELECT seq, at, reason, hash FROM ent_snapshots WHERE ws_id = ? ORDER BY seq DESC LIMIT 50").bind(me.ws_id).all()).results;
    return json({ pins, snapshots: snaps, policy: WRAP, cold_days: tier.cold_days });
  }
  if (m === "POST" && path === "/memory/pins") {
    need("memory.write");
    const text = redactPii(String((await body(request)).text ?? "").trim()).slice(0, 300);
    if (!text) return err("Write something to remember.", 400);
    const n = await env.DB.prepare("SELECT COUNT(*) AS n FROM ent_pins WHERE ws_id = ?").bind(me.ws_id).first();
    if ((n?.n ?? 0) >= 100) return err("Memory is full (100 pins). Remove some first.", 409);
    await env.DB.prepare("INSERT INTO ent_pins (id, ws_id, text, created_by, created_at) VALUES (?, ?, ?, ?, ?)").bind(id("pin"), me.ws_id, text, me.id, Date.now()).run();
    await snapshot(env, me.ws_id, "pin added", true);
    return json({ ok: true });
  }
  const pm = path.match(/^\/memory\/pins\/(pin_[a-f0-9]{20})$/);
  if (pm && m === "DELETE") {
    need("memory.write");
    await env.DB.prepare("DELETE FROM ent_pins WHERE ws_id = ? AND id = ?").bind(me.ws_id, pm[1]).run();
    await snapshot(env, me.ws_id, "pin removed", true);
    return json({ ok: true });
  }
  if (m === "GET" && path === "/memory/verify") {
    need("chat");
    const { results } = await env.DB.prepare("SELECT seq, at, data, prev_hash, hash FROM ent_snapshots WHERE ws_id = ? ORDER BY seq").bind(me.ws_id).all();
    return json(await verifySnapshots(results));
  }
  const rm = path.match(/^\/memory\/restore\/(\d{1,9})$/);
  if (rm && m === "POST") {
    need("settings.manage");
    const { results } = await env.DB.prepare("SELECT seq, at, data, prev_hash, hash FROM ent_snapshots WHERE ws_id = ? AND seq <= ? ORDER BY seq").bind(me.ws_id, Number(rm[1])).all();
    const v = await verifySnapshots(results);
    if (!v.ok || !results.length || results[results.length - 1].seq !== Number(rm[1])) return err("That snapshot failed its integrity check, so it wasn't restored.", 409);
    const data = JSON.parse(results[results.length - 1].data);
    await env.DB.prepare("DELETE FROM ent_pins WHERE ws_id = ?").bind(me.ws_id).run();
    for (const p of data.pins ?? []) await env.DB.prepare("INSERT INTO ent_pins (id, ws_id, text, created_by, created_at) VALUES (?, ?, ?, ?, ?)").bind(id("pin"), me.ws_id, p, me.id, Date.now()).run();
    await snapshot(env, me.ws_id, `restored from #${rm[1]}`, true);
    await eauth.entAudit(env, me.ws_id, me.id, "MEMORY_RESTORED", `#${rm[1]}`);
    return json({ ok: true, restored_pins: (data.pins ?? []).length });
  }

  // ---- Knowledge vault (RAG) ----
  if (m === "GET" && path === "/docs") {
    need("chat");
    const { results } = await env.DB.prepare("SELECT id, name, kind, bytes, chunks, status, created_at FROM ent_docs WHERE ws_id = ? ORDER BY created_at DESC").bind(me.ws_id).all();
    const used = results.reduce((a, d) => a + (d.bytes ?? 0), 0);
    return json({ docs: results, used_bytes: used, limit_bytes: tier.rag_gb * 1024 ** 3 });
  }
  if (m === "POST" && path === "/docs") { need("docs.write"); return uploadDoc(request, env, me, tier, url); }
  const dm = path.match(/^\/docs\/(doc_[a-f0-9]{20})$/);
  if (dm && m === "DELETE") {
    need("docs.write");
    const { results } = await env.DB.prepare("SELECT id FROM ent_chunks WHERE ws_id = ? AND doc_id = ?").bind(me.ws_id, dm[1]).all();
    if (env.KNOWLEDGE && results.length) for (let i = 0; i < results.length; i += 100) await env.KNOWLEDGE.deleteByIds(results.slice(i, i + 100).map((r) => r.id));
    await env.DB.prepare("DELETE FROM ent_chunks WHERE ws_id = ? AND doc_id = ?").bind(me.ws_id, dm[1]).run();
    await env.DB.prepare("DELETE FROM ent_docs WHERE ws_id = ? AND id = ?").bind(me.ws_id, dm[1]).run();
    await eauth.entAudit(env, me.ws_id, me.id, "DOC_DELETED", dm[1]);
    return json({ ok: true });
  }

  // ---- Team ----
  if (m === "GET" && path === "/team") {
    const { results } = await env.DB.prepare("SELECT id, email, role, status, created_at, last_login_at FROM ent_members WHERE ws_id = ? ORDER BY created_at").bind(me.ws_id).all();
    return json({ members: results.map((r) => wsCan(me.role, "team.manage") || r.id === me.id ? r : { ...r, email: maskEmail(r.email) }), roles: WS_ROLES });
  }
  if (m === "POST" && path === "/team") {
    need("team.manage");
    const b = z.object({ email: z.string().trim().toLowerCase().email().max(254), role: z.enum(WS_ROLES) }).safeParse(await body(request));
    if (!b.success) return err("Send an email and a role.", 400);
    if (b.data.role === "OWNER" && me.role !== "OWNER") return err("Only the owner can add another owner.", 403);
    const seats = await env.DB.prepare("SELECT COUNT(*) AS n FROM ent_members WHERE ws_id = ? AND status != 'disabled'").bind(me.ws_id).first();
    if ((seats?.n ?? 0) >= tier.seats) return err(`All ${tier.seats} seats are used. Upgrade the plan or turn someone off first.`, 409);
    const inv = await eauth.newInvite(env, me.ws_id, b.data.email, b.data.role);
    await eauth.entAudit(env, me.ws_id, me.id, "MEMBER_INVITED", `${maskEmail(b.data.email)} as ${b.data.role}`);
    return json({ invite_link: inv.link, expires_days: eauth.INVITE_DAYS });
  }
  const mm = path.match(/^\/team\/(mem_[a-f0-9]{20})$/);
  if (mm && m === "PATCH") {
    need("team.manage");
    if (mm[1] === me.id) return err("You can't change your own access.", 400);
    const target = await env.DB.prepare("SELECT * FROM ent_members WHERE ws_id = ? AND id = ?").bind(me.ws_id, mm[1]).first();
    if (!target) return err("Member not found.", 404);
    if (target.role === "OWNER" && me.role !== "OWNER") return err("Only an owner can change an owner.", 403);
    const b = await body(request);
    if (b.status === "disabled") {
      await env.DB.prepare("UPDATE ent_members SET status = 'disabled' WHERE id = ? AND ws_id = ?").bind(target.id, me.ws_id).run();
      await env.DB.prepare("UPDATE ent_sessions SET revoked_at = ? WHERE member_id = ? AND revoked_at IS NULL").bind(Date.now(), target.id).run();
    } else if (WS_ROLES.includes(b.role)) {
      if (b.role === "OWNER" && me.role !== "OWNER") return err("Only an owner can make an owner.", 403);
      await env.DB.prepare("UPDATE ent_members SET role = ? WHERE id = ? AND ws_id = ?").bind(b.role, target.id, me.ws_id).run();
    } else return err("Send a role or status.", 400);
    await eauth.entAudit(env, me.ws_id, me.id, "MEMBER_CHANGED", `${target.id} ${b.status ?? b.role}`);
    return json({ ok: true });
  }

  // ---- Approvals and webhooks (no autonomous outside actions) ----
  if (m === "GET" && path === "/webhooks") {
    const { results } = await env.DB.prepare("SELECT id, name, url, created_at FROM ent_webhooks WHERE ws_id = ? ORDER BY created_at").bind(me.ws_id).all();
    return json({ webhooks: results, limit: tier.webhooks });
  }
  if (m === "POST" && path === "/webhooks") {
    need("webhooks.manage");
    const b = await body(request);
    const u = safeWebhookUrl(b.url);
    const name = String(b.name ?? "").trim().slice(0, 60);
    if (!u || !name) return err("Give it a name and a public https link.", 400);
    const n = await env.DB.prepare("SELECT COUNT(*) AS n FROM ent_webhooks WHERE ws_id = ?").bind(me.ws_id).first();
    if ((n?.n ?? 0) >= tier.webhooks) return err(`Your plan allows ${tier.webhooks} webhooks.`, 409);
    const secret = [...crypto.getRandomValues(new Uint8Array(24))].map((x) => x.toString(16).padStart(2, "0")).join("");
    await env.DB.prepare("INSERT INTO ent_webhooks (id, ws_id, name, url, secret, created_at) VALUES (?, ?, ?, ?, ?, ?)").bind(id("hook"), me.ws_id, name, u, secret, Date.now()).run();
    return json({ ok: true, signing_secret: secret, note: "Shown once. Your receiver checks the X-XV-Signature header (HMAC-SHA256 of the body)." });
  }
  if (m === "GET" && path === "/approvals") {
    const { results } = await env.DB.prepare("SELECT a.*, h.name AS hook_name FROM ent_approvals a LEFT JOIN ent_webhooks h ON h.id = a.webhook_id AND h.ws_id = a.ws_id WHERE a.ws_id = ? ORDER BY a.created_at DESC LIMIT 100").bind(me.ws_id).all();
    return json({ approvals: results.map((r) => ({ ...r, payload: safeParse(r.payload, {}) })) });
  }
  if (m === "POST" && path === "/approvals") {
    need("chat");
    const b = await body(request);
    const hook = await env.DB.prepare("SELECT id FROM ent_webhooks WHERE ws_id = ? AND id = ?").bind(me.ws_id, String(b.webhook_id ?? "")).first();
    if (!hook) return err("Pick one of this workspace's webhooks.", 400);
    const payload = JSON.stringify({ title: String(b.title ?? "").slice(0, 120), text: redactPii(String(b.text ?? "")).slice(0, 8000) });
    await env.DB.prepare("INSERT INTO ent_approvals (id, ws_id, requested_by, webhook_id, payload, status, created_at) VALUES (?, ?, ?, ?, ?, 'pending', ?)").bind(id("apr"), me.ws_id, me.id, hook.id, payload, Date.now()).run();
    return json({ ok: true, status: "pending" });
  }
  const am = path.match(/^\/approvals\/(apr_[a-f0-9]{20})\/(approve|reject)$/);
  if (am && m === "POST") {
    need("approvals.decide");
    const a = await env.DB.prepare("SELECT * FROM ent_approvals WHERE ws_id = ? AND id = ?").bind(me.ws_id, am[1]).first();
    if (!a || a.status !== "pending") return err("Pending request not found.", 404);
    if (a.requested_by === me.id) return err("Someone else has to approve your own request.", 403);
    if (am[2] === "reject") {
      await env.DB.prepare("UPDATE ent_approvals SET status = 'rejected', decided_by = ?, decided_at = ? WHERE id = ? AND ws_id = ?").bind(me.id, Date.now(), a.id, me.ws_id).run();
      return json({ ok: true, status: "rejected" });
    }
    const hook = await env.DB.prepare("SELECT * FROM ent_webhooks WHERE ws_id = ? AND id = ?").bind(me.ws_id, a.webhook_id).first();
    const bodyText = JSON.stringify({ workspace: me.ws_id, approval: a.id, approved_by: me.id, ...safeParse(a.payload, {}) });
    const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(hook.secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    const sig = [...new Uint8Array(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(bodyText)))].map((x) => x.toString(16).padStart(2, "0")).join("");
    let status = "sent";
    try {
      const r = await fetch(hook.url, { method: "POST", headers: { "content-type": "application/json", "x-xv-signature": sig }, body: bodyText, redirect: "manual", signal: AbortSignal.timeout(10000) });
      if (!r.ok) status = `failed (${r.status})`;
    } catch { status = "failed (unreachable)"; }
    await env.DB.prepare("UPDATE ent_approvals SET status = ?, decided_by = ?, decided_at = ? WHERE id = ? AND ws_id = ?").bind(status, me.id, Date.now(), a.id, me.ws_id).run();
    await eauth.entAudit(env, me.ws_id, me.id, "APPROVAL_SENT", `${a.id} ${status}`);
    return json({ ok: true, status });
  }

  // ---- Analytics and export ----
  if (m === "GET" && path === "/analytics") {
    need("analytics.read");
    const mo = month();
    const { results: byMember } = await env.DB.prepare("SELECT u.member_id, m.email, SUM(u.input) AS input, SUM(u.output) AS output, SUM(u.cache_read) AS cache_read, COUNT(*) AS calls FROM ent_usage u LEFT JOIN ent_members m ON m.id = u.member_id WHERE u.ws_id = ? AND u.month = ? GROUP BY u.member_id").bind(me.ws_id, mo).all();
    const { results: byModel } = await env.DB.prepare("SELECT model, SUM(input) AS input, SUM(output) AS output, COUNT(*) AS calls FROM ent_usage WHERE ws_id = ? AND month = ? GROUP BY model").bind(me.ws_id, mo).all();
    const threads = await env.DB.prepare("SELECT COUNT(*) AS n FROM ent_threads WHERE ws_id = ?").bind(me.ws_id).first();
    const docs = await env.DB.prepare("SELECT COUNT(*) AS n FROM ent_docs WHERE ws_id = ?").bind(me.ws_id).first();
    const { results: log } = await env.DB.prepare("SELECT action, detail, at FROM ent_audit WHERE ws_id = ? ORDER BY at DESC LIMIT 50").bind(me.ws_id).all();
    return json({
      month: mo, by_member: byMember.map((r) => ({ ...r, email: maskEmail(r.email ?? ""), credits: credits(r) })), by_model: byModel,
      used: await monthUsage(env, me.ws_id), allowance: tier.ai_credits, threads: threads?.n ?? 0, docs: docs?.n ?? 0, activity: log,
    });
  }
  if (m === "GET" && path === "/export") {
    need("export");
    const { results: th } = await env.DB.prepare("SELECT id, title, mode, folder, updated_at FROM ent_threads WHERE ws_id = ? AND (member_id = ? OR shared = 1)").bind(me.ws_id, me.id).all();
    const out = { workspace: me.ws_name, exported_at: new Date().toISOString(), note: "Personal data was redacted before storage.", threads: [] };
    for (const t of th.slice(0, 200)) {
      const { results } = await env.DB.prepare("SELECT role, content, created_at FROM ent_messages WHERE ws_id = ? AND thread_id = ? ORDER BY created_at").bind(me.ws_id, t.id).all();
      out.threads.push({ ...t, messages: results });
    }
    await eauth.entAudit(env, me.ws_id, me.id, "EXPORT", `${out.threads.length} threads`);
    return new Response(JSON.stringify(out, null, 2), { headers: { ...JSONH, "content-disposition": 'attachment; filename="xv-workspace-export.json"' } });
  }

  // ---- Settings ----
  if (m === "PUT" && path === "/settings") {
    need("settings.manage");
    const b = await body(request);
    const branding = { white_label: !!b.white_label, accent: /^#[0-9a-fA-F]{6}$/.test(String(b.accent ?? "")) ? b.accent : null, display_name: String(b.display_name ?? "").slice(0, 60) };
    await env.DB.prepare("UPDATE ent_workspaces SET branding = ? WHERE id = ?").bind(JSON.stringify(branding), me.ws_id).run();
    await eauth.entAudit(env, me.ws_id, me.id, "SETTINGS_CHANGED", "branding");
    return json({ branding });
  }
  return err("Not found.", 404);
}

// ---------- helpers ----------

function safeParse(s, d) { try { return JSON.parse(s); } catch { return d; } }
function maskEmail(e) { const [u, d] = String(e).split("@"); return d ? `${u.slice(0, 1)}***@${d}` : "***"; }

async function thread(env, me, threadId, ownerOnly = false) {
  const t = await env.DB.prepare("SELECT * FROM ent_threads WHERE ws_id = ? AND id = ?").bind(me.ws_id, threadId).first();
  if (!t || (t.member_id !== me.id && !t.shared)) throw new Stop(404, "Thread not found.");
  if (ownerOnly && t.member_id !== me.id && !wsCan(me.role, "settings.manage")) throw new Stop(403, "Only the person who started this thread can change it.");
  return t;
}

export async function monthUsage(env, wsId) {
  const r = await env.DB.prepare("SELECT COALESCE(SUM(input), 0) AS input, COALESCE(SUM(output), 0) AS output FROM ent_usage WHERE ws_id = ? AND month = ?").bind(wsId, month()).first();
  return credits(r);
}

/** Writes a hash-chained snapshot of the workspace memory when the 30s / 2-prompt rule is due (or forced). */
export async function snapshot(env, wsId, reason, force = false) {
  const st = await env.DB.prepare("SELECT seq, at, hash FROM ent_snapshots WHERE ws_id = ? ORDER BY seq DESC LIMIT 1").bind(wsId).first();
  const ws = await env.DB.prepare("SELECT prompts_since_wrap FROM ent_workspaces WHERE id = ?").bind(wsId).first();
  const promptsSince = ws?.prompts_since_wrap ?? 0;
  if (!force && !wrapDue({ lastAt: st?.at ?? 0, promptsSince })) return null;
  const pins = (await env.DB.prepare("SELECT text FROM ent_pins WHERE ws_id = ? ORDER BY created_at").bind(wsId).all()).results.map((p) => p.text);
  const threads = (await env.DB.prepare("SELECT id, title, updated_at FROM ent_threads WHERE ws_id = ? ORDER BY updated_at DESC LIMIT 50").bind(wsId).all()).results;
  const data = JSON.stringify({ policy: WRAP.NAME, pins, threads });
  const seq = (st?.seq ?? 0) + 1;
  const at = Date.now();
  const prev = st?.hash ?? "0".repeat(64);
  await env.DB.prepare("INSERT INTO ent_snapshots (ws_id, seq, at, reason, data, prev_hash, hash) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(wsId, seq, at, String(reason).slice(0, 60), data, prev, await snapshotHash(prev, seq, at, data)).run();
  await env.DB.prepare("UPDATE ent_workspaces SET prompts_since_wrap = 0 WHERE id = ?").bind(wsId).run();
  return seq;
}

async function embed(env, texts) {
  const out = [];
  for (let i = 0; i < texts.length; i += 50) {
    const r = await env.AI.run(EMBED_MODEL, { text: texts.slice(i, i + 50) });
    out.push(...(r.data ?? []));
  }
  return out;
}

async function retrieve(env, wsId, question) {
  if (!env.AI || !env.KNOWLEDGE) return [];
  const has = await env.DB.prepare("SELECT 1 FROM ent_docs WHERE ws_id = ? AND status = 'ready' LIMIT 1").bind(wsId).first();
  if (!has) return [];
  try {
    const [vec] = await embed(env, [question.slice(0, 2000)]);
    const res = await env.KNOWLEDGE.query(vec, { topK: 6, filter: { ws: wsId }, returnMetadata: "none" });
    const ids = (res.matches ?? []).filter((x) => x.score >= 0.35).map((x) => x.id);
    if (!ids.length) return [];
    const { results } = await env.DB.prepare(`SELECT c.id, c.text, c.doc_id, d.name AS doc_name FROM ent_chunks c JOIN ent_docs d ON d.id = c.doc_id AND d.ws_id = c.ws_id WHERE c.ws_id = ? AND c.id IN (${ids.map(() => "?").join(",")})`).bind(wsId, ...ids).all();
    return ids.map((i) => results.find((r) => r.id === i)).filter(Boolean);
  } catch (e) {
    console.error("retrieve", e?.message);
    return [];
  }
}

async function uploadDoc(request, env, me, tier, url) {
  if (!env.AI || !env.KNOWLEDGE) return err("Document search isn't connected yet.", 503);
  const name = String(url.searchParams.get("name") ?? "").replace(/[^\w .()-]/g, "").slice(0, 120);
  if (!name) return err("Send the file name.", 400);
  const bytes = new Uint8Array(await request.arrayBuffer());
  const type = (request.headers.get("content-type") ?? "").split(";")[0].trim();
  const chk = checkUpload(name, type, bytes);
  if (!chk.ok) return err(chk.error, 400);
  const used = await env.DB.prepare("SELECT COALESCE(SUM(bytes), 0) AS b FROM ent_docs WHERE ws_id = ?").bind(me.ws_id).first();
  if ((used?.b ?? 0) + bytes.length > tier.rag_gb * 1024 ** 3) return err(`Your plan's ${tier.rag_gb} GB document space is full.`, 409);
  let text;
  if (chk.kind === "pdf" || chk.kind === "docx") {
    const conv = await env.AI.toMarkdown([{ name, blob: new Blob([bytes], { type: type || "application/octet-stream" }) }]);
    text = conv?.[0]?.data ?? "";
  } else {
    text = new TextDecoder().decode(bytes);
  }
  text = redactPii(text);
  const chunks = chunkText(text);
  if (!chunks.length) return err("No readable text was found in that file.", 400);
  const docId = id("doc");
  const sha = [...new Uint8Array(await crypto.subtle.digest("SHA-256", bytes))].map((b) => b.toString(16).padStart(2, "0")).join("");
  await env.DB.prepare("INSERT INTO ent_docs (id, ws_id, name, kind, bytes, chunks, status, sha256, created_by, created_at) VALUES (?, ?, ?, ?, ?, ?, 'indexing', ?, ?, ?)")
    .bind(docId, me.ws_id, name, chk.kind, bytes.length, chunks.length, sha, me.id, Date.now()).run();
  const vectors = await embed(env, chunks);
  const rows = chunks.map((t, i) => ({ id: `${docId}_${i}`, text: t, i }));
  for (let i = 0; i < rows.length; i += 50) {
    await env.DB.batch(rows.slice(i, i + 50).map((r) => env.DB.prepare("INSERT INTO ent_chunks (id, ws_id, doc_id, idx, text) VALUES (?, ?, ?, ?, ?)").bind(r.id, me.ws_id, docId, r.i, r.text)));
  }
  for (let i = 0; i < rows.length; i += 100) {
    await env.KNOWLEDGE.upsert(rows.slice(i, i + 100).map((r) => ({ id: r.id, values: vectors[r.i], metadata: { ws: me.ws_id, doc: docId } })));
  }
  await env.DB.prepare("UPDATE ent_docs SET status = 'ready' WHERE id = ? AND ws_id = ?").bind(docId, me.ws_id).run();
  await eauth.entAudit(env, me.ws_id, me.id, "DOC_ADDED", `${name} (${chunks.length} parts)`);
  return json({ id: docId, chunks: chunks.length, note: "Personal data in the file was redacted before indexing." }, 201);
}

async function chat(request, env, ctx, me, tier, b) {
  if (keyMissing(env)) return err("Lil XV isn't connected yet.", 503);
  if (await getFlag(env, "ai_kill", false)) return err("Lil XV is paused for maintenance. Try again soon.", 503);
  if (me.ai_paused) return err("Lil XV is paused for this workspace. Ask your owner.", 403);
  const used = await monthUsage(env, me.ws_id);
  if (tier.ai_credits != null && used >= tier.ai_credits) return err("This workspace has used its Lil XV allowance for the month. Your owner can upgrade.", 429);
  const mode = ENT_MODES[b.mode] ? b.mode : "CONCIERGE";
  const depth = ["QUICK", "STANDARD", "DEEP"].includes(b.depth) ? b.depth : "STANDARD";
  let t;
  if (b.thread_id) t = await thread(env, me, String(b.thread_id));
  const history = t ? (await env.DB.prepare("SELECT role, content FROM ent_messages WHERE ws_id = ? AND thread_id = ? ORDER BY created_at DESC LIMIT 30").bind(me.ws_id, t.id).all()).results.reverse() : [];
  const pins = (await env.DB.prepare("SELECT text FROM ent_pins WHERE ws_id = ? ORDER BY created_at").bind(me.ws_id).all()).results.map((p) => p.text);
  const prompt = String(b.prompt ?? "");
  const sources = b.use_docs === false ? [] : await retrieve(env, me.ws_id, redactPii(prompt));
  const built = buildEntRequest({ history, prompt, mode, depth, pins, sources, tier, workspaceName: me.ws_name });
  if (!built.ok) return err(built.error, 400);
  const now = Date.now();
  if (!t) {
    t = { id: id("thr"), title: built.redactedPrompt.slice(0, 60) };
    await env.DB.prepare("INSERT INTO ent_threads (id, ws_id, member_id, title, mode, folder, shared, created_at, updated_at) VALUES (?, ?, ?, ?, ?, '', 0, ?, ?)").bind(t.id, me.ws_id, me.id, t.title, mode, now, now).run();
  }
  await env.DB.prepare("INSERT INTO ent_messages (ws_id, thread_id, member_id, role, content, created_at) VALUES (?, ?, ?, 'user', ?, ?)").bind(me.ws_id, t.id, me.id, built.redactedPrompt, now).run();
  await env.DB.prepare("UPDATE ent_workspaces SET prompts_since_wrap = prompts_since_wrap + 1 WHERE id = ?").bind(me.ws_id).run();

  const { readable, writable } = new TransformStream();
  const w = writable.getWriter();
  const enc = new TextEncoder();
  const send = (o) => w.write(enc.encode(`data: ${JSON.stringify(o)}\n\n`));
  const srcView = sources.map((s, i) => ({ ref: `S${i + 1}`, doc: s.doc_name, text: s.text.slice(0, 600) }));
  const pump = async () => {
    let full = "";
    try {
      await send({ type: "meta", thread_id: t.id, model: built.route.model, sources: srcView });
      const stream = client(env).beta.messages.stream(built.params);
      for await (const ev of stream) {
        if (ev.type === "content_block_delta" && ev.delta?.type === "text_delta") { full += ev.delta.text; await send({ type: "text", text: ev.delta.text }); }
      }
      const final = await stream.finalMessage();
      if (final.stop_reason === "refusal") { full = REFUSAL_TEXT; await send({ type: "text", text: REFUSAL_TEXT }); }
      const u = usageRow(final.usage);
      await env.DB.prepare("INSERT INTO ent_usage (ws_id, member_id, month, model, input, output, cache_read, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
        .bind(me.ws_id, me.id, month(), final.model ?? built.route.model, u.input + u.cacheWrite, u.output, u.cacheRead, Date.now()).run();
      await env.DB.prepare("INSERT INTO ent_messages (ws_id, thread_id, member_id, role, content, sources, created_at) VALUES (?, ?, ?, 'assistant', ?, ?, ?)")
        .bind(me.ws_id, t.id, me.id, redactPii(full), JSON.stringify(srcView.map(({ ref, doc }) => ({ ref, doc }))), Date.now()).run();
      await env.DB.prepare("UPDATE ent_threads SET updated_at = ? WHERE id = ? AND ws_id = ?").bind(Date.now(), t.id, me.ws_id).run();
      const snap = await snapshot(env, me.ws_id, "auto wrap");
      await send({ type: "done", stop_reason: final.stop_reason, model: final.model ?? built.route.model, wrapped: snap });
    } catch (e) {
      await send({ type: "error", message: friendlyError(apiStatus(e), false, e?.message) });
    } finally {
      await w.close();
    }
  };
  ctx.waitUntil(pump());
  return new Response(readable, { headers: { "content-type": "text/event-stream; charset=utf-8", "cache-control": "no-store" } });
}

// ---------- Owner admin: workspace management (called from the admin console) ----------

const wsSchema = z.object({
  name: z.string().trim().min(2).max(80),
  tier: z.enum(Object.keys(ENT_TIERS)),
  billing: z.enum(["monthly", "yearly", "partner"]).default("monthly"),
  owner_email: z.string().trim().toLowerCase().email().max(254),
  seat_limit: z.number().int().min(1).max(100000).optional(),
  ai_credit_limit: z.number().int().min(0).optional(),
}).strict();

export async function adminCreateWorkspace(env, body) {
  const v = wsSchema.safeParse(body);
  if (!v.success) throw Object.assign(new Error(v.error.issues[0]?.message ?? "Check the workspace fields."), { status: 400 });
  const d = v.data;
  if (d.tier === "ULTIMATE" && (!d.seat_limit || d.seat_limit < 500)) throw Object.assign(new Error("Ultimate Enterprise is for 500+ seats: set the seat count."), { status: 400 });
  const wsId = id("ws");
  const now = Date.now();
  const tierDef = ENT_TIERS[d.tier];
  const ends = tierDef.term_months ? now + tierDef.term_months * 30.44 * 864e5 : null;
  await env.DB.prepare("INSERT INTO ent_workspaces (id, name, tier, billing, status, seat_limit, ai_credit_limit, ai_paused, branding, prompts_since_wrap, term_ends_at, created_at) VALUES (?, ?, ?, ?, 'active', ?, ?, 0, '{}', 0, ?, ?)")
    .bind(wsId, d.name, d.tier, d.billing, d.seat_limit ?? null, d.ai_credit_limit ?? null, ends, now).run();
  const inv = await eauth.newInvite(env, wsId, d.owner_email, "OWNER");
  await eauth.entAudit(env, wsId, null, "WORKSPACE_CREATED", `${d.tier} by XV admin`);
  return { workspace_id: wsId, owner_invite_link: inv.link, expires_days: eauth.INVITE_DAYS };
}

export async function adminListWorkspaces(env) {
  const { results } = await env.DB.prepare(
    "SELECT w.id, w.name, w.tier, w.billing, w.status, w.seat_limit, w.ai_credit_limit, w.ai_paused, w.term_ends_at, w.created_at, (SELECT COUNT(*) FROM ent_members m WHERE m.ws_id = w.id AND m.status != 'disabled') AS seats_used, (SELECT COUNT(*) FROM ent_docs d WHERE d.ws_id = w.id) AS docs FROM ent_workspaces w ORDER BY w.created_at DESC",
  ).all();
  const mo = month();
  const out = [];
  for (const w of results) {
    const t = tierOf(w);
    const u = await env.DB.prepare("SELECT COALESCE(SUM(input), 0) AS input, COALESCE(SUM(output), 0) AS output FROM ent_usage WHERE ws_id = ? AND month = ?").bind(w.id, mo).first();
    out.push({ ...w, tier_label: t.label, seats: t.seats, ai_credits: t.ai_credits, ai_used: credits(u) });
  }
  return { workspaces: out, tiers: ENT_TIERS };
}

export async function adminUpdateWorkspace(env, wsId, body) {
  const w = await env.DB.prepare("SELECT * FROM ent_workspaces WHERE id = ?").bind(String(wsId)).first();
  if (!w) throw Object.assign(new Error("Workspace not found."), { status: 404 });
  const tier = body.tier && ENT_TIERS[body.tier] ? body.tier : w.tier;
  const status = ["active", "suspended"].includes(body.status) ? body.status : w.status;
  const paused = body.ai_paused == null ? w.ai_paused : (body.ai_paused ? 1 : 0);
  const seats = body.seat_limit === null ? null : Number.isInteger(body.seat_limit) ? body.seat_limit : w.seat_limit;
  await env.DB.prepare("UPDATE ent_workspaces SET tier = ?, status = ?, ai_paused = ?, seat_limit = ? WHERE id = ?").bind(tier, status, paused, seats, w.id).run();
  if (status === "suspended") await env.DB.prepare("UPDATE ent_sessions SET revoked_at = ? WHERE ws_id = ? AND revoked_at IS NULL").bind(Date.now(), w.id).run();
  await eauth.entAudit(env, w.id, null, "WORKSPACE_CHANGED", `tier=${tier} status=${status} ai_paused=${paused}`);
  return adminListWorkspaces(env);
}
