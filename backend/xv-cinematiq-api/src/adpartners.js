// Ad Partners & Investors desk: the free-tier ad revenue model, the ad networks to hook up,
// a pipeline of advertisers, ad networks, investors and promoters, a public sign-up form,
// and procurement email drafts. Drafts are never sent from here: a person sends them.
import { z } from "zod";
import { appendAudit, sha256Hex } from "./audit.js";
import { newDek, wrapDek, unwrapDek, sealBytes, openBytes, blindIndex, maskEmail, VaultError } from "./vault.js";
import { AD_PACKAGES } from "./ads.js";

export const PARTNER_KINDS = ["advertiser", "ad_network", "investor", "promoter"];
export const PARTNER_STAGES = ["prospect", "invited", "signed_up", "onboarding", "active", "declined"];
export const KIND_LABELS = { advertiser: "Advertiser", ad_network: "Ad network", investor: "Ad investor", promoter: "Promoter" };

/** Ad networks that can fill the free tier's ad slots when no direct ad is sold. */
export const AD_SUPPLIERS = [
  { id: "admob", name: "Google AdMob", url: "https://admob.google.com/home/", what: "Android in-app ads and mediation from Google. The main one for a Play Store app.",
    owner_steps: "Marc signs in with the business Google account, accepts the terms, and enters tax and payout details himself." },
  { id: "applovin", name: "AppLovin MAX", url: "https://www.applovin.com/max/", what: "Mediation: lets several ad networks bid for each slot, so more slots get filled.",
    owner_steps: "Marc accepts the publisher terms and adds payout details himself." },
  { id: "unity", name: "Unity Ads (LevelPlay)", url: "https://unity.com/products/unity-ads", what: "Video and rewarded ads; works through mediation too.",
    owner_steps: "Marc accepts the terms and adds payout details himself." },
  { id: "meta_an", name: "Meta Audience Network", url: "https://www.facebook.com/audiencenetwork/", what: "Ads from Meta advertisers, usually bought through mediation.",
    owner_steps: "Needs a Meta Business account; Marc verifies the business and adds payout details himself." },
  { id: "liftoff", name: "Liftoff Monetize", url: "https://liftoff.io/monetize/", what: "Video ad network for mobile apps.",
    owner_steps: "Marc accepts the terms and adds payout details himself." },
];

const round2 = (n) => Math.round(n * 100) / 100;

/** Blended direct price per 1,000 views across the sponsored packages. */
export function blendedCpm() {
  const p = Object.values(AD_PACKAGES).filter((x) => !x.sale);
  const cents = p.reduce((s, x) => s + x.cents, 0);
  const views = p.reduce((s, x) => s + x.impressions, 0);
  return round2((cents / 100) / (views / 1000));
}

const forecastSchema = z.object({
  users: z.number().int().min(0).max(1e9).default(10000),
  free_share: z.number().min(0).max(100).default(85),
  ads_per_user_day: z.number().min(0).max(50).default(4),
  direct_fill: z.number().min(0).max(100).default(40),
  direct_cpm: z.number().min(0).max(1000).optional(),
  network_fill: z.number().min(0).max(100).default(70),
  network_cpm: z.number().min(0).max(1000).default(1.5),
  growth_pct_month: z.number().min(-100).max(500).default(15),
  months: z.number().int().min(1).max(36).default(12),
}).strict();

export const SCENARIO_USERS = [1000, 10000, 50000, 100000, 500000, 1000000];

/**
 * Free-tier ad revenue model. Direct ads (sold on /advertise) fill `direct_fill`% of slots;
 * ad networks fill `network_fill`% of the rest. Returns monthly rows and fixed-size scenarios.
 * These are estimates for planning, not promises.
 */
