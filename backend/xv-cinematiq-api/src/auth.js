// Admin sign-in: step 1 proves who you are (Google Sign-In; or, only until Google is set up,
// the owner key for the owner), step 2 is always a passkey. Sessions live in an HttpOnly,
// Secure, SameSite=Strict cookie that page scripts can't read.
// The owner's email is a Worker variable (OWNER_EMAIL) set by the owner, never written in code.
import {
  generateRegistrationOptions, verifyRegistrationResponse,
  generateAuthenticationOptions, verifyAuthenticationResponse,
} from "@simplewebauthn/server";
import { appendAudit, sha256Hex } from "./audit.js";

export const SESSION_COOKIE = "__Host-xvadm";
export const PENDING_COOKIE = "__Host-xvpend";
export const SESSION_HOURS = 12;
export const IDLE_MINUTES = 30;
export const STEP_UP_MAX_MS = 5 * 60_000;
const PENDING_MS = 5 * 60_000;

export const ROLES = ["SUPER_ADMIN", "COMPLIANCE_OFFICER", "SUPPORT_OPS", "READONLY_AUDITOR"];

/** What each role may do. Checked on the server for every request. */
export const PERMS = {
  SUPER_ADMIN: ["overview", "vault.read", "vault.write", "vault.reveal", "vault.shred", "vault.export", "vault.approve", "vault.keys",
    "audit.read", "security.manage", "admins.manage", "launch.manage", "waitlist.manage", "partner.manage", "ops.manage", "telemetry.read"],
  COMPLIANCE_OFFICER: ["overview", "vault.read", "vault.reveal", "vault.shred", "vault.export", "vault.approve", "audit.read", "telemetry.read"],
  SUPPORT_OPS: ["overview", "vault.read", "vault.write", "waitlist.manage", "telemetry.read"],
  READONLY_AUDITOR: ["audit.read", "telemetry.read"],
};

export function can(role, perm) {
  return (PERMS[role] ?? []).includes(perm);
}

export function ownerEmail(env) {
  const e = String(env.OWNER_EMAIL ?? "").trim().toLowerCase();
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e) ? e : "";
}

