// Lil XV request handlers: the only place in XV Cinematiq that talks to Claude.
// The Anthropic key is a Worker secret (ANTHROPIC_API_KEY); the app never sees it.
import Anthropic from "@anthropic-ai/sdk";
import {
  aiConfig, buildChatRequest, buildSkillRequest, buildSummaryRequest, friendlyError, REFUSAL_TEXT,
  usageRow, validateReport, validateMemory,
} from "./lilxv.js";

const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const json = (data, status = 200) => new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });

export function client(env) {
  // This SDK release sends `apiKey` as an Authorization Bearer token; the Messages API
  // expects a Console key in `x-api-key`, so send it there explicitly.
  return new Anthropic({ apiKey: null, authToken: null, defaultHeaders: { "x-api-key": String(env.ANTHROPIC_API_KEY ?? "").trim() }, maxRetries: 2 });
}

export function keyMissing(env) {
  const k = String(env.ANTHROPIC_API_KEY ?? "");
  return !k || /^(YOUR_|MY_|PLACEHOLDER|DEFAULT_VALUE)/i.test(k);
}

async function used(env, deviceId, day, kindPrefix) {
  const r = await env.DB.prepare("SELECT COUNT(*) AS n FROM ai_usage WHERE device_id = ? AND day = ? AND kind LIKE ?")
    .bind(deviceId, day, `${kindPrefix}%`).first();
  return r?.n ?? 0;
}

/** Daily caps per device and for the whole app, so a free tier can never run away with the bill. */
async function checkQuota(env, device, owner, cfg, kind, day) {
  if (owner) return { ok: true, remaining: null };
  const limit = kind === "chat" ? cfg.chatsPerDay : cfg.skillsPerDay;
  const mine = await used(env, device.id, day, kind === "chat" ? "chat" : "skill:");
  if (mine >= limit) return { ok: false, status: 429, error: `You've used today's Lil XV ${kind === "chat" ? "messages" : "tools"} for your tier (${limit} a day). They reset at midnight UTC.` };
  const all = await env.DB.prepare("SELECT COUNT(*) AS n FROM ai_usage WHERE day = ? AND is_owner = 0").bind(day).first();
  if ((all?.n ?? 0) >= Number(env.AI_DAILY_GLOBAL_CAP ?? 5000)) return { ok: false, status: 503, error: "Lil XV is at capacity for today. Try again tomorrow." };
  return { ok: true, remaining: limit - mine - 1 };
}

async function recordUsage(env, { device, owner, day, kind, model, usage }) {
  const u = usageRow(usage);
  await env.DB.prepare(
    "INSERT INTO ai_usage (device_id, day, kind, model, input_tokens, output_tokens, cache_read_tokens, cache_write_tokens, is_owner, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
  ).bind(device.id, day, kind, model, u.input, u.output, u.cacheRead, u.cacheWrite, owner ? 1 : 0, Date.now()).run();
}

export function apiStatus(e) {
  return e instanceof Anthropic.APIError ? (e.status ?? 500) : 500;
}

/** POST /v1/chat: streams Lil XV's reply as server-sent events: text pieces, then one done event. */
export async function chat(request, env, ctx, { device, owner, body, day }) {
  if (keyMissing(env)) return json({ error: friendlyError(401, owner, "ANTHROPIC_API_KEY is not set as a Worker secret") }, 503);
  const cfg = aiConfig(device.tier, owner, body?.model);
  const built = buildChatRequest(body, cfg);
  if (!built.ok) return json({ error: built.error }, 400);
  const quota = await checkQuota(env, device, owner, cfg, "chat", day);
  if (!quota.ok) return json({ error: quota.error }, quota.status);

  const { readable, writable } = new TransformStream();
  const writer = writable.getWriter();
  const enc = new TextEncoder();
  const send = (obj) => writer.write(enc.encode(`data: ${JSON.stringify(obj)}\n\n`));

  const pump = async () => {
    try {
      const stream = client(env).beta.messages.stream(built.params);
      for await (const ev of stream) {
        if (ev.type === "content_block_delta" && ev.delta?.type === "text_delta") await send({ type: "text", text: ev.delta.text });
      }
      const final = await stream.finalMessage();
      await recordUsage(env, { device, owner, day, kind: "chat", model: final.model ?? cfg.model, usage: final.usage });
      if (final.stop_reason === "refusal") await send({ type: "text", text: REFUSAL_TEXT });
      await send({ type: "done", stop_reason: final.stop_reason, model: final.model ?? cfg.model, remaining_today: quota.remaining });
    } catch (e) {
      await send({ type: "error", message: friendlyError(apiStatus(e), owner, e?.message) });
    } finally {
      await writer.close();
    }
  };
  ctx.waitUntil(pump());
  return new Response(readable, {
    headers: { "content-type": "text/event-stream; charset=utf-8", "cache-control": "no-store", "x-lilxv-model": cfg.model },
  });
}