export function forecast(input = {}) {
  const v = forecastSchema.safeParse(input);
  if (!v.success) throw new VaultError(400, v.error.issues[0]?.message ?? "Check the model inputs.");
  const a = { ...v.data, direct_cpm: v.data.direct_cpm ?? blendedCpm() };
  const monthOf = (users) => {
    const views = users * (a.free_share / 100) * a.ads_per_user_day * 30;
    const direct = views * (a.direct_fill / 100);
    const network = (views - direct) * (a.network_fill / 100);
    const directUsd = (direct / 1000) * a.direct_cpm, networkUsd = (network / 1000) * a.network_cpm;
    return { users: Math.round(users), ad_views: Math.round(views), direct_views: Math.round(direct), network_views: Math.round(network),
      direct_usd: round2(directUsd), network_usd: round2(networkUsd), total_usd: round2(directUsd + networkUsd) };
  };
  const rows = [];
  let users = a.users;
  for (let m = 1; m <= a.months; m++) { rows.push({ month: m, ...monthOf(users) }); users *= 1 + a.growth_pct_month / 100; }
  const total = round2(rows.reduce((s, r) => s + r.total_usd, 0));
  return {
    inputs: a,
    rows,
    total_usd: total,
    scenarios: SCENARIO_USERS.map((u) => ({ ...monthOf(u), yearly_usd: round2(monthOf(u).total_usd * 12) })),
    note: "Estimates for planning only. Real results depend on how many ads sell, ad network prices and how many people use the free tier. Not an offer of securities or a promise of returns.",
  };
}

/** Plain-text summary for an investor email or deck. */
export function investorSummary(f) {
  const usd = (n) => "$" + Math.round(n).toLocaleString("en-US");
  const first = f.rows[0], last = f.rows[f.rows.length - 1];
  return [
    "XV Cinematiq free tier: ad revenue model (estimate)",
    "",
    `Starting free users: ${first.users.toLocaleString("en-US")} · growth ${f.inputs.growth_pct_month}% a month · ${f.inputs.ads_per_user_day} ad views per free user a day`,
    `Direct sponsored ads: ${f.inputs.direct_fill}% of slots at $${f.inputs.direct_cpm} per 1,000 views`,
    `Ad networks: ${f.inputs.network_fill}% of the remaining slots at $${f.inputs.network_cpm} per 1,000 views`,
    "",
    `Month 1: ${usd(first.total_usd)} · Month ${last.month}: ${usd(last.total_usd)} · ${f.rows.length}-month total: ${usd(f.total_usd)}`,
    "",
    "At a steady size (per month / per year):",
    ...f.scenarios.map((s) => `  ${s.users.toLocaleString("en-US")} users: ${usd(s.total_usd)} / ${usd(s.yearly_usd)}`),
    "",
    f.note,
  ].join("\n");
}

// ---------- Pipeline ----------

const optUrl = z.string().trim().max(300).optional().default("").refine((u) => !u || /^https:\/\/[^\s]+\.[^\s]+$/.test(u), "Website must start with https://");
const partnerSchema = z.object({
  kind: z.enum(PARTNER_KINDS),
  name: z.string().trim().min(2).max(80),
  email: z.string().trim().toLowerCase().email().max(254).optional().or(z.literal("")).default(""),
  website: optUrl,
  budget: z.string().trim().max(60).optional().default(""),
  notes: z.string().trim().max(2000).optional().default(""),
  next_step: z.string().trim().max(300).optional().default(""),
  stage: z.enum(PARTNER_STAGES).optional().default("prospect"),
}).strict();

const updateSchema = z.object({
  stage: z.enum(PARTNER_STAGES).optional(),
  notes: z.string().trim().max(2000).optional(),
  next_step: z.string().trim().max(300).optional(),
  budget: z.string().trim().max(60).optional(),
  website: optUrl.optional(),
}).strict();

const newId = () => "ap_" + [...crypto.getRandomValues(new Uint8Array(8))].map((b) => b.toString(16).padStart(2, "0")).join("");

async function insertPartner(env, d, source, consent) {
  let bidx = null;
  if (d.email) {
    bidx = await blindIndex(env, "ap-email", d.email);
    const exists = await env.DB.prepare("SELECT id FROM ad_partners WHERE contact_bidx = ? AND kind = ?").bind(bidx, d.kind).first();
    if (exists) return { id: exists.id, duplicate: true };
  }
  const id = newId(), now = Date.now();
  let enc = null, wrapped = null;
  if (d.email) {
    const dek = await newDek();
    enc = await sealBytes(dek.key, new TextEncoder().encode(d.email), `${id}|email|1`);
    wrapped = await wrapDek(env, id, dek.raw);
    dek.raw.fill(0);
  }
  await env.DB.prepare(`INSERT INTO ad_partners (id, kind, name, stage, website, contact_enc, contact_bidx, contact_mask, wrapped_dek, budget, notes, next_step, source, consent, created_at, updated_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`)
    .bind(id, d.kind, d.name, d.stage, d.website || null, enc, bidx, d.email ? maskEmail(d.email) : null, wrapped, d.budget || null, d.notes || null, d.next_step || null, source, consent ? 1 : 0, now, now).run();
  return { id, duplicate: false };
}