export function b64url(bytes) {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
export function fromB64url(str) {
  const s = String(str).replace(/-/g, "+").replace(/_/g, "/") + "===".slice((String(str).length + 3) % 4);
  return Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
}
function randomToken(bytes = 32) {
  return b64url(crypto.getRandomValues(new Uint8Array(bytes)));
}

export function origin(env) {
  return env.ADMIN_ORIGIN || "https://xv-cinematiq-api.xvindustries.workers.dev";
}
function rpId(env) {
  return new URL(origin(env)).hostname;
}

export function readCookie(request, name) {
  const all = request.headers.get("cookie") ?? "";
  for (const part of all.split(/;\s*/)) {
    const i = part.indexOf("=");
    if (i > 0 && part.slice(0, i) === name) return part.slice(i + 1);
  }
  return null;
}

export function cookie(name, value, maxAgeSec) {
  return `${name}=${value}; Path=/; HttpOnly; Secure; SameSite=Strict; Max-Age=${maxAgeSec}`;
}

export async function ipHash(request) {
  const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
  return (await sha256Hex(`adm|${ip}`)).slice(0, 24);
}

/** Every state-changing admin request must come from our own page (CSRF guard). */
export function sameOriginWrite(request, env) {
  if (request.method === "GET" || request.method === "HEAD") return true;
  return request.headers.get("origin") === origin(env) && request.headers.get("x-xv-csrf") === "1";
}

// ---------- Owner seed and rate limits ----------

export async function seedOwner(env) {
  const owner = ownerEmail(env);
  if (!owner) return;
  await env.DB.prepare("INSERT OR IGNORE INTO admin_users (email, role, status, invited_by, created_at) VALUES (?, 'SUPER_ADMIN', 'active', 'seed', ?)")
    .bind(owner, Date.now()).run();
}

async function tooManyFailures(env, ip) {
  const r = await env.DB.prepare("SELECT COUNT(*) AS n FROM auth_attempts WHERE ip_hash = ? AND ok = 0 AND at > ?").bind(ip, Date.now() - 15 * 60_000).first();
  return (r?.n ?? 0) >= 10;
}
async function noteAttempt(env, ip, ok) {
  await env.DB.prepare("INSERT INTO auth_attempts (ip_hash, at, ok) VALUES (?, ?, ?)").bind(ip, Date.now(), ok ? 1 : 0).run();
}

// ---------- Google ID token ----------

let certCache = { at: 0, keys: [] };

async function googleKeys(f) {
  if (Date.now() - certCache.at < 3600_000 && certCache.keys.length) return certCache.keys;
  const res = await f("https://www.googleapis.com/oauth2/v3/certs");
  if (!res.ok) throw new Error("Couldn't reach Google to check the sign-in.");
  certCache = { at: Date.now(), keys: (await res.json()).keys ?? [] };
  return certCache.keys;
}

/** Verifies a Google Sign-In ID token (RS256) and returns the verified email. */
export async function verifyGoogleToken(token, clientId, f = fetch, now = Date.now()) {
  const parts = String(token ?? "").split(".");
  if (parts.length !== 3) throw new Error("Bad Google sign-in.");
  let header;
  let claims;
  try {
    header = JSON.parse(new TextDecoder().decode(fromB64url(parts[0])));
    claims = JSON.parse(new TextDecoder().decode(fromB64url(parts[1])));
  } catch {
    throw new Error("Bad Google sign-in.");
  }
  if (header.alg !== "RS256") throw new Error("Bad Google sign-in.");
  const jwk = (await googleKeys(f)).find((k) => k.kid === header.kid);
  if (!jwk) throw new Error("Bad Google sign-in.");
  const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, fromB64url(parts[2]), new TextEncoder().encode(`${parts[0]}.${parts[1]}`));
  if (!ok) throw new Error("Bad Google sign-in.");
  if (!["accounts.google.com", "https://accounts.google.com"].includes(claims.iss)) throw new Error("Bad Google sign-in.");
  if (claims.aud !== clientId) throw new Error("Bad Google sign-in.");
  if (!claims.exp || claims.exp * 1000 < now - 60_000) throw new Error("That Google sign-in expired. Try again.");
  if (claims.email_verified !== true || !claims.email) throw new Error("Your Google email isn't verified.");
  return String(claims.email).toLowerCase();
}

export function resetGoogleKeyCache() {
  certCache = { at: 0, keys: [] };
}

// ---------- Step 1 ----------

async function startPending(env, email) {
  const id = randomToken(24);
  const passkeys = await env.DB.prepare("SELECT id, transports FROM admin_passkeys WHERE email = ?").bind(email).all();
  let next;
  let options;
  if (passkeys.results.length) {
    next = "passkey_login";
    options = await generateAuthenticationOptions({
      rpID: rpId(env),
      allowCredentials: passkeys.results.map((p) => ({ id: p.id, transports: p.transports ? JSON.parse(p.transports) : undefined })),
      userVerification: "required",
    });
  } else {
    next = "passkey_register";
    options = await generateRegistrationOptions({
      rpName: "XV Command Center",
      rpID: rpId(env),
      userName: email,
      userID: new TextEncoder().encode(email),
      attestationType: "none",
      authenticatorSelection: { residentKey: "preferred", userVerification: "required" },
    });
  }
  await env.DB.prepare("INSERT INTO admin_challenges (id, email, kind, challenge, expires_at) VALUES (?, ?, ?, ?, ?)")
    .bind(await sha256Hex(id), email, next, options.challenge, Date.now() + PENDING_MS).run();
  return { id, next, options };
}

