// Enterprise member sign-in: an owner/admin makes an invite link; the member opens it and saves
// a passkey (that's their MFA). After that they sign in with "Use my passkey" (no password, no
// email needed). Sessions are HttpOnly, Secure, SameSite=Strict cookies scoped to one workspace.
import {
  generateRegistrationOptions, verifyRegistrationResponse,
  generateAuthenticationOptions, verifyAuthenticationResponse,
} from "@simplewebauthn/server";
import { sha256Hex } from "../audit.js";
import { b64url, fromB64url, cookie, readCookie, origin, ipHash } from "../auth.js";

export const ENT_COOKIE = "__Host-xvent";
const PENDING = "__Host-xventp";
const SESSION_HOURS = 12;
const IDLE_MIN = 60;
const PENDING_MS = 5 * 60_000;
export const INVITE_DAYS = 7;

const rp = (env) => new URL(origin(env)).hostname;
const rand = (n = 32) => b64url(crypto.getRandomValues(new Uint8Array(n)));
const json = (d, s = 200, extra = {}) => new Response(JSON.stringify(d), { status: s, headers: { "content-type": "application/json", "cache-control": "no-store", ...extra } });

export async function newInvite(env, wsId, email, role) {
  const token = rand(24);
  const id = "mem_" + [...crypto.getRandomValues(new Uint8Array(10))].map((b) => b.toString(16).padStart(2, "0")).join("");
  const existing = await env.DB.prepare("SELECT id, status FROM ent_members WHERE ws_id = ? AND email = ?").bind(wsId, email).first();
  if (existing && existing.status === "active") throw Object.assign(new Error("That person is already in this workspace."), { status: 409 });
  if (existing) {
    await env.DB.prepare("UPDATE ent_members SET role = ?, invite_hash = ?, invite_expires = ?, status = 'invited' WHERE id = ?")
      .bind(role, await sha256Hex(token), Date.now() + INVITE_DAYS * 864e5, existing.id).run();
    return { member_id: existing.id, link: `${origin(env)}/enterprise/join#${token}` };
  }
  await env.DB.prepare("INSERT INTO ent_members (id, ws_id, email, role, status, invite_hash, invite_expires, created_at) VALUES (?, ?, ?, ?, 'invited', ?, ?, ?)")
    .bind(id, wsId, email, role, await sha256Hex(token), Date.now() + INVITE_DAYS * 864e5, Date.now()).run();
  return { member_id: id, link: `${origin(env)}/enterprise/join#${token}` };
}

async function savePending(env, memberId, kind, challenge) {
  const id = rand(24);
  await env.DB.prepare("INSERT INTO ent_challenges (id, member_id, kind, challenge, expires_at) VALUES (?, ?, ?, ?, ?)")
    .bind(await sha256Hex(id), memberId, kind, challenge, Date.now() + PENDING_MS).run();
  return id;
}

async function takePending(request, env, kind) {
  const id = readCookie(request, PENDING);
  if (!id) return null;
  const h = await sha256Hex(id);
  const row = await env.DB.prepare("SELECT * FROM ent_challenges WHERE id = ?").bind(h).first();
  await env.DB.prepare("DELETE FROM ent_challenges WHERE id = ? OR expires_at < ?").bind(h, Date.now()).run();
  return row && row.kind === kind && row.expires_at > Date.now() ? row : null;
}

/** POST /enterprise/api/join/start { token } -> passkey creation options */
export async function joinStart(env, body) {
  const token = String(body?.token ?? "");
  if (token.length < 20) return json({ error: "This invite link isn't complete." }, 400);
  const m = await env.DB.prepare("SELECT m.*, w.name AS ws_name, w.status AS ws_status FROM ent_members m JOIN ent_workspaces w ON w.id = m.ws_id WHERE m.invite_hash = ?").bind(await sha256Hex(token)).first();
  if (!m || m.status !== "invited" || m.invite_expires < Date.now()) return json({ error: "This invite has expired or was already used. Ask for a new one." }, 410);
  if (m.ws_status !== "active") return json({ error: "This workspace is paused." }, 403);
  const options = await generateRegistrationOptions({
    rpName: "XV Cinematiq Enterprise", rpID: rp(env), userName: m.email, userDisplayName: `${m.email} · ${m.ws_name}`,
    userID: new TextEncoder().encode(m.id), attestationType: "none",
    authenticatorSelection: { residentKey: "required", userVerification: "required" },
  });
  const pid = await savePending(env, m.id, "join", options.challenge);
  return json({ options, workspace: m.ws_name, email: m.email, role: m.role }, 200, { "set-cookie": cookie(PENDING, pid, PENDING_MS / 1000) });
}