/** POST /v1/ai/{skill}: one studio tool (script, hooks, captions, clips, monetize) returning JSON. */
export async function skill(request, env, { device, owner, body, day, name }) {
  if (keyMissing(env)) return json({ error: friendlyError(401, owner, "ANTHROPIC_API_KEY is not set as a Worker secret") }, 503);
  const cfg = aiConfig(device.tier, owner, body?.model);
  const built = buildSkillRequest(name, body, cfg, { tier: device.tier, isOwner: owner });
  if (!built.ok) return json({ error: built.error }, built.status);
  const quota = await checkQuota(env, device, owner, cfg, "skill", day);
  if (!quota.ok) return json({ error: quota.error }, quota.status);
  try {
    const msg = await client(env).beta.messages.stream(built.params).finalMessage();
    await recordUsage(env, { device, owner, day, kind: `skill:${name}`, model: msg.model ?? cfg.model, usage: msg.usage });
    if (msg.stop_reason === "refusal") return json({ error: REFUSAL_TEXT }, 422);
    if (msg.stop_reason === "max_tokens") return json({ error: "That was too big for one pass. Try a shorter idea or fewer sections." }, 422);
    const text = msg.content.filter((b) => b.type === "text").map((b) => b.text).join("");
    let result;
    try { result = JSON.parse(text); } catch { return json({ error: friendlyError(500, owner, "skill returned non-JSON") }, 502); }
    return json({ tool: name, model: msg.model ?? cfg.model, result, remaining_today: quota.remaining });
  } catch (e) {
    const status = apiStatus(e);
    return json({ error: friendlyError(status, owner, e?.message) }, status === 429 || status === 529 ? 503 : 502);
  }
}

/** POST /v1/chat/summarize: folds older messages into a short summary (Haiku), so long threads stay cheap. */
export async function summarize(request, env, { device, owner, body, day }) {
  if (keyMissing(env)) return json({ error: friendlyError(401, owner, "ANTHROPIC_API_KEY missing") }, 503);
  const built = buildSummaryRequest(body);
  if (!built.ok) return json({ error: built.error }, 400);
  try {
    const msg = await client(env).messages.create(built.params);
    await recordUsage(env, { device, owner, day, kind: "summary", model: msg.model, usage: msg.usage });
    const summary = msg.content.filter((b) => b.type === "text").map((b) => b.text).join("").trim();
    return json({ summary });
  } catch (e) {
    return json({ error: friendlyError(apiStatus(e), owner, e?.message) }, 502);
  }
}

/** POST /v1/chat/report: a creator flags an AI reply (Google Play AI-generated content policy). */
export async function report(request, env, { device, body }) {
  const v = validateReport(body);
  if (!v.ok) return json({ error: v.error }, 400);
  await env.DB.prepare("INSERT INTO ai_reports (device_id, reason, excerpt, note, created_at) VALUES (?, ?, ?, ?, ?)")
    .bind(device.id, v.report.reason, v.report.excerpt, v.report.note || null, Date.now()).run();
  return json({ ok: true, message: "Thanks. We'll review this reply." }, 201);
}

/** GET/PUT /v1/memory: each creator's Lil XV memory, stored per device so creators never see each other's. */
export async function memory(request, env, { device, body, method }) {
  if (method === "GET") {
    const row = await env.DB.prepare("SELECT pins, summary, updated_at FROM ai_memory WHERE device_id = ?").bind(device.id).first();
    return json({ pins: row ? JSON.parse(row.pins) : [], summary: row?.summary ?? "", updated_at: row?.updated_at ?? null });
  }
  const m = validateMemory(body);
  await env.DB.prepare(
    "INSERT INTO ai_memory (device_id, pins, summary, updated_at) VALUES (?, ?, ?, ?) ON CONFLICT(device_id) DO UPDATE SET pins = excluded.pins, summary = excluded.summary, updated_at = excluded.updated_at",
  ).bind(device.id, JSON.stringify(m.pins), m.summary, Date.now()).run();
  return json({ ok: true, pins: m.pins.length });
}