/** POST /admin/api/auth/start  { method: "google", credential } | { method: "owner_key", key } */
export async function authStart(request, env, body, f = fetch) {
  const ip = await ipHash(request);
  const ua = request.headers.get("user-agent");
  if (await tooManyFailures(env, ip)) return deny(429, "Too many failed tries. Wait 15 minutes.");
  await seedOwner(env);
  let email;
  try {
    if (body?.method === "google") {
      if (!env.GOOGLE_CLIENT_ID) throw new Error("Google sign-in isn't set up yet.");
      email = await verifyGoogleToken(body.credential, env.GOOGLE_CLIENT_ID, f);
    } else if (body?.method === "owner_key") {
      // Bootstrap only: the owner, and only until Google sign-in is set up.
      if (env.GOOGLE_CLIENT_ID) throw new Error("Use Google sign-in.");
      if (!ownerEmail(env)) throw new Error("Set OWNER_EMAIL in the Worker settings first.");
      if (!(await sameSecret(String(body.key ?? "").trim(), String(env.OWNER_KEY ?? "")))) throw new Error("That key isn't right.");
      email = ownerEmail(env);
    } else {
      throw new Error("Choose a sign-in method.");
    }
  } catch (e) {
    await noteAttempt(env, ip, false);
    await appendAudit(env, { actor: "unknown", action: "LOGIN_FAILED", ip_hash: ip, ua, detail: String(e.message).slice(0, 120) });
    return deny(401, e.message);
  }
  const user = await env.DB.prepare("SELECT email, role, status FROM admin_users WHERE email = ?").bind(email).first();
  if (!user || user.status !== "active") {
    await noteAttempt(env, ip, false);
    await appendAudit(env, { actor: "unknown", action: "LOGIN_FAILED", ip_hash: ip, ua, detail: "not an active admin" });
    return deny(403, "This account isn't an admin here.");
  }
  const p = await startPending(env, email);
  return new Response(JSON.stringify({ next: p.next, options: p.options }), {
    headers: { "content-type": "application/json", "cache-control": "no-store", "set-cookie": cookie(PENDING_COOKIE, p.id, PENDING_MS / 1000) },
  });
}

async function sameSecret(a, b) {
  if (!a || !b) return false;
  // Compare fixed-length digests with a constant-time loop.
  const [x, y] = await Promise.all([sha256Hex(a), sha256Hex(b)]);
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x.charCodeAt(i) ^ y.charCodeAt(i);
  return diff === 0;
}

async function takePending(request, env, kind) {
  const id = readCookie(request, PENDING_COOKIE);
  if (!id) return null;
  const h = await sha256Hex(id);
  const row = await env.DB.prepare("SELECT * FROM admin_challenges WHERE id = ?").bind(h).first();
  await env.DB.prepare("DELETE FROM admin_challenges WHERE id = ? OR expires_at < ?").bind(h, Date.now()).run();
  if (!row || row.kind !== kind || row.expires_at < Date.now()) return null;
  return row;
}

// ---------- Step 2: passkey ----------

/** POST /admin/api/auth/passkey/register  (first passkey for this admin) */
export async function passkeyRegister(request, env, body, verify = verifyRegistrationResponse) {
  const ip = await ipHash(request);
  const pending = await takePending(request, env, "passkey_register");
  if (!pending) return deny(401, "Sign-in timed out. Start again.");
  const existing = await env.DB.prepare("SELECT COUNT(*) AS n FROM admin_passkeys WHERE email = ?").bind(pending.email).first();
  if ((existing?.n ?? 0) > 0) return deny(403, "This account already has a passkey. Sign in with it.");
  const v = await safeVerifyRegistration(env, body?.response, pending.challenge, verify);
  if (!v) {
    await noteAttempt(env, ip, false);
    await appendAudit(env, { actor: pending.email, action: "LOGIN_FAILED", ip_hash: ip, detail: "passkey registration failed" });
    return deny(401, "The passkey couldn't be saved. Try again.");
  }
  await savePasskey(env, pending.email, v, body?.device_name);
  await appendAudit(env, { actor: pending.email, action: "PASSKEY_ADDED", ip_hash: ip, detail: "first passkey" });
  return startSession(request, env, pending.email);
}