export async function listPartners(env) {
  const { results } = await env.DB.prepare("SELECT id, kind, name, stage, website, contact_mask, budget, notes, next_step, source, consent, created_at, updated_at FROM ad_partners ORDER BY updated_at DESC LIMIT 500").all();
  const counts = {};
  for (const k of PARTNER_KINDS) counts[k] = {};
  for (const p of results) counts[p.kind][p.stage] = (counts[p.kind][p.stage] ?? 0) + 1;
  return { partners: results.map((p) => ({ ...p, consent: !!p.consent })), counts };
}

export async function addPartner(env, admin, body) {
  const v = partnerSchema.safeParse(body);
  if (!v.success) throw new VaultError(400, v.error.issues[0]?.message ?? "Check the partner fields.");
  const r = await insertPartner(env, v.data, "admin", false);
  if (!r.duplicate) await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "AD_PARTNER_ADDED", target: r.id, detail: `${v.data.kind}: ${v.data.name}`, ip_hash: admin.ip_hash });
  return { ...(await listPartners(env)), added: r };
}

export async function updatePartner(env, admin, id, body) {
  const v = updateSchema.safeParse(body);
  if (!v.success) throw new VaultError(400, v.error.issues[0]?.message ?? "Check the fields.");
  const sets = [], args = [];
  for (const [k, val] of Object.entries(v.data)) { sets.push(`${k} = ?`); args.push(val === "" ? null : val); }
  if (!sets.length) throw new VaultError(400, "Nothing to change.");
  const r = await env.DB.prepare(`UPDATE ad_partners SET ${sets.join(", ")}, updated_at = ? WHERE id = ?`).bind(...args, Date.now(), String(id)).run();
  if (!r.meta?.changes) throw new VaultError(404, "Partner not found.");
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "AD_PARTNER_UPDATED", target: String(id), detail: v.data.stage ? `stage ${v.data.stage}` : "details", ip_hash: admin.ip_hash });
  return listPartners(env);
}

/** The full contact email, for SUPER_ADMIN with a fresh passkey, when it's time to send. */
export async function partnerContact(env, admin, id) {
  const p = await env.DB.prepare("SELECT id, contact_enc, wrapped_dek FROM ad_partners WHERE id = ?").bind(String(id)).first();
  if (!p) throw new VaultError(404, "Partner not found.");
  if (!p.contact_enc) return { email: null };
  const { key } = await unwrapDek(env, p.id, p.wrapped_dek);
  const email = new TextDecoder().decode(await openBytes(key, p.contact_enc, `${p.id}|email|1`));
  await appendAudit(env, { actor: admin.email, actor_role: admin.role, action: "REVEAL", target: p.id, field: "email", reason: "PARTNER_OUTREACH", ip_hash: admin.ip_hash });
  return { email };
}

/** Public sign-up for advertisers, ad networks, investors and promoters, with a per-network daily limit. */
export async function publicSignup(request, env, body) {
  if (!body || body.consent !== true) throw new VaultError(400, "Tick the box so we can contact you.");
  const str = (x, max) => String(x ?? "").slice(0, max);
  const v = partnerSchema.omit({ stage: true, next_step: true }).safeParse({
    kind: str(body.kind, 20), name: str(body.name, 200), email: str(body.email, 300), website: str(body.website, 400),
    budget: str(body.budget, 100), notes: str(body.message ?? body.notes, 2000),
  });
  if (!v.success) throw new VaultError(400, v.error.issues[0]?.message ?? "Check the form.");
  if (!v.data.email) throw new VaultError(400, "Enter your email.");
  const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
  const day = new Date().toISOString().slice(0, 10);
  const ipH = (await sha256Hex(`ap|${ip}|${day}`)).slice(0, 24);
  const n = await env.DB.prepare("SELECT COUNT(*) AS n FROM auth_attempts WHERE ip_hash = ? AND at > ?").bind(ipH, Date.now() - 864e5).first();
  if ((n?.n ?? 0) >= 5) throw new VaultError(429, "Too many sign-ups from this network today.");
  await env.DB.prepare("INSERT INTO auth_attempts (ip_hash, at, ok) VALUES (?, ?, 1)").bind(ipH, Date.now()).run();
  const r = await insertPartner(env, { ...v.data, stage: "signed_up", next_step: "Review and reply" }, "web", true);
  if (!r.duplicate) await appendAudit(env, { actor: "public", action: "AD_PARTNER_ADDED", target: r.id, detail: `${v.data.kind} sign-up`, ip_hash: ipH });
  return { ok: true, duplicate: r.duplicate };
}

