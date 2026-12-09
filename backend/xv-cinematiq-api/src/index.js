// XV Cinematiq API: a Cloudflare Worker between the Android app and the Make render pipeline.
// The app never holds provider keys or the Make webhook. It gets a random device token,
// and this Worker enforces launch gating, tier quotas, stock-only voices/avatars and a daily cap.
import privacyHtml from "./privacy.html";
import annexHtml from "./annex.html";
import {
  TIERS, STOCK_VOICES, STOCK_AVATARS, isLaunched, utcDay, validateRender, mapStatus, isFinal, isTier,
} from "./logic.js";

const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const HTML_HEADERS = { "content-type": "text/html; charset=utf-8" };
const STATUS_REFRESH_SECONDS = 60;

const json = (data, status = 200) => new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });
const err = (message, status) => json({ error: message }, status);

async function sha256Hex(text) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function randomHex(bytes) {
  const a = crypto.getRandomValues(new Uint8Array(bytes));
  return [...a].map((b) => b.toString(16).padStart(2, "0")).join("");
}

function safeEqual(a, b) {
  if (!a || !b) return false;
  const x = new TextEncoder().encode(a);
  const y = new TextEncoder().encode(b);
  if (x.byteLength !== y.byteLength) return false;
  return crypto.subtle.timingSafeEqual(x, y);
}

function isOwner(request, env) {
  return safeEqual(request.headers.get("x-owner-key") ?? "", env.OWNER_KEY ?? "");
}

async function authDevice(request, env) {
  const auth = request.headers.get("authorization") ?? "";
  const m = auth.match(/^Bearer ([a-f0-9]{64})$/);
  if (!m) return null;
  const hash = await sha256Hex(m[1]);
  return env.DB.prepare("SELECT id, tier FROM devices WHERE token_hash = ?").bind(hash).first();
}

async function callGateway(env, payload) {
  const res = await fetch(env.MAKE_GATEWAY_URL, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ ...payload, key: env.MAKE_GATEWAY_KEY }),
    redirect: "manual",
  });
  if (!res.ok) throw new Error(`gateway HTTP ${res.status}`);
  return res.json();
}

async function readJson(request) {
  if (!(request.headers.get("content-type") ?? "").includes("application/json")) return null;
  const text = await request.text();
  if (text.length > 20000) return null;
  try { return JSON.parse(text); } catch { return null; }
}

function jobView(row) {
  return {
    job_id: row.id,
    title: row.title,
    status: row.status,
    video_url: row.video_url || null,
    error: row.error || null,
    created_at: row.created_at,
  };
}

async function registerDevice(request, env) {
  const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
  const ipHash = await sha256Hex(`${ip}|${utcDay()}`);
  const recent = await env.DB.prepare("SELECT COUNT(*) AS n FROM devices WHERE ip_hash = ?").bind(ipHash).first();
  if ((recent?.n ?? 0) >= 5) return err("Too many new devices from this network today.", 429);
  const id = `dev_${randomHex(12)}`;
  const token = randomHex(32);
  await env.DB.prepare("INSERT INTO devices (id, token_hash, tier, created_at, ip_hash) VALUES (?, ?, 'LITE_FREE', ?, ?)")
    .bind(id, await sha256Hex(token), Date.now(), ipHash).run();
  return json({ device_id: id, token, tier: "LITE_FREE" }, 201);
}

async function createRender(request, env, device) {
  const owner = isOwner(request, env);
  if (!owner && !isLaunched(env.LAUNCH_DATE)) {
    return err(`XV Cinematiq is in Private Stealth Mode until ${env.LAUNCH_DATE}. Renders open at launch.`, 403);
  }
  const body = await readJson(request);
  const v = validateRender(body, { tier: device.tier, isOwner: owner });
  if (!v.ok) return err(v.error, 400);

  const day = utcDay();
  if (!owner) {
    const mine = await env.DB.prepare("SELECT COUNT(*) AS n FROM jobs WHERE device_id = ? AND day = ? AND is_owner = 0")
      .bind(device.id, day).first();
    const limit = (TIERS[device.tier] ?? TIERS.LITE_FREE).rendersPerDay;
    if ((mine?.n ?? 0) >= limit) return err(`Daily render limit reached for your tier (${limit} per day).`, 429);
    const all = await env.DB.prepare("SELECT COUNT(*) AS n FROM jobs WHERE day = ? AND is_owner = 0").bind(day).first();
    if ((all?.n ?? 0) >= Number(env.DAILY_GLOBAL_CAP ?? 20)) return err("Render capacity is full for today. Try again tomorrow.", 503);
  }

  const id = `job_${randomHex(12)}`;
  const now = Date.now();
  await env.DB.prepare(
    "INSERT INTO jobs (id, device_id, title, status, created_at, checked_at, day, is_owner) VALUES (?, ?, ?, 'submitting', ?, ?, ?, ?)",
  ).bind(id, device.id, v.job.title, now, now, day, owner ? 1 : 0).run();

  try {
    const out = await callGateway(env, { action: "create", job_id: id, ...v.job });
    if (!/^rec[A-Za-z0-9]{14}$/.test(out?.record_id ?? "")) throw new Error("no record id");
    await env.DB.prepare("UPDATE jobs SET record_id = ?, status = 'queued' WHERE id = ?").bind(out.record_id, id).run();
  } catch (e) {
    await env.DB.prepare("UPDATE jobs SET status = 'failed', error = ? WHERE id = ?").bind("Could not queue the render. Try again.", id).run();
    return err("Could not queue the render. Try again.", 502);
  }
  const row = await env.DB.prepare("SELECT * FROM jobs WHERE id = ?").bind(id).first();
  return json(jobView(row), 202);
}