/** POST /admin/api/auth/passkey/login */
export async function passkeyLogin(request, env, body, verify = verifyAuthenticationResponse) {
  const ip = await ipHash(request);
  const pending = await takePending(request, env, "passkey_login");
  if (!pending) return deny(401, "Sign-in timed out. Start again.");
  const ok = await checkAssertion(env, pending.email, body?.response, pending.challenge, verify);
  if (!ok) {
    await noteAttempt(env, ip, false);
    await appendAudit(env, { actor: pending.email, action: "LOGIN_FAILED", ip_hash: ip, detail: "passkey check failed" });
    return deny(401, "The passkey check failed. Try again.");
  }
  return startSession(request, env, pending.email);
}

/**
 * POST /admin/api/auth/passkey/options: passkey-only sign-in, step 1.
 * Asks the device for any XV passkey it holds (no email or key needed first).
 */
export async function passkeyDirectOptions(request, env) {
  const ip = await ipHash(request);
  if (await tooManyFailures(env, ip)) return deny(429, "Too many failed tries. Wait 15 minutes.");
  await seedOwner(env);
  const id = randomToken(24);
  const options = await generateAuthenticationOptions({ rpID: rpId(env), userVerification: "required" });
  await env.DB.prepare("INSERT INTO admin_challenges (id, email, kind, challenge, expires_at) VALUES (?, '', 'passkey_direct', ?, ?)")
    .bind(await sha256Hex(id), options.challenge, Date.now() + PENDING_MS).run();
  return new Response(JSON.stringify({ options }), {
    headers: { "content-type": "application/json", "cache-control": "no-store", "set-cookie": cookie(PENDING_COOKIE, id, PENDING_MS / 1000) },
  });
}

/** POST /admin/api/auth/passkey/direct: passkey-only sign-in, step 2. The passkey says who you are. */
export async function passkeyDirectLogin(request, env, body, verify = verifyAuthenticationResponse) {
  const ip = await ipHash(request);
  const ua = request.headers.get("user-agent");
  const pending = await takePending(request, env, "passkey_direct");
  if (!pending) return deny(401, "Sign-in timed out. Start again.");
  const fail = async (detail, msg) => {
    await noteAttempt(env, ip, false);
    await appendAudit(env, { actor: "unknown", action: "LOGIN_FAILED", ip_hash: ip, ua, detail });
    return deny(401, msg);
  };
  const pk = await env.DB.prepare("SELECT email FROM admin_passkeys WHERE id = ?").bind(String(body?.response?.id ?? "")).first();
  if (!pk) return fail("unknown passkey", "That passkey isn't registered here. Use your owner key once, then add this passkey.");
  const user = await env.DB.prepare("SELECT status FROM admin_users WHERE email = ?").bind(pk.email).first();
  if (!user || user.status !== "active") return fail("not an active admin", "This account isn't an admin here.");
  if (!(await checkAssertion(env, pk.email, body?.response, pending.challenge, verify))) return fail("passkey check failed", "The passkey check failed. Try again.");
  return startSession(request, env, pk.email);
}

async function safeVerifyRegistration(env, response, challenge, verify = verifyRegistrationResponse) {
  try {
    const v = await verify({
      response, expectedChallenge: challenge, expectedOrigin: origin(env), expectedRPID: rpId(env), requireUserVerification: true,
    });
    return v.verified ? v.registrationInfo : null;
  } catch {
    return null;
  }
}

async function savePasskey(env, email, info, deviceName) {
  const c = info.credential;
  await env.DB.prepare("INSERT INTO admin_passkeys (id, email, public_key, counter, transports, device_name, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")
    .bind(c.id, email, b64url(c.publicKey), c.counter ?? 0, JSON.stringify(c.transports ?? []), String(deviceName ?? "Passkey").slice(0, 40), Date.now()).run();
}