/** What the paid sponsored ads have earned so far. */
export async function adMoney(env) {
  const { results } = await env.DB.prepare("SELECT package, status, impressions_bought, impressions_served, clicks FROM ads WHERE status != 'pending_payment'").all();
  const paid = results.filter((a) => a.status !== "rejected");
  const cents = paid.reduce((s, a) => s + (AD_PACKAGES[a.package]?.cents ?? 0), 0);
  const served = paid.reduce((s, a) => s + (a.impressions_served || 0), 0);
  const clicks = paid.reduce((s, a) => s + (a.clicks || 0), 0);
  const free = await env.DB.prepare("SELECT COUNT(*) AS n FROM devices WHERE tier = 'LITE_FREE'").first();
  return {
    paid_ads: paid.length, active_ads: paid.filter((a) => a.status === "active").length, awaiting_review: paid.filter((a) => a.status === "pending_review").length,
    revenue_usd: cents / 100, views_sold: paid.reduce((s, a) => s + (a.impressions_bought || 0), 0), views_served: served, clicks,
    click_rate: served ? round2((clicks / served) * 100) : 0, free_users: free?.n ?? 0,
  };
}

// ---------- Procurement email drafts (never sent from here) ----------

/** A draft email for one partner. XV writes as a partner. A person reviews and sends it. */
export function draftEmail(p, links = {}) {
  const site = links.site || "https://xv-cinematiq-api.xvindustries.workers.dev";
  const sign = ["", "Marc Liggins", "Founder, XV Industries LLC", links.company_email || ""].filter((x, i) => i === 0 || x).join("\n");
  const hi = `Hi ${p.name} team,`;
  const T = {
    ad_network: {
      subject: "Publisher partnership: XV Cinematiq (Android, launching Dec 31)",
      body: [hi, "",
        "XV Industries is launching XV Cinematiq, an AI video app for creators, on Android on December 31, 2026. The free tier carries ads, and we'd like to partner with you to fill those slots.",
        "", "Could you tell us:", "• the steps and timeline to open a publisher account", "• typical eCPM for US Android video and banner placements",
        "• whether you support mediation (AdMob or AppLovin MAX)", "• payment terms and thresholds", "• whether you have a partner manager for new apps",
        "", "We're happy to share launch traffic numbers as they come in.", sign],
    },
    advertiser: {
      subject: "Launch-week sponsored spots in XV Cinematiq",
      body: [hi, "",
        "XV Cinematiq, an AI video app for creators, launches December 31, 2026. We're opening a small number of sponsored spots on the free tier for launch partners.",
        "", "Spots are clearly labeled Sponsored, every ad is reviewed before it runs, and you get a live stats link with views and clicks.",
        `Packages: Starter 10,000 views $49 · Pro 50,000 views $199 · Max 250,000 views $799.`,
        `You can pick one here: ${site}/advertise`, "", "Want to be one of our launch partners?", sign],
    },
    investor: {
      subject: "XV Cinematiq ad partner early list",
      body: [hi, "",
        "XV Industries launches XV Cinematiq on December 31, 2026. The free tier is ad-supported, and we're building an early list of partners who want to back and help promote the ad side of the business.",
        "", "Joining the list is free and non-binding. It means we'll share launch numbers and the ad revenue model with you first, and invite you to help spread the word at launch.",
        `Sign up here: ${site}/partners`,
        "", "This email is not an offer to sell securities. Any investment would only happen through separate documents reviewed by counsel.", sign],
    },
    promoter: {
      subject: "Help us launch XV Cinematiq on Dec 31",
      body: [hi, "",
        "XV Cinematiq, an AI video app for creators, launches December 31, 2026. We'd love you on our launch partner list to help promote it.",
        `Sign up free here: ${site}/partners`, "", "Partners get early access and a shout-out at launch.", sign],
    },
  };
  const t = T[p.kind] ?? T.promoter;
  return { to: p.contact_mask || null, subject: t.subject, body: t.body.join("\n"), note: "Draft only. Review it, then send from the company inbox. Nothing is sent from the console." };
}
