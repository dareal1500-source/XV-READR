// XV Cinematiq API: a Cloudflare Worker between the Android app and the Make render pipeline.
// The app never holds provider keys or the Make webhook. It gets a random device token,
// and this Worker enforces launch gating, tier quotas, stock-only voices/avatars and a daily cap.
import privacyHtml from "./privacy.html";
import annexHtml from "./annex.html";
import advertiseHtml from "./advertise.html";
import partnersHtml from "./partners.html";
import { ICON_192, ICON_512 } from "./adminicons.js";
import { publicSignup } from "./adpartners.js";
import { AD_PACKAGES, openPackages, validateAd, checkoutUrl, paymentMatches, pickAd, publicAd, statsView } from "./ads.js";
import {
  TIERS, STOCK_VOICES, STOCK_AVATARS, isLaunched, utcDay, validateRender, mapStatus, isFinal, isTier,
} from "./logic.js";
import * as lilxv from "./claude.js";
import * as admin from "./admin.js";
import adminHtml from "./admin.html";
import * as adminApi from "./adminapi.js";
import * as entApi from "./ent/api.js";
import enterpriseHtml from "./enterprise.html";
import { getFlag, publicWaitlist } from "./ops.js";
import { retentionSweep, VaultError } from "./vault.js";
import { directRenderReady, directRender, heygenStatus, ProviderError, explain } from "./providers.js";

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

async function readJson(request, maxChars = 20000) {
  if (!(request.headers.get("content-type") ?? "").includes("application/json")) return null;
  const text = await request.text();
  if (text.length > maxChars) return null;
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
  if (!owner && !(await getFlag(env, "public_launch", false))) {
    return err(`XV Cinematiq is in Private Stealth Mode until ${env.LAUNCH_DATE}. Renders open at launch.`, 403);
  }
  const body = await readJson(request);
  return startRender(env, device, owner, body);
}