async function checkAssertion(env, email, response, challenge, verify = verifyAuthenticationResponse) {
  const id = String(response?.id ?? "");
  const pk = await env.DB.prepare("SELECT * FROM admin_passkeys WHERE id = ? AND email = ?").bind(id, email).first();
  if (!pk) return false;
  try {
    const v = await verify({
      response, expectedChallenge: challenge, expectedOrigin: origin(env), expectedRPID: rpId(env), requireUserVerification: true,
      credential: { id: pk.id, publicKey: fromB64url(pk.public_key), counter: pk.counter, transports: pk.transports ? JSON.parse(pk.transports) : undefined },
    });
    if (!v.verified) return false;
    await env.DB.prepare("UPDATE admin_passkeys SET counter = ?, last_used_at = ? WHERE id = ?").bind(v.authenticationInfo.newCounter, Date.now(), pk.id).run();
    return true;
  } catch {
    return false;
  }
}

// ---------- Sessions ----------

async function startSession(request, env, email) {
  const ip = await ipHash(request);
  const token = randomToken(32);
  const now = Date.now();
  await env.DB.prepare("INSERT INTO admin_sessions (id_hash, email, created_at, expires_at, last_seen_at, stepup_at, ip_hash, ua) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")
    .bind(await sha256Hex(token), email, now, now + SESSION_HOURS * 3600_000, now, now, ip, String(request.headers.get("user-agent") ?? "").slice(0, 160)).run();
  await env.DB.prepare("UPDATE admin_users SET last_login_at = ? WHERE email = ?").bind(now, email).run();
  await noteAttempt(env, ip, true);
  const user = await env.DB.prepare("SELECT role FROM admin_users WHERE email = ?").bind(email).first();
  await appendAudit(env, { actor: email, actor_role: user?.role, action: "LOGIN", ip_hash: ip, ua: request.headers.get("user-agent") });
  const headers = new Headers({ "content-type": "application/json", "cache-control": "no-store" });
  headers.append("set-cookie", cookie(SESSION_COOKIE, token, SESSION_HOURS * 3600));
  headers.append("set-cookie", cookie(PENDING_COOKIE, "", 0));
  return new Response(JSON.stringify({ ok: true }), { headers });
}

/** Returns the signed-in admin for this request, or null. Updates last-seen. */
export async function currentAdmin(request, env) {
  const token = readCookie(request, SESSION_COOKIE);
  if (!token || token.length < 20) return null;
  const idHash = await sha256Hex(token);
  const s = await env.DB.prepare("SELECT * FROM admin_sessions WHERE id_hash = ?").bind(idHash).first();
  const now = Date.now();
  if (!s || s.revoked_at || s.expires_at < now || s.last_seen_at < now - IDLE_MINUTES * 60_000) return null;
  const user = await env.DB.prepare("SELECT email, role, status FROM admin_users WHERE email = ?").bind(s.email).first();
  if (!user || user.status !== "active") return null;
  if (now - s.last_seen_at > 60_000) await env.DB.prepare("UPDATE admin_sessions SET last_seen_at = ? WHERE id_hash = ?").bind(now, idHash).run();
  return {
    email: user.email, role: user.role, sessionHash: idHash, stepupAt: s.stepup_at,
    ip_hash: await ipHash(request), ua: request.headers.get("user-agent"),
    fresh: now - s.stepup_at < STEP_UP_MAX_MS,
  };
}

export async function logout(env, admin) {
  if (admin) {
    await env.DB.prepare("UPDATE admin_sessions SET revoked_at = ? WHERE id_hash = ?").bind(Date.now(), admin.sessionHash).run();
    await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "LOGOUT", ip_hash: admin.ip_hash });
  }
  return new Response(JSON.stringify({ ok: true }), { headers: { "content-type": "application/json", "set-cookie": cookie(SESSION_COOKIE, "", 0) } });
}