async function getRender(env, device, jobId) {
  const row = await env.DB.prepare("SELECT * FROM jobs WHERE id = ? AND device_id = ?").bind(jobId, device.id).first();
  if (!row) return err("Not found.", 404);
  const stale = Date.now() - row.checked_at > STATUS_REFRESH_SECONDS * 1000;
  if (row.record_id && !isFinal(row.status) && stale) {
    try {
      const out = await callGateway(env, { action: "status", record_id: row.record_id });
      const status = mapStatus(out?.status);
      const url = typeof out?.video_url === "string" && out.video_url.startsWith("https://") ? out.video_url : null;
      const finalStatus = status === "ready" && !url ? "rendering" : status;
      await env.DB.prepare("UPDATE jobs SET status = ?, video_url = ?, checked_at = ?, error = ? WHERE id = ?")
        .bind(finalStatus, url, Date.now(), finalStatus === "failed" ? "The render failed. Edit the script and try again." : null, row.id).run();
    } catch {
      await env.DB.prepare("UPDATE jobs SET checked_at = ? WHERE id = ?").bind(Date.now(), row.id).run();
    }
  }
  const fresh = await env.DB.prepare("SELECT * FROM jobs WHERE id = ?").bind(row.id).first();
  return json(jobView(fresh));
}

async function listRenders(env, device) {
  const { results } = await env.DB.prepare("SELECT * FROM jobs WHERE device_id = ? ORDER BY created_at DESC LIMIT 20")
    .bind(device.id).all();
  return json({ renders: results.map(jobView) });
}

async function setTier(request, env) {
  if (!isOwner(request, env)) return err("Owner only.", 403);
  const body = await readJson(request);
  if (!body || !/^dev_[a-f0-9]{24}$/.test(body.device_id ?? "") || !isTier(body.tier)) return err("Send device_id and tier.", 400);
  const r = await env.DB.prepare("UPDATE devices SET tier = ? WHERE id = ?").bind(body.tier, body.device_id).run();
  if (!r.meta?.changes) return err("Device not found.", 404);
  return json({ device_id: body.device_id, tier: body.tier });
}

function landing(env) {
  return `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>XV Cinematiq</title>
<style>body{font-family:system-ui;background:#060A14;color:#eef;padding:24px;max-width:720px;margin:auto}h1{color:#F5D061}a{color:#F5D061}</style></head>
<body><h1>XV Cinematiq</h1><p>AI video studio by XV Industries LLC, powered by the XV DYNO Master Engine.</p>
<p>Launches ${env.LAUNCH_DATE}.</p><p><a href="/privacy">Privacy Policy</a></p></body></html>`;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const { pathname } = url;
    const method = request.method;

    if (method === "GET" && pathname === "/") return new Response(landing(env), { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/privacy") return new Response(privacyHtml, { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/annex") return new Response(annexHtml, { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/v1/health") {
      return json({ ok: true, launch_date: env.LAUNCH_DATE, launched: isLaunched(env.LAUNCH_DATE) });
    }
    if (method === "GET" && pathname === "/v1/catalog") {
      return json({ voices: STOCK_VOICES, avatars: STOCK_AVATARS, tiers: TIERS });
    }
    if (method === "POST" && pathname === "/v1/devices") return registerDevice(request, env);
    if (method === "POST" && pathname === "/v1/admin/tier") return setTier(request, env);

    if (method === "GET" && pathname === "/v1/me") {
      const device = await authDevice(request, env);
      if (!device) return err("Sign in again (device token missing or invalid).", 401);
      return json({ device_id: device.id, tier: device.tier, limits: TIERS[device.tier] ?? TIERS.LITE_FREE });
    }

    if (pathname === "/v1/renders" || pathname.startsWith("/v1/renders/")) {
      const device = await authDevice(request, env);
      if (!device) return err("Sign in again (device token missing or invalid).", 401);
      if (method === "POST" && pathname === "/v1/renders") return createRender(request, env, device);
      if (method === "GET" && pathname === "/v1/renders") return listRenders(env, device);
      const m = pathname.match(/^\/v1\/renders\/(job_[a-f0-9]{24})$/);
      if (method === "GET" && m) return getRender(env, device, m[1]);
    }
    return err("Not found.", 404);
  },
};