/** Validates, checks quotas and starts a render: direct (ElevenLabs + HeyGen) when both keys are set, else Make. */
async function startRender(env, device, owner, body) {
  const v = validateRender(body, { tier: device.tier, isOwner: owner, stockAvatars: await admin.stockAvatars(env) });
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
  const direct = directRenderReady(env);
  await env.DB.prepare(
    "INSERT INTO jobs (id, device_id, title, status, created_at, checked_at, day, is_owner, provider) VALUES (?, ?, ?, 'submitting', ?, ?, ?, ?, ?)",
  ).bind(id, device.id, v.job.title, now, now, day, owner ? 1 : 0, direct ? "heygen" : "make").run();

  if (direct) {
    try {
      const videoId = await directRender(env, fetch, v.job);
      await env.DB.prepare("UPDATE jobs SET record_id = ?, status = 'queued' WHERE id = ?").bind(videoId, id).run();
    } catch (e) {
      const why = e instanceof ProviderError ? explain(e.provider, e.status, e.message) : "Could not start the render.";
      const shown = owner ? why : "Could not start the render. Try again later.";
      await env.DB.prepare("UPDATE jobs SET status = 'failed', error = ? WHERE id = ?").bind(shown, id).run();
      return err(shown, 502);
    }
    const row = await env.DB.prepare("SELECT * FROM jobs WHERE id = ?").bind(id).first();
    return json(jobView(row), 202);
  }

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
  if (row.record_id && !isFinal(row.status) && stale && row.provider === "heygen") {
    try {
      const out = await heygenStatus(env, fetch, row.record_id);
      await env.DB.prepare("UPDATE jobs SET status = ?, video_url = ?, checked_at = ?, error = ? WHERE id = ?")
        .bind(out.status, out.url, Date.now(), out.status === "failed" ? "The render failed. Edit the script and try again." : null, row.id).run();
    } catch {
      await env.DB.prepare("UPDATE jobs SET checked_at = ? WHERE id = ?").bind(Date.now(), row.id).run();
    }
  } else if (row.record_id && !isFinal(row.status) && stale) {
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
  return setTierCore(env, await readJson(request));
}

async function setTierCore(env, body) {
  if (!body || !/^dev_[a-f0-9]{24}$/.test(body.device_id ?? "") || !isTier(body.tier)) return err("Send device_id and tier.", 400);
  const r = await env.DB.prepare("UPDATE devices SET tier = ? WHERE id = ?").bind(body.tier, body.device_id).run();
  if (!r.meta?.changes) return err("Device not found.", 404);
  return json({ device_id: body.device_id, tier: body.tier });
}

// ---- Sponsored ads ----
async function createAd(request, env) {
  const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
  const ipHash = await sha256Hex(`ad|${ip}|${utcDay()}`);
  const recent = await env.DB.prepare("SELECT COUNT(*) AS n FROM ads WHERE ip_hash = ?").bind(ipHash).first();
  if ((recent?.n ?? 0) >= 5) return err("Too many ad orders from this network today. Try tomorrow.", 429);
  const v = validateAd(await readJson(request));
  if (!v.ok) return err(v.error, 400);
  const id = `ad_${randomHex(12)}`;
  const viewKey = randomHex(16);
  const pkg = AD_PACKAGES[v.ad.package];
  await env.DB.prepare(
    "INSERT INTO ads (id, advertiser, email, headline, body, url, package, impressions_bought, status, view_key_hash, ip_hash, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'pending_payment', ?, ?, ?)",
  ).bind(id, v.ad.advertiser, v.ad.email, v.ad.headline, v.ad.body, v.ad.url, v.ad.package, pkg.impressions, await sha256Hex(viewKey), ipHash, Date.now()).run();
  return json({ ad_id: id, view_key: viewKey, checkout_url: checkoutUrl(v.ad.package, id, v.ad.email), stats_url: `/advertise?ad=${id}&k=${viewKey}` }, 201);
}

async function adPaid(request, env) {
  if (!isOwner(request, env)) return err("Owner only.", 403);
  const b = await readJson(request);
  if (!b || !/^ad_[a-f0-9]{24}$/.test(b.ad_id ?? "")) return err("Send ad_id.", 400);
  const ad = await env.DB.prepare("SELECT * FROM ads WHERE id = ?").bind(b.ad_id).first();
  if (!ad) return err("Ad not found.", 404);
  if (ad.status !== "pending_payment") return json({ ad_id: ad.id, status: ad.status, note: "already processed" });
  const status = paymentMatches(ad.package, b.payment_link, b.amount_total) ? "pending_review" : "payment_mismatch";
  await env.DB.prepare("UPDATE ads SET status = ?, paid_at = ? WHERE id = ?").bind(status, Date.now(), ad.id).run();
  return json({ ad_id: ad.id, status });
}

async function listAdsAdmin(request, env, url) {
  if (!isOwner(request, env)) return err("Owner only.", 403);
  return listAdsCore(env, url);
}

async function listAdsCore(env, url) {
  const status = url.searchParams.get("status");
  const q = status
    ? env.DB.prepare("SELECT * FROM ads WHERE status = ? ORDER BY created_at DESC LIMIT 100").bind(status)
    : env.DB.prepare("SELECT * FROM ads WHERE status != 'pending_payment' ORDER BY created_at DESC LIMIT 100");
  const { results } = await q.all();
  return json({ ads: results.map((a) => ({ ...statsView(a), email: a.email, body: a.body, url: a.url })) });
}

async function reviewAd(request, env) {
  if (!isOwner(request, env)) return err("Owner only.", 403);
  return reviewAdCore(env, await readJson(request));
}

async function reviewAdCore(env, b) {
  if (!b || !/^ad_[a-f0-9]{24}$/.test(b.ad_id ?? "") || typeof b.approve !== "boolean") return err("Send ad_id and approve.", 400);
  const note = String(b.note ?? "").slice(0, 200);
  const r = await env.DB.prepare("UPDATE ads SET status = ?, review_note = ? WHERE id = ? AND status IN ('pending_review', 'active', 'paused')")
    .bind(b.approve ? "active" : "rejected", note || null, b.ad_id).run();
  if (!r.meta?.changes) return err("Ad not found or not paid yet.", 404);
  return json({ ad_id: b.ad_id, status: b.approve ? "active" : "rejected" });
}

async function nextAd(env, device) {
  if (device.tier !== "LITE_FREE") return json({ ad: null });
  const { results } = await env.DB.prepare("SELECT * FROM ads WHERE status = 'active' AND impressions_served < impressions_bought LIMIT 50").all();
  const a = pickAd(results, crypto.getRandomValues(new Uint32Array(1))[0] / 2 ** 32);
  if (!a) return json({ ad: null });
  await env.DB.prepare("UPDATE ads SET impressions_served = impressions_served + 1, status = CASE WHEN impressions_served + 1 >= impressions_bought THEN 'completed' ELSE status END WHERE id = ?").bind(a.id).run();
  return json({ ad: publicAd(a) });
}

async function clickAd(env, adId) {
  const a = await env.DB.prepare("SELECT id, url FROM ads WHERE id = ?").bind(adId).first();
  if (!a) return err("Not found.", 404);
  await env.DB.prepare("UPDATE ads SET clicks = clicks + 1 WHERE id = ?").bind(adId).run();
  return json({ url: a.url });
}

async function adStats(request, env, adId) {
  const k = request.headers.get("x-ad-key") ?? "";
  const a = await env.DB.prepare("SELECT * FROM ads WHERE id = ?").bind(adId).first();
  if (!a || !/^[a-f0-9]{32}$/.test(k) || !safeEqual(await sha256Hex(k), a.view_key_hash)) return err("Not found.", 404);
  return json(statsView(a));
}

const ADMIN_HEADERS = {
  "content-type": "text/html; charset=utf-8",
  "cache-control": "no-store",
  "x-frame-options": "DENY",
  "referrer-policy": "no-referrer",
  "content-security-policy": "default-src 'self'; script-src 'self' 'unsafe-inline' https://accounts.google.com/gsi/client; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com https://accounts.google.com/gsi/style; font-src https://fonts.gstatic.com; img-src 'self' https: data:; media-src https:; connect-src 'self' https://accounts.google.com/gsi/; frame-src https://accounts.google.com/gsi/; frame-ancestors 'none'; base-uri 'none'; form-action 'none'",
  "cross-origin-opener-policy": "same-origin-allow-popups",
  "permissions-policy": "camera=(), microphone=(), geolocation=(), publickey-credentials-get=(self), publickey-credentials-create=(self)",
};

const WAITLIST_ORIGINS = ["https://xvdrippstation15.myshopify.com", "https://xvdrippstation.com", "https://www.xvdrippstation.com"];

/** Public sign-up for ad partners and investors (the /partners page posts here). */
async function partnerSignupRoute(request, env, method) {
  const o = request.headers.get("origin") ?? "";
  const self = new URL(request.url).origin;
  const allowed = [self, ...WAITLIST_ORIGINS, ...String(env.WAITLIST_ORIGINS ?? "").split(",").map((x) => x.trim()).filter(Boolean)];
  const cors = o && allowed.includes(o) && o !== self ? { "access-control-allow-origin": o, vary: "origin" } : {};
  if (method === "OPTIONS") {
    return new Response(null, { status: 204, headers: { ...cors, "access-control-allow-methods": "POST", "access-control-allow-headers": "content-type", "access-control-max-age": "86400" } });
  }
  if (method !== "POST") return err("Not found.", 404);
  if (o && !allowed.includes(o)) return err("Not allowed from this site.", 403);
  try {
    const out = await publicSignup(request, env, await readJson(request, 4000));
    return new Response(JSON.stringify(out), { status: 201, headers: { ...JSON_HEADERS, ...cors } });
  } catch (e) {
    const status = e instanceof VaultError ? e.status : 500;
    return new Response(JSON.stringify({ error: e instanceof VaultError ? e.message : "Try again." }), { status, headers: { ...JSON_HEADERS, ...cors } });
  }
}

/** Public VIP waitlist sign-up (the Shopify waitlist page posts here). */
async function waitlistRoute(request, env, method) {
  const o = request.headers.get("origin") ?? "";
  const allowed = [...WAITLIST_ORIGINS, ...String(env.WAITLIST_ORIGINS ?? "").split(",").map((x) => x.trim()).filter(Boolean)];
  const cors = allowed.includes(o) ? { "access-control-allow-origin": o, vary: "origin" } : {};
  if (method === "OPTIONS") {
    return new Response(null, { status: 204, headers: { ...cors, "access-control-allow-methods": "POST", "access-control-allow-headers": "content-type", "access-control-max-age": "86400" } });
  }
  if (method !== "POST") return err("Not found.", 404);
  if (o && !cors["access-control-allow-origin"]) return err("Not allowed from this site.", 403);
  try {
    const out = await publicWaitlist(request, env, await readJson(request, 2000));
    return new Response(JSON.stringify(out), { status: 201, headers: { ...JSON_HEADERS, ...cors } });
  } catch (e) {
    const status = e instanceof VaultError ? e.status : 500;
    return new Response(JSON.stringify({ error: e instanceof VaultError ? e.message : "Try again." }), { status, headers: { ...JSON_HEADERS, ...cors } });
  }
}

function landing(env) {
  return `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>XV Cinematiq</title>
<style>body{font-family:system-ui;background:#060A14;color:#eef;padding:24px;max-width:720px;margin:auto}h1{color:#F5D061}a{color:#F5D061}</style></head>
<body><h1>XV Cinematiq</h1><p>AI video studio by XV Industries LLC, powered by the XV DYNO Master Engine.</p>
<p>Launches ${env.LAUNCH_DATE}.</p><p><a href="/advertise">Advertise in XV Cinematiq</a> · <a href="/privacy">Privacy Policy</a></p></body></html>`;
}

admin.hooks.startRender = startRender;
admin.hooks.getRender = getRender;
admin.hooks.setTier = setTierCore;
admin.hooks.listAds = listAdsCore;
admin.hooks.reviewAd = reviewAdCore;

export default {
  async scheduled(event, env, ctx) {
    if (env.VAULT) ctx.waitUntil(retentionSweep(env).catch((e) => console.error("retention sweep", e?.message)));
  },

  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const { pathname } = url;
    const method = request.method;

    if (method === "GET" && pathname === "/") return new Response(landing(env), { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/privacy") return new Response(privacyHtml, { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/annex") return new Response(annexHtml, { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/v1/health") {
      return json({ ok: true, launch_date: env.LAUNCH_DATE, launched: !!(await getFlag(env, "public_launch", false)) });
    }
    if (method === "GET" && pathname === "/v1/catalog") {
      const avatars = (await admin.stockAvatars(env)).map(({ id, name }) => ({ id, name }));
      return json({ voices: STOCK_VOICES, avatars, tiers: TIERS });
    }
    if (method === "POST" && pathname === "/v1/devices") return registerDevice(request, env);
    if (method === "POST" && pathname === "/v1/admin/tier") return setTier(request, env);
    if (method === "GET" && pathname === "/v1/music") return admin.publicPlaylist(env);
    if (method === "POST" && pathname === "/v1/music/play") {
      const device = await authDevice(request, env);
      if (!device) return err("Sign in again (device token missing or invalid).", 401);
      return admin.recordPlay(env, device, await readJson(request, 500));
    }
    if (method === "GET" && (pathname === "/admin" || pathname === "/admin/")) {
      return new Response(adminHtml, { headers: ADMIN_HEADERS });
    }
    if (method === "GET" && pathname === "/admin/manifest.webmanifest") {
      return new Response(JSON.stringify({ name: "XV Command Center", short_name: "XV Admin", id: "/admin", start_url: "/admin", scope: "/admin",
        display: "standalone", background_color: "#070b18", theme_color: "#070b18",
        icons: [{ src: "/admin/icon-192.png", sizes: "192x192", type: "image/png", purpose: "any" }, { src: "/admin/icon-512.png", sizes: "512x512", type: "image/png", purpose: "any" }] }),
        { headers: { "content-type": "application/manifest+json", "cache-control": "public, max-age=3600" } });
    }
    const iconM = pathname.match(/^\/admin\/icon-(192|512)\.png$/);
    if (method === "GET" && iconM) {
      const bin = Uint8Array.from(atob(iconM[1] === "192" ? ICON_192 : ICON_512), (c) => c.charCodeAt(0));
      return new Response(bin, { headers: { "content-type": "image/png", "cache-control": "public, max-age=86400" } });
    }
    if (pathname.startsWith("/admin/api/")) return adminApi.handle(request, env, ctx, url);
    if (pathname.startsWith("/enterprise/api/")) return entApi.handle(request, env, ctx, url);
    if (method === "GET" && (pathname === "/enterprise" || pathname === "/enterprise/" || pathname === "/enterprise/join")) {
      return new Response(enterpriseHtml, { headers: { ...ADMIN_HEADERS, "permissions-policy": "camera=(), geolocation=(), microphone=(self), publickey-credentials-get=(self), publickey-credentials-create=(self)" } });
    }
    if (method === "GET" && pathname === "/v1/launch-state") {
      return json({ public_launch: !!(await getFlag(env, "public_launch", false)), launch_date: env.LAUNCH_DATE });
    }
    if (pathname === "/v1/waitlist") return waitlistRoute(request, env, method);

    if (method === "GET" && (pathname === "/advertise" || pathname === "/advertise/thanks")) return new Response(advertiseHtml, { headers: HTML_HEADERS });
    if (method === "GET" && pathname === "/partners") return new Response(partnersHtml, { headers: { ...HTML_HEADERS, "content-security-policy": "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; form-action 'self'; base-uri 'none'; frame-ancestors 'none'" } });
    if (pathname === "/v1/partners/signup") return partnerSignupRoute(request, env, method);
    if (method === "GET" && pathname === "/v1/ads/packages") return json({ packages: openPackages() });
    if (method === "POST" && pathname === "/v1/ads") return createAd(request, env);
    if (method === "POST" && pathname === "/v1/admin/ads/paid") return adPaid(request, env);
    if (method === "POST" && pathname === "/v1/admin/ads/review") return reviewAd(request, env);
    if (method === "GET" && pathname === "/v1/admin/ads") return listAdsAdmin(request, env, url);
    const statsM = pathname.match(/^\/v1\/ads\/(ad_[a-f0-9]{24})\/stats$/);
    if (method === "GET" && statsM) return adStats(request, env, statsM[1]);
    if (pathname === "/v1/ads/next" || /^\/v1\/ads\/ad_[a-f0-9]{24}\/click$/.test(pathname)) {
      const device = await authDevice(request, env);
      if (!device) return err("Sign in again (device token missing or invalid).", 401);
      if (method === "GET" && pathname === "/v1/ads/next") return nextAd(env, device);
      if (method === "POST") return clickAd(env, pathname.split("/")[3]);
    }

    if (method === "GET" && pathname === "/v1/me") {
      const device = await authDevice(request, env);
      if (!device) return err("Sign in again (device token missing or invalid).", 401);
      return json({ device_id: device.id, tier: device.tier, limits: TIERS[device.tier] ?? TIERS.LITE_FREE });
    }

    // ---- Lil XV (Claude) ----
    if (method === "GET" && pathname === "/v1/admin/ai") {
      if (!isOwner(request, env)) return err("Owner only.", 403);
      return lilxv.adminAi(env, url);
    }
    if (method === "GET" && pathname === "/v1/admin/launch") {
      if (!isOwner(request, env)) return err("Owner only.", 403);
      return lilxv.adminLaunch(env, utcDay());
    }
    if (method === "POST" && pathname === "/v1/admin/ai/check") {
      if (!isOwner(request, env)) return err("Owner only.", 403);
      return lilxv.adminCheck(env);
    }
    const skillM = pathname.match(/^\/v1\/ai\/([a-z]{3,20})$/);
    if (pathname === "/v1/chat" || pathname.startsWith("/v1/chat/") || pathname === "/v1/memory" || skillM) {
      if ((pathname === "/v1/chat" || skillM || pathname === "/v1/chat/summarize") && (await getFlag(env, "ai_kill", false))) {
        return err("Lil XV is paused for maintenance. Try again soon.", 503);
      }
      const device = await authDevice(request, env);
      if (!device) return err("Sign in again (device token missing or invalid).", 401);
      const owner = isOwner(request, env);
      const day = utcDay();
      if (method === "GET" && pathname === "/v1/memory") return lilxv.memory(request, env, { device, method });
      if (method !== "POST" && method !== "PUT") return err("Not found.", 404);
      const body = await readJson(request, 300000);
      if (!body) return err("Send JSON (max 300 KB).", 400);
      if (method === "PUT" && pathname === "/v1/memory") return lilxv.memory(request, env, { device, body, method });
      if (pathname === "/v1/chat") return lilxv.chat(request, env, ctx, { device, owner, body, day });
      if (pathname === "/v1/chat/summarize") return lilxv.summarize(request, env, { device, owner, body, day });
      if (pathname === "/v1/chat/report") return lilxv.report(request, env, { device, body });
      if (skillM && method === "POST") return lilxv.skill(request, env, { device, owner, body, day, name: skillM[1] });
      return err("Not found.", 404);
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