// ---------- Step-up (fresh passkey check for sensitive actions) ----------

async function putChallenge(env, id, email, kind, challenge) {
  await env.DB.prepare("DELETE FROM admin_challenges WHERE id = ?").bind(id).run();
  await env.DB.prepare("INSERT INTO admin_challenges (id, email, kind, challenge, expires_at) VALUES (?, ?, ?, ?, ?)")
    .bind(id, email, kind, challenge, Date.now() + PENDING_MS).run();
}

export async function stepUpOptions(env, admin) {
  const keys = await env.DB.prepare("SELECT id, transports FROM admin_passkeys WHERE email = ?").bind(admin.email).all();
  const options = await generateAuthenticationOptions({
    rpID: rpId(env),
    allowCredentials: keys.results.map((p) => ({ id: p.id, transports: p.transports ? JSON.parse(p.transports) : undefined })),
    userVerification: "required",
  });
  await putChallenge(env, await sha256Hex(`stepup|${admin.sessionHash}`), admin.email, "stepup", options.challenge);
  return options;
}

export async function stepUp(env, admin, body, verify = verifyAuthenticationResponse) {
  const id = await sha256Hex(`stepup|${admin.sessionHash}`);
  const row = await env.DB.prepare("SELECT * FROM admin_challenges WHERE id = ?").bind(id).first();
  await env.DB.prepare("DELETE FROM admin_challenges WHERE id = ?").bind(id).run();
  if (!row || row.expires_at < Date.now()) return { ok: false, error: "The check timed out. Try again." };
  const ok = await checkAssertion(env, admin.email, body?.response, row.challenge, verify);
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: ok ? "STEP_UP" : "STEP_UP_FAILED", ip_hash: admin.ip_hash });
  if (!ok) return { ok: false, error: "The passkey check failed." };
  await env.DB.prepare("UPDATE admin_sessions SET stepup_at = ? WHERE id_hash = ?").bind(Date.now(), admin.sessionHash).run();
  return { ok: true };
}

/** Add another passkey (the router requires a fresh step-up first). */
export async function addPasskeyOptions(env, admin) {
  const keys = await env.DB.prepare("SELECT id FROM admin_passkeys WHERE email = ?").bind(admin.email).all();
  const options = await generateRegistrationOptions({
    rpName: "XV Command Center", rpID: rpId(env), userName: admin.email, userID: new TextEncoder().encode(admin.email),
    attestationType: "none", excludeCredentials: keys.results.map((k) => ({ id: k.id })),
    authenticatorSelection: { residentKey: "preferred", userVerification: "required" },
  });
  await putChallenge(env, await sha256Hex(`addkey|${admin.sessionHash}`), admin.email, "addkey", options.challenge);
  return options;
}

export async function addPasskey(env, admin, body, verify = verifyRegistrationResponse) {
  const id = await sha256Hex(`addkey|${admin.sessionHash}`);
  const row = await env.DB.prepare("SELECT * FROM admin_challenges WHERE id = ?").bind(id).first();
  await env.DB.prepare("DELETE FROM admin_challenges WHERE id = ?").bind(id).run();
  if (!row || row.expires_at < Date.now()) return { ok: false, error: "Timed out. Try again." };
  const info = await safeVerifyRegistration(env, body?.response, row.challenge, verify);
  if (!info) return { ok: false, error: "The passkey couldn't be saved." };
  await savePasskey(env, admin.email, info, body?.device_name);
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "PASSKEY_ADDED", ip_hash: admin.ip_hash, detail: String(body?.device_name ?? "").slice(0, 40) });
  return { ok: true };
}

function deny(status, error) {
  return new Response(JSON.stringify({ error }), { status, headers: { "content-type": "application/json", "cache-control": "no-store" } });
}

// ---------- Link a new device (backup when the phone-QR option isn't offered) ----------
// A signed-in admin with a fresh passkey check makes a one-time code (10 minutes). On the new
// device, step 1 (Owner key or Google) plus that code lets the device save its own passkey.

