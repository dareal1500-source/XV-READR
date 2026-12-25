// /admin/api/*: the XV Command Center API. Every route checks the session, the role's
// permission and (for sensitive actions) a passkey check from the last 5 minutes.
import * as auth from "./auth.js";
import * as vault from "./vault.js";
import * as ops from "./ops.js";
import * as admin from "./admin.js";
import { listAudit, verifyChain, anomalies, appendAudit } from "./audit.js";
import { adminLaunch, adminAi, adminCheck } from "./claude.js";
import { utcDay } from "./logic.js";
import * as ent from "./ent/api.js";
import * as adp from "./adpartners.js";

const JSON_HEADERS = { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" };
const json = (data, status = 200) => new Response(JSON.stringify(data), { status, headers: JSON_HEADERS });
const err = (message, status) => json({ error: message }, status);
const csv = (text, name) => new Response(text, { headers: { "content-type": "text/csv; charset=utf-8", "cache-control": "no-store", "content-disposition": `attachment; filename="${name}"` } });

async function body(request, max = 300000) {
  if (!(request.headers.get("content-type") ?? "").includes("application/json")) return {};
  const t = await request.text();
  if (t.length > max) return {};
  try { return JSON.parse(t) ?? {}; } catch { return {}; }
}

class Stop extends Error {
  constructor(status, message, extra) { super(message); this.status = status; this.extra = extra; }
}

export async function handle(request, env, ctx, url) {
  try {
    return await route(request, env, ctx, url);
  } catch (e) {
    if (e instanceof Stop) return json({ error: e.message, ...(e.extra ?? {}) }, e.status);
    if (e instanceof vault.VaultError) return err(e.message, e.status);
    console.error("admin api error", e?.message);
    return err("Something went wrong. Try again.", 500);
  }
}

async function route(request, env, ctx, url) {
  const path = url.pathname.replace(/^\/admin\/api/, "");
  const m = request.method;

  if (!auth.sameOriginWrite(request, env)) return err("Blocked: this request didn't come from the console.", 403);

  // ---- Sign-in (no session yet) ----
  if (m === "GET" && path === "/auth/config") {
    return json({ google_client_id: env.GOOGLE_CLIENT_ID || null, owner_key_bootstrap: !env.GOOGLE_CLIENT_ID, owner_set: !!auth.ownerEmail(env) });
  }
  if (m === "POST" && path === "/auth/start") return auth.authStart(request, env, await body(request));
  if (m === "POST" && path === "/auth/passkey/register") return auth.passkeyRegister(request, env, await body(request));
  if (m === "POST" && path === "/auth/passkey/login") return auth.passkeyLogin(request, env, await body(request));
  if (m === "POST" && path === "/auth/passkey/options") return auth.passkeyDirectOptions(request, env);
  if (m === "POST" && path === "/auth/passkey/direct") return auth.passkeyDirectLogin(request, env, await body(request));
  if (m === "POST" && path === "/auth/devicelink/start") return auth.deviceLinkStart(request, env, await body(request));
  if (m === "POST" && path === "/auth/devicelink/finish") return auth.deviceLinkFinish(request, env, await body(request));

  const me = await auth.currentAdmin(request, env);
  if (!me) return err("Sign in again.", 401);
  const need = (perm) => { if (!auth.can(me.role, perm)) throw new Stop(403, "Your role can't do that."); };
  const fresh = () => { if (!me.fresh) throw new Stop(428, "Confirm with your passkey first.", { step_up: true }); };

  if (m === "POST" && path === "/auth/logout") return auth.logout(env, me);
  if (m === "GET" && path === "/me") {
    return json({ email: me.email, role: me.role, perms: auth.PERMS[me.role] ?? [], step_up_fresh: me.fresh, google: !!env.GOOGLE_CLIENT_ID });
  }
  if (m === "POST" && path === "/auth/stepup/options") return json(await auth.stepUpOptions(env, me));
  if (m === "POST" && path === "/auth/stepup") {
    const r = await auth.stepUp(env, me, await body(request));
    return r.ok ? json(r) : err(r.error, 401);
  }
  if (m === "POST" && path === "/auth/passkeys/options") { fresh(); return json(await auth.addPasskeyOptions(env, me)); }
  if (m === "POST" && path === "/auth/devicelink/create") { fresh(); return json(await auth.deviceLinkCreate(env, me)); }
  if (m === "POST" && path === "/auth/passkeys") {
    fresh();
    const r = await auth.addPasskey(env, me, await body(request));
    return r.ok ? json(r) : err(r.error, 400);
  }

  // ---- Executive overview ----
  if (m === "GET" && path === "/overview") {
    need("overview");
    const [launch, ai, sw, anom, vaultCounts, keys, wl, head] = await Promise.all([
      adminLaunch(env, utcDay()).then((r) => r.json()),
      adminAi(env, new URL("https://x/?")).then((r) => r.json()),
      ops.switches(env),
      anomalies(env),
      env.VAULT ? env.VAULT.prepare("SELECT status, COUNT(*) AS n FROM vault_records GROUP BY status").all().then((r) => Object.fromEntries(r.results.map((x) => [x.status, x.n]))) : {},
      Promise.resolve(admin.keysData(env)),
      env.DB.prepare("SELECT COUNT(*) AS n FROM waitlist").first(),
      env.DB.prepare("SELECT seq, hash FROM audit_log ORDER BY seq DESC LIMIT 1").first(),
    ]);
    const tokens = (ai.usage ?? []).reduce((a, u) => ({ input: a.input + (u.input_tokens ?? 0), output: a.output + (u.output_tokens ?? 0), cache: a.cache + (u.cache_read_tokens ?? 0) }), { input: 0, output: 0, cache: 0 });
    return json({
      launch, switches: sw, anomalies: anom, vault: vaultCounts, keys, waitlist: wl?.n ?? 0,
      ai: { key_set: ai.key_set, tokens_30d: tokens, by_model: ai.usage ?? [] },
      audit_head: head ? { seq: head.seq, hash: head.hash } : null, drop_at: ops.DROP_AT,
    });
  }

  // ---- Identity vault ----
  if (path.startsWith("/vault")) {
    if (!env.VAULT) return err("The vault database isn't connected.", 503);
    const locked = await ops.getFlag(env, "vault_lockdown", false);
    if (locked) {
      await appendAudit(env, { actor: me.email, actor_role: me.role, action: "REVEAL_DENIED", detail: `lockdown: ${m} ${path}`.slice(0, 120), ip_hash: me.ip_hash });
      return err("The vault is locked down. A super admin can lift it in Security.", 423);
    }
    return vaultRoute(request, env, me, path, m, url, need, fresh);
  }

  // ---- Security center ----
  if (m === "GET" && path === "/audit") {
    need("audit.read");
    return json({ rows: await listAudit(env, { action: url.searchParams.get("action") || undefined, actor: url.searchParams.get("actor") || undefined, before: url.searchParams.get("before") || undefined }) });
  }
  if (m === "GET" && path === "/audit/verify") { need("audit.read"); return json(await verifyChain(env)); }
  if (m === "GET" && path === "/anomalies") { need("audit.read"); return json({ alerts: await anomalies(env) }); }
  if (m === "GET" && path === "/sessions") { need("security.manage"); return json({ sessions: await ops.listSessions(env) }); }
  const sm = path.match(/^\/sessions\/([a-f0-9]{12})\/revoke$/);
  if (m === "POST" && sm) { need("security.manage"); return json({ sessions: await ops.revokeSession(env, me, sm[1]) }); }
  if (m === "POST" && path === "/sessions/revoke-others") { need("security.manage"); return json({ sessions: await ops.revokeAllOthers(env, me) }); }
  if (m === "GET" && path === "/switches") { need("telemetry.read"); return json(await ops.switches(env)); }
  const sw = path.match(/^\/switches\/(ai_kill|vault_lockdown|public_launch)$/);
  if (m === "POST" && sw) {
    need(sw[1] === "public_launch" ? "launch.manage" : "security.manage");
    fresh();
    const b = await body(request);
    return json(await ops.flipSwitch(env, me, sw[1], !!b.on, b.confirm));
  }

  // ---- Admin team ----
  if (m === "GET" && path === "/admins") { need("admins.manage"); return json({ admins: await ops.listAdmins(env), roles: auth.ROLES }); }
  if (m === "POST" && path === "/admins") { need("admins.manage"); fresh(); return json({ admins: await ops.inviteAdmin(env, me, await body(request)) }); }
  const am = path.match(/^\/admins\/([^/]{3,254})$/);
  if (m === "PATCH" && am) { need("admins.manage"); fresh(); return json({ admins: await ops.changeAdmin(env, me, decodeURIComponent(am[1]), await body(request)) }); }

  // ---- Launch control room ----
  if (m === "GET" && path === "/launch") {
    need("launch.manage");
    const [items, sw2, wl] = await Promise.all([ops.checklist(env), ops.switches(env), ops.listWaitlist(env)]);
    const links = await ops.getFlag(env, "launch_links", {});
    return json({ checklist: items, switches: sw2, drop_at: ops.DROP_AT, waitlist_counts: wl.counts, links, messages: ops.launchMessages(links.waitlist_url, links.store_url) });
  }
  const cm = path.match(/^\/launch\/checklist\/([a-z0-9_]{2,40})$/);
  if (m === "POST" && cm) { need("launch.manage"); return json({ checklist: await ops.toggleChecklist(env, me, cm[1]) }); }
  if (m === "PUT" && path === "/launch/links") {
    need("launch.manage");
    const b = await body(request);
    const clean = (u) => (typeof u === "string" && /^https:\/\/[^\s<>"']+$/.test(u.trim()) ? u.trim() : "");
    const links = { waitlist_url: clean(b.waitlist_url), store_url: clean(b.store_url) };
    await ops.setFlag(env, "launch_links", links);
    await appendAudit(env, { actor: me.email, actor_role: me.role, action: "SETTING_CHANGED", target: "launch_links", ip_hash: me.ip_hash });
    return json({ links, messages: ops.launchMessages(links.waitlist_url, links.store_url) });
  }
  if (m === "GET" && path === "/waitlist") { need("waitlist.manage"); return json(await ops.listWaitlist(env)); }
  if (m === "POST" && path === "/waitlist") { need("waitlist.manage"); await ops.addWaitlist(env, { ...(await body(request)), source: "admin" }, me); return json(await ops.listWaitlist(env)); }
  const wm = path.match(/^\/waitlist\/(wl_[a-f0-9]{16})\/invite$/);
  if (m === "POST" && wm) { need("waitlist.manage"); return json(await ops.markInvited(env, me, wm[1])); }
  if (m === "GET" && path === "/waitlist.csv") { need("waitlist.manage"); return csv(await ops.exportWaitlist(env, me), "xv-waitlist-masked.csv"); }
  if (m === "POST" && path === "/waitlist/emails") {
    need("admins.manage"); fresh();
    const b = await body(request);
    if (!vault.REASONS.includes(b.reason)) return err("Pick a reason code.", 400);
    return json({ emails: await ops.waitlistEmails(env, me, b.reason) });
  }

  // ---- Anthropic partnership desk ----
  if (m === "GET" && path === "/partner") { need("partner.manage"); return json({ deals: await ops.listDeals(env), stages: ops.PARTNER_STAGES, inbox: env.COMPANY_EMAIL || null }); }
  if (m === "POST" && path === "/partner") { need("partner.manage"); return json({ deals: await ops.saveDeal(env, me, null, await body(request)) }); }
  const pm = path.match(/^\/partner\/(\d{1,9})(\/termsheet)?$/);
  if (pm && m === "PUT" && !pm[2]) { need("partner.manage"); return json({ deals: await ops.saveDeal(env, me, pm[1], await body(request)) }); }
  if (pm && m === "GET" && pm[2]) {
    need("partner.manage");
    const deal = (await ops.listDeals(env)).find((d) => d.id === Number(pm[1]));
    if (!deal) return err("Deal not found.", 404);
    return new Response(JSON.stringify(ops.termSheet(deal, { name: "XV Industries LLC", email: env.COMPANY_EMAIL || null }), null, 2), {
      headers: { "content-type": "application/json", "cache-control": "no-store", "content-disposition": `attachment; filename="term-sheet-${deal.id}.json"` },
    });
  }

  // ---- Ad Partners & Investors desk ----
  if (m === "GET" && path === "/adpartners") {
    need("partner.manage");
    const site = new URL(request.url).origin;
    return json({ ...(await adp.listPartners(env)), money: await adp.adMoney(env), suppliers: adp.AD_SUPPLIERS, kinds: adp.PARTNER_KINDS, kind_labels: adp.KIND_LABELS,
      stages: adp.PARTNER_STAGES, signup_url: `${site}/partners`, advertise_url: `${site}/advertise`, blended_cpm: adp.blendedCpm() });
  }
  if (m === "POST" && path === "/adpartners/forecast") {
    need("partner.manage");
    const f = adp.forecast(await body(request));
    return json({ ...f, summary: adp.investorSummary(f) });
  }
  if (m === "POST" && path === "/adpartners") { need("partner.manage"); return json(await adp.addPartner(env, me, await body(request))); }
  const apm = path.match(/^\/adpartners\/(ap_[a-f0-9]{16})(\/draft|\/contact)?$/);
  if (apm && m === "PUT" && !apm[2]) { need("partner.manage"); return json(await adp.updatePartner(env, me, apm[1], await body(request))); }
  if (apm && m === "GET" && apm[2] === "/draft") {
    need("partner.manage");
    const p = (await adp.listPartners(env)).partners.find((x) => x.id === apm[1]);
    if (!p) return err("Partner not found.", 404);
    return json(adp.draftEmail(p, { site: new URL(request.url).origin, company_email: env.COMPANY_EMAIL || "" }));
  }
  if (apm && m === "POST" && apm[2] === "/contact") { need("admins.manage"); fresh(); return json(await adp.partnerContact(env, me, apm[1])); }

  // ---- Enterprise workspaces ----
  if (m === "GET" && path === "/enterprise/workspaces") { need("ops.manage"); return json(await ent.adminListWorkspaces(env)); }
  if (m === "POST" && path === "/enterprise/workspaces") {
    need("admins.manage"); fresh();
    const b = await body(request);
    try {
      const r = await ent.adminCreateWorkspace(env, b);
      await appendAudit(env, { actor: me.email, actor_role: me.role, action: "ENTERPRISE_CHANGED", target: r.workspace_id, detail: `created ${b.tier}`, ip_hash: me.ip_hash });
      return json(r, 201);
    } catch (e) { return err(e.message, e.status ?? 400); }
  }
  const wm2 = path.match(/^\/enterprise\/workspaces\/(ws_[a-f0-9]{20})$/);
  if (m === "PATCH" && wm2) {
    need("admins.manage"); fresh();
    const b = await body(request);
    try {
      const r = await ent.adminUpdateWorkspace(env, wm2[1], b);
      await appendAudit(env, { actor: me.email, actor_role: me.role, action: "ENTERPRISE_CHANGED", target: wm2[1], detail: JSON.stringify(b).slice(0, 200), ip_hash: me.ip_hash });
      return json(r);
    } catch (e) { return err(e.message, e.status ?? 400); }
  }

  // ---- Operations (keys, music, presenters, renders, installs, social, Lil XV) ----
  if (path.startsWith("/ops/")) return opsRoute(request, env, me, path.slice(4), m, url, need, fresh);

  return err("Not found.", 404);
}

async function vaultRoute(request, env, me, path, m, url, need, fresh) {
  if (m === "GET" && path === "/vault") { need("vault.read"); return json({ records: await vault.searchRecords(env, me, { q: url.searchParams.get("q"), page: url.searchParams.get("page") }) }); }
  if (m === "POST" && path === "/vault") { need("vault.write"); return json(await vault.createRecord(env, me, await body(request)), 201); }
  if (m === "GET" && path === "/vault/export.csv") { need("vault.export"); return csv(await vault.exportMasked(env, me), "xv-vault-masked.csv"); }
  if (m === "GET" && path === "/vault/exports") {
    need("vault.export");
    const { results } = await env.DB.prepare("SELECT id, requested_by, reason, status, approved_by, created_at, approved_at, used_at FROM export_requests ORDER BY created_at DESC LIMIT 50").all();
    return json({ requests: results });
  }
  if (m === "POST" && path === "/vault/exports") { need("vault.export"); return json(await vault.requestUnmaskedExport(env, me, (await body(request)).reason)); }
  const em = path.match(/^\/vault\/exports\/(\d{1,9})\/(approve|download)$/);
  if (em && em[2] === "approve" && m === "POST") { need("vault.approve"); fresh(); return json(await vault.approveExport(env, me, em[1])); }
  if (em && em[2] === "download" && m === "POST") { need("vault.export"); fresh(); return csv(await vault.downloadUnmasked(env, me, em[1]), "xv-vault-UNMASKED.csv"); }
  if (m === "GET" && path === "/vault/keys") { need("vault.keys"); return json(await vault.keyStatus(env)); }
  if (m === "POST" && path === "/vault/keys/rewrap") { need("vault.keys"); fresh(); return json(await vault.rewrapAll(env, me)); }
  if (m === "POST" && path === "/vault/keys/recovery") {
    need("vault.keys"); fresh();
    if (me.email !== auth.ownerEmail(env)) return err("Only the owner can see the recovery keys.", 403);
    return json(await vault.recoverySheet(env, me));
  }
  if (m === "GET" && path === "/vault/dsr") { need("vault.shred"); return json({ requests: await vault.listDsr(env) }); }
  if (m === "POST" && path === "/vault/dsr") { need("vault.shred"); return json(await vault.openDsr(env, me, await body(request))); }
  const dm = path.match(/^\/vault\/dsr\/(\d{1,9})\/close$/);
  if (m === "POST" && dm) { need("vault.shred"); return json(await vault.closeDsr(env, me, dm[1], await body(request))); }

  const rm = path.match(/^\/vault\/(acct_[a-f0-9]{24})(?:\/(reveal|shred|retention))?$/);
  if (!rm) return err("Not found.", 404);
  const id = rm[1];
  if (m === "PATCH" && !rm[2]) { need("vault.write"); return json(await vault.updateRecord(env, me, id, await body(request))); }
  if (m === "POST" && rm[2] === "reveal") {
    const b = await body(request);
    if (!auth.can(me.role, "vault.reveal") || !me.fresh) {
      await appendAudit(env, { actor: me.email, actor_role: me.role, action: "REVEAL_DENIED", target: id, field: String(b.field ?? "").slice(0, 30), reason: String(b.reason ?? "").slice(0, 30), ip_hash: me.ip_hash });
    }
    need("vault.reveal");
    fresh();
    return json(await vault.revealField(env, me, id, String(b.field ?? ""), String(b.reason ?? "")));
  }
  if (m === "POST" && rm[2] === "shred") {
    need("vault.shred"); fresh();
    const b = await body(request);
    if (!["LEGAL_COMPLIANCE", "DSR_DELETE"].includes(b.reason)) return err("Shredding needs reason LEGAL_COMPLIANCE or DSR_DELETE.", 400);
    if (b.confirm !== id) return err("Type the account id to confirm.", 400);
    return json(await vault.shredRecord(env, me, id, b.reason));
  }
  if (m === "POST" && rm[2] === "retention") { need("vault.shred"); return json(await vault.setRetention(env, me, id, await body(request))); }
  return err("Not found.", 404);
}

async function opsRoute(request, env, me, path, m, url, need, fresh) {
  const audit = (action, detail) => appendAudit(env, { actor: me.email, actor_role: me.role, action, detail, ip_hash: me.ip_hash });
  if (m === "GET" && path === "/keys") { need("telemetry.read"); return admin.keys(env); }
  if (m === "POST" && path === "/keys/check") { need("ops.manage"); return admin.checkKeys(env); }
  if (m === "POST" && path === "/ai/check") { need("ops.manage"); return adminCheck(env); }
  if (m === "GET" && path === "/ai") { need("telemetry.read"); return adminAi(env, url); }
  if (path.startsWith("/music") || path === "/avatars" || path.startsWith("/renders") || path === "/devices" || path.startsWith("/social")) need("ops.manage");
  if (m === "GET" && path === "/music") return admin.listMusic(env);
  if (m === "POST" && path === "/music") { await audit("MUSIC_CHANGED", "add link"); return admin.addTrack(env, await body(request)); }
  if (m === "POST" && path === "/music/upload") { await audit("MUSIC_CHANGED", "upload"); return admin.uploadTrack(request, env, url); }
  if (m === "POST" && path === "/music/order") return admin.orderTracks(env, await body(request));
  if (m === "GET" && path === "/music/youtube") return admin.youtubeData(env);
  if (m === "PUT" && path === "/music/youtube") { await audit("MUSIC_CHANGED", "youtube picks"); return admin.saveYoutube(env, await body(request)); }
  if (m === "POST" && path === "/music/youtube") { await audit("MUSIC_CHANGED", "youtube add"); return admin.addYoutube(env, await body(request)); }
  if (m === "PUT" && path === "/music/spotify") { await audit("MUSIC_CHANGED", "spotify link"); return admin.setSpotify(env, await body(request)); }
  const tm = path.match(/^\/music\/(\d{1,9})(\/toggle)?$/);
  if (tm && m === "DELETE" && !tm[2]) { await audit("MUSIC_CHANGED", `delete ${tm[1]}`); return admin.deleteTrack(env, Number(tm[1])); }
  if (tm && m === "POST" && tm[2]) return admin.toggleTrack(env, Number(tm[1]));
  if (m === "GET" && path === "/avatars") return admin.avatars(env);
  if (m === "PUT" && path === "/avatars") { await audit("SETTING_CHANGED", "stock avatars"); return admin.saveAvatars(env, await body(request)); }
  if (m === "GET" && path === "/renders") return admin.renders(env);
  if (m === "POST" && path === "/renders") {
    await audit("RENDER_STARTED", "owner console");
    const device = await admin.ensureConsoleDevice(env);
    return admin.startRenderHook(env, device, await body(request));
  }
  const jm = path.match(/^\/renders\/(job_[a-f0-9]{24})$/);
  if (m === "GET" && jm) return admin.renderStatusHook(env, jm[1]);
  if (m === "GET" && path === "/devices") return admin.devices(env);
  if (m === "GET" && path === "/social/accounts") return admin.socialAccounts(env);
  if (m === "GET" && path === "/social/posts") return admin.socialHistory(env);
  if (m === "POST" && path === "/social/post") {
    fresh();
    const r = await admin.socialPost(env, await body(request));
    if (r.status < 300) await audit("SOCIAL_POSTED", "zernio");
    return r;
  }
  if (m === "POST" && path === "/tier") {
    need("admins.manage"); fresh();
    const r = await admin.setTierHook(env, await body(request));
    if (r.status < 300) await audit("SETTING_CHANGED", "device tier");
    return r;
  }
  if (m === "GET" && path === "/ads") return admin.adsHook(env, url);
  if (m === "POST" && path === "/ads/review") { need("ops.manage"); return admin.reviewAdHook(env, await body(request)); }
  return err("Not found.", 404);
}