/** GET /v1/admin/ai: owner view of usage (for the 70/30 split), reports and whether the key is set. */
export async function adminAi(env, url) {
  const since = url.searchParams.get("since") ?? new Date(Date.now() - 30 * 864e5).toISOString().slice(0, 10);
  const { results: byModel } = await env.DB.prepare(
    "SELECT model, kind, COUNT(*) AS calls, SUM(input_tokens) AS input_tokens, SUM(output_tokens) AS output_tokens, SUM(cache_read_tokens) AS cache_read_tokens, SUM(cache_write_tokens) AS cache_write_tokens FROM ai_usage WHERE day >= ? GROUP BY model, kind ORDER BY calls DESC",
  ).bind(since).all();
  const { results: reports } = await env.DB.prepare("SELECT id, device_id, reason, excerpt, note, created_at FROM ai_reports ORDER BY created_at DESC LIMIT 50").all();
  return json({ key_set: !keyMissing(env), since, usage: byModel, reports });
}

/** POST /v1/admin/ai/check: owner-only live test that the Anthropic key works. */
export async function adminCheck(env) {
  if (keyMissing(env)) return json({ ok: false, error: "ANTHROPIC_API_KEY is not set." });
  const raw = String(env.ANTHROPIC_API_KEY);
  const shape = { key_type: raw.trim().slice(0, 10), length: raw.length, has_whitespace: raw !== raw.trim() };
  if (raw.trim().startsWith("sk-ant-adm")) {
    return json({ ok: false, ...shape, error: "This is an Admin key. Use a regular API key from console.anthropic.com under API Keys." });
  }
  try {
    const msg = await client(env).messages.create({ model: "claude-haiku-5-5", max_tokens: 1024, output_config: { effort: "low" }, messages: [{ role: "user", content: "Reply with: Lil XV online" }] });
    const text = msg.content.filter((b) => b.type === "text").map((b) => b.text).join("");
    return json({ ok: true, ...shape, model: msg.model, reply: text.slice(0, 80) });
  } catch (e) {
    return json({ ok: false, ...shape, status: apiStatus(e), error: String(e?.message ?? e).slice(0, 300) });
  }
}

/** GET /v1/admin/launch: owner launch dashboard numbers (installs, tiers, Lil XV use, reports, renders). */
export async function adminLaunch(env, day) {
  const first = (sql, ...b) => env.DB.prepare(sql).bind(...b).first();
  const dayStart = Date.parse(`${day}T00:00:00Z`);
  const [devices, newToday, tiers, aiToday, aiCustomersToday, reports, rendersToday] = await Promise.all([
    first("SELECT COUNT(*) AS n FROM devices WHERE id != 'dev_000000000000000000000000'"),
    first("SELECT COUNT(*) AS n FROM devices WHERE created_at >= ? AND id != 'dev_000000000000000000000000'", dayStart),
    env.DB.prepare("SELECT tier, COUNT(*) AS n FROM devices WHERE id != 'dev_000000000000000000000000' GROUP BY tier").all(),
    env.DB.prepare("SELECT kind, COUNT(*) AS n FROM ai_usage WHERE day = ? GROUP BY kind").bind(day).all(),
    first("SELECT COUNT(DISTINCT device_id) AS n FROM ai_usage WHERE day = ? AND is_owner = 0", day),
    first("SELECT COUNT(*) AS n FROM ai_reports"),
    first("SELECT COUNT(*) AS n FROM jobs WHERE day = ?", day),
  ]);
  return json({
    day,
    key_set: !keyMissing(env),
    installs: devices?.n ?? 0,
    installs_today: newToday?.n ?? 0,
    tiers: Object.fromEntries((tiers.results ?? []).map((r) => [r.tier, r.n])),
    lil_xv_today: Object.fromEntries((aiToday.results ?? []).map((r) => [r.kind, r.n])),
    lil_xv_creators_today: aiCustomersToday?.n ?? 0,
    reports_total: reports?.n ?? 0,
    renders_today: rendersToday?.n ?? 0,
  });
}