const LINK_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const LINK_MS = 10 * 60_000;

function linkCode() {
  const b = crypto.getRandomValues(new Uint8Array(10));
  const s = [...b].map((x) => LINK_ALPHABET[x % 32]).join("");
  return `${s.slice(0, 5)}-${s.slice(5)}`;
}
const normCode = (c) => String(c ?? "").toUpperCase().replace(/[^A-Z0-9]/g, "");

export async function deviceLinkCreate(env, admin) {
  const code = linkCode();
  await env.DB.prepare("DELETE FROM admin_challenges WHERE email = ? AND kind = 'devicelink'").bind(admin.email).run();
  await env.DB.prepare("INSERT INTO admin_challenges (id, email, kind, challenge, expires_at) VALUES (?, ?, 'devicelink', '-', ?)")
    .bind(await sha256Hex(`link|${normCode(code)}`), admin.email, Date.now() + LINK_MS).run();
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "DEVICE_LINK_CREATED", ip_hash: admin.ip_hash });
  return { code, expires_in: LINK_MS / 1000 };
}

/** POST /admin/api/auth/devicelink/start { code } (after step 1 on the new device) */
export async function deviceLinkStart(request, env, body) {
  const ip = await ipHash(request);
  if (await tooManyFailures(env, ip)) return deny(429, "Too many failed tries. Wait 15 minutes.");
  const pending = await takePending(request, env, "passkey_login");
  if (!pending) return deny(401, "Start again: paste the Owner key and tap Continue first.");
  const id = await sha256Hex(`link|${normCode(body?.code)}`);
  const row = await env.DB.prepare("SELECT * FROM admin_challenges WHERE id = ? AND kind = 'devicelink'").bind(id).first();
  if (!row || row.expires_at < Date.now() || row.email !== pending.email) {
    await noteAttempt(env, ip, false);
    await appendAudit(env, { actor: pending.email, action: "LOGIN_FAILED", ip_hash: ip, detail: "bad device link code" });
    return deny(401, "That code is wrong or expired. Make a new one on your phone.");
  }
  await env.DB.prepare("DELETE FROM admin_challenges WHERE id = ?").bind(id).run();
  const keys = await env.DB.prepare("SELECT id FROM admin_passkeys WHERE email = ?").bind(pending.email).all();
  const options = await generateRegistrationOptions({
    rpName: "XV Command Center", rpID: rpId(env), userName: pending.email, userID: new TextEncoder().encode(pending.email),
    attestationType: "none", excludeCredentials: keys.results.map((k) => ({ id: k.id })),
    authenticatorSelection: { residentKey: "preferred", userVerification: "required" },
  });
  const pid = randomToken(24);
  await env.DB.prepare("INSERT INTO admin_challenges (id, email, kind, challenge, expires_at) VALUES (?, ?, 'linkreg', ?, ?)")
    .bind(await sha256Hex(pid), pending.email, options.challenge, Date.now() + PENDING_MS).run();
  return new Response(JSON.stringify({ options }), {
    headers: { "content-type": "application/json", "cache-control": "no-store", "set-cookie": cookie(PENDING_COOKIE, pid, PENDING_MS / 1000) },
  });
}

/** POST /admin/api/auth/devicelink/finish { response, device_name } */
export async function deviceLinkFinish(request, env, body, verify = verifyRegistrationResponse) {
  const ip = await ipHash(request);
  const pending = await takePending(request, env, "linkreg");
  if (!pending) return deny(401, "That took too long. Start again.");
  const info = await safeVerifyRegistration(env, body?.response, pending.challenge, verify);
  if (!info) return deny(400, "The passkey couldn't be saved on this device.");
  await savePasskey(env, pending.email, info, body?.device_name);
  await appendAudit(env, { actor: pending.email, action: "PASSKEY_ADDED", ip_hash: ip, detail: "new device linked with a code" });
  return startSession(request, env, pending.email);
}
