import { test } from "node:test";
import assert from "node:assert/strict";
import { testEnv, SUPER } from "./helpers.mjs";
import * as adp from "../src/adpartners.js";
import { listAudit } from "../src/audit.js";

const req = (ip = "1.2.3.4") => new Request("https://x.workers.dev/v1/partners/signup", { method: "POST", headers: { "cf-connecting-ip": ip } });

test("blended direct price comes from the sponsored packages", () => {
  // (49 + 199 + 799) / (310,000 / 1000) = 3.377...
  assert.equal(adp.blendedCpm(), 3.38);
});

test("forecast splits ad views between direct ads and ad networks", () => {
  const f = adp.forecast({ users: 10000, free_share: 100, ads_per_user_day: 1, direct_fill: 50, direct_cpm: 4, network_fill: 50, network_cpm: 2, growth_pct_month: 0, months: 2 });
  const m1 = f.rows[0];
  assert.equal(m1.ad_views, 300000); // 10k users x 1 a day x 30 days
  assert.equal(m1.direct_views, 150000);
  assert.equal(m1.network_views, 75000); // half of the unsold 150k
  assert.equal(m1.direct_usd, 600);
  assert.equal(m1.network_usd, 150);
  assert.equal(m1.total_usd, 750);
  assert.equal(f.total_usd, 1500);
  assert.equal(f.scenarios.find((s) => s.users === 1000).yearly_usd, 900);
  assert.match(f.note, /not an offer of securities/i);
});

test("forecast grows users month to month and rejects bad input", () => {
  const f = adp.forecast({ users: 1000, growth_pct_month: 100, months: 3 });
  assert.deepEqual(f.rows.map((r) => r.users), [1000, 2000, 4000]);
  assert.throws(() => adp.forecast({ users: -5 }), /./);
  assert.throws(() => adp.forecast({ users: 10, surprise: 1 }), /./);
  const s = adp.investorSummary(f);
  assert.match(s, /Month 1/);
  assert.match(s, /Not an offer of securities/);
});

test("pipeline stores contact emails encrypted, with a mask, and audits changes", async () => {
  const env = testEnv();
  const r = await adp.addPartner(env, SUPER, { kind: "ad_network", name: "Google AdMob", email: "Rep@Network.com", website: "https://admob.google.com/home/" });
  assert.equal(r.added.duplicate, false);
  const row = env.DB.raw.prepare("SELECT * FROM ad_partners").get();
  assert.ok(!JSON.stringify(row).toLowerCase().includes("rep@network.com"));
  assert.equal(row.contact_mask, "r***@network.com");
  const again = await adp.addPartner(env, SUPER, { kind: "ad_network", name: "AdMob again", email: "rep@network.com" });
  assert.equal(again.added.duplicate, true);
  const list = await adp.updatePartner(env, SUPER, r.added.id, { stage: "onboarding", next_step: "Add the app" });
  assert.equal(list.partners[0].stage, "onboarding");
  assert.equal(list.counts.ad_network.onboarding, 1);
  assert.equal((await adp.partnerContact(env, SUPER, r.added.id)).email, "rep@network.com");
  const log = await listAudit(env, {});
  assert.ok(log.some((e) => e.action === "AD_PARTNER_ADDED"));
  assert.ok(log.some((e) => e.action === "AD_PARTNER_UPDATED"));
  assert.ok(log.some((e) => e.action === "REVEAL" && e.target === r.added.id));
  assert.ok(!JSON.stringify(log).includes("rep@network.com"));
  await assert.rejects(adp.updatePartner(env, SUPER, r.added.id, { stage: "won" }), /./);
  await assert.rejects(adp.addPartner(env, SUPER, { kind: "investor", name: "X Fund", website: "http://insecure.com" }), /https/);
});

test("public sign-up needs consent, lands as signed_up, and is rate limited", async () => {
  const env = testEnv();
  await assert.rejects(adp.publicSignup(req(), env, { kind: "investor", name: "Pat Capital", email: "pat@cap.com" }), /Tick the box/);
  await assert.rejects(adp.publicSignup(req(), env, { kind: "investor", name: "Pat Capital", consent: true }), /email/i);
  const ok = await adp.publicSignup(req(), env, { kind: "investor", name: "Pat Capital", email: "pat@cap.com", message: "Send the model", consent: true, extra: "ignored" });
  assert.deepEqual(ok, { ok: true, duplicate: false });
  const { partners } = await adp.listPartners(env);
  assert.equal(partners[0].stage, "signed_up");
  assert.equal(partners[0].source, "web");
  assert.equal(partners[0].consent, true);
  assert.equal(partners[0].notes, "Send the model");
  for (let i = 0; i < 3; i++) await adp.publicSignup(req("9.9.9.9"), env, { kind: "promoter", name: `P${i}x`, email: `p${i}@x.com`, consent: true });
  await adp.publicSignup(req("9.9.9.9"), env, { kind: "promoter", name: "P4x", email: "p4@x.com", consent: true });
  await adp.publicSignup(req("9.9.9.9"), env, { kind: "promoter", name: "P5x", email: "p5@x.com", consent: true });
  await assert.rejects(adp.publicSignup(req("9.9.9.9"), env, { kind: "promoter", name: "P6x", email: "p6@x.com", consent: true }), /Too many/);
});

test("draft emails write XV as a partner, never promise returns, and never send", () => {
  for (const kind of adp.PARTNER_KINDS) {
    const d = adp.draftEmail({ kind, name: "Acme", contact_mask: "a***@acme.com" }, { site: "https://x.workers.dev", company_email: "biz@example.com" });
    assert.ok(d.subject.length > 5);
    assert.match(d.body, /Marc Liggins/);
    assert.match(d.note, /never|not|Draft only/i);
    assert.doesNotMatch(d.body, /markup|50%|guarantee|return on/i);
  }
  const inv = adp.draftEmail({ kind: "investor", name: "Acme" }, { site: "https://x.workers.dev" });
  assert.match(inv.body, /not an offer to sell securities/i);
  assert.match(inv.body, /https:\/\/x\.workers\.dev\/partners/);
});

test("ad money counts paid ads only", async () => {
  const env = testEnv();
  const ins = env.DB.raw.prepare("INSERT INTO ads (id, advertiser, email, headline, body, url, package, impressions_bought, impressions_served, clicks, status, view_key_hash, ip_hash, created_at) VALUES (?, 'A', 'a@a.com', 'Headline', 'Body text here', 'https://a.com', ?, ?, ?, ?, ?, 'h', 'i', 1)");
  ins.run("ad_1", "STARTER", 10000, 1000, 20, "active");
  ins.run("ad_2", "PRO", 50000, 0, 0, "pending_review");
  ins.run("ad_3", "MAX", 250000, 0, 0, "pending_payment");
  ins.run("ad_4", "MAX", 250000, 0, 0, "rejected");
  const m = await adp.adMoney(env);
  assert.equal(m.paid_ads, 2);
  assert.equal(m.revenue_usd, 248);
  assert.equal(m.active_ads, 1);
  assert.equal(m.awaiting_review, 1);
  assert.equal(m.click_rate, 2);
});