/** POST /enterprise/api/join/finish { response } */
export async function joinFinish(request, env, body, verify = verifyRegistrationResponse) {
  const p = await takePending(request, env, "join");
  if (!p) return json({ error: "That took too long. Open the invite link again." }, 401);
  let info;
  try {
    const v = await verify({ response: body?.response, expectedChallenge: p.challenge, expectedOrigin: origin(env), expectedRPID: rp(env), requireUserVerification: true });
    if (!v.verified) throw new Error("no");
    info = v.registrationInfo;
  } catch {
    return json({ error: "The passkey couldn't be saved. Try again." }, 400);
  }
  const m = await env.DB.prepare("SELECT * FROM ent_members WHERE id = ?").bind(p.member_id).first();
  if (!m || m.status !== "invited") return json({ error: "This invite was already used." }, 410);
  const c = info.credential;
  await env.DB.prepare("INSERT INTO ent_passkeys (id, member_id, ws_id, public_key, counter, transports, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(c.id, m.id, m.ws_id, b64url(c.publicKey), c.counter ?? 0, JSON.stringify(c.transports ?? []), Date.now()).run();
  await env.DB.prepare("UPDATE ent_members SET status = 'active', invite_hash = NULL, invite_expires = NULL WHERE id = ?").bind(m.id).run();
  await entAudit(env, m.ws_id, m.id, "MEMBER_JOINED", m.email);
  return startSession(request, env, m);
}

/** POST /enterprise/api/login/start -> passkey options (discoverable: no email needed) */
export async function loginStart(env) {
  const options = await generateAuthenticationOptions({ rpID: rp(env), userVerification: "required" });
  const pid = await savePending(env, "", "login", options.challenge);
  return json({ options }, 200, { "set-cookie": cookie(PENDING, pid, PENDING_MS / 1000) });
}

/** POST /enterprise/api/login/finish { response } */
export async function loginFinish(request, env, body, verify = verifyAuthenticationResponse) {
  const p = await takePending(request, env, "login");
  if (!p) return json({ error: "That took too long. Try again." }, 401);
  const pk = await env.DB.prepare("SELECT * FROM ent_passkeys WHERE id = ?").bind(String(body?.response?.id ?? "")).first();
  if (!pk) return json({ error: "This passkey isn't registered here." }, 401);
  try {
    const v = await verify({
      response: body.response, expectedChallenge: p.challenge, expectedOrigin: origin(env), expectedRPID: rp(env), requireUserVerification: true,
      credential: { id: pk.id, publicKey: fromB64url(pk.public_key), counter: pk.counter, transports: pk.transports ? JSON.parse(pk.transports) : undefined },
    });
    if (!v.verified) throw new Error("no");
    await env.DB.prepare("UPDATE ent_passkeys SET counter = ?, last_used_at = ? WHERE id = ?").bind(v.authenticationInfo.newCounter, Date.now(), pk.id).run();
  } catch {
    return json({ error: "The passkey check failed." }, 401);
  }
  const m = await env.DB.prepare("SELECT * FROM ent_members WHERE id = ?").bind(pk.member_id).first();
  const w = await env.DB.prepare("SELECT status FROM ent_workspaces WHERE id = ?").bind(pk.ws_id).first();
  if (!m || m.status !== "active") return json({ error: "Your access was turned off. Ask your workspace owner." }, 403);
  if (!w || w.status !== "active") return json({ error: "This workspace is paused." }, 403);
  return startSession(request, env, m);
}

async function startSession(request, env, m) {
  const token = rand(32);
  const now = Date.now();
  await env.DB.prepare("INSERT INTO ent_sessions (id_hash, member_id, ws_id, created_at, expires_at, last_seen_at, ip_hash) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(await sha256Hex(token), m.id, m.ws_id, now, now + SESSION_HOURS * 3600_000, now, await ipHash(request)).run();
  await env.DB.prepare("UPDATE ent_members SET last_login_at = ? WHERE id = ?").bind(now, m.id).run();
  const h = new Headers({ "content-type": "application/json", "cache-control": "no-store" });
  h.append("set-cookie", cookie(ENT_COOKIE, token, SESSION_HOURS * 3600));
  h.append("set-cookie", cookie(PENDING, "", 0));
  return new Response(JSON.stringify({ ok: true }), { headers: h });
}

/** The signed-in member and their workspace, or null. */
export async function currentMember(request, env) {
  const token = readCookie(request, ENT_COOKIE);
  if (!token || token.length < 20) return null;
  const idHash = await sha256Hex(token);
  const s = await env.DB.prepare("SELECT * FROM ent_sessions WHERE id_hash = ?").bind(idHash).first();
  const now = Date.now();
  if (!s || s.revoked_at || s.expires_at < now || s.last_seen_at < now - IDLE_MIN * 60_000) return null;
  const m = await env.DB.prepare("SELECT m.id, m.ws_id, m.email, m.role, m.status, w.name AS ws_name, w.tier, w.status AS ws_status, w.seat_limit, w.ai_credit_limit, w.ai_paused, w.billing, w.branding FROM ent_members m JOIN ent_workspaces w ON w.id = m.ws_id WHERE m.id = ? AND m.ws_id = ?")
    .bind(s.member_id, s.ws_id).first();
  if (!m || m.status !== "active" || m.ws_status !== "active") return null;
  if (now - s.last_seen_at > 60_000) await env.DB.prepare("UPDATE ent_sessions SET last_seen_at = ? WHERE id_hash = ?").bind(now, idHash).run();
  return { ...m, sessionHash: idHash };
}

export async function logout(env, me) {
  if (me) await env.DB.prepare("UPDATE ent_sessions SET revoked_at = ? WHERE id_hash = ?").bind(Date.now(), me.sessionHash).run();
  return json({ ok: true }, 200, { "set-cookie": cookie(ENT_COOKIE, "", 0) });
}

/** Workspace activity log (per tenant). */
export async function entAudit(env, wsId, memberId, action, detail) {
  await env.DB.prepare("INSERT INTO ent_audit (ws_id, member_id, action, detail, at) VALUES (?, ?, ?, ?, ?)")
    .bind(wsId, memberId ?? null, action, detail == null ? null : String(detail).slice(0, 300), Date.now()).run();
}
