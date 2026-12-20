import { test } from "node:test";
import assert from "node:assert/strict";
import { testEnv, SUPER } from "./helpers.mjs";
import { appendAudit, verifyChain, anomalies, listAudit } from "../src/audit.js";
import * as vault from "../src/vault.js";
import * as ops from "../src/ops.js";
import { redactPii } from "../src/pii.js";
import { verifyGoogleToken, resetGoogleKeyCache, can, b64url } from "../src/auth.js";
import { buildChatRequest, aiConfig, validateMemory, buildSkillRequest } from "../src/lilxv.js";

const person = { full_name: "Jane Doe", street_address: "123 Main St", city_state_zip: "Tulsa, OK 74103", date_of_birth: "1990-04-12", email: "Jane.Doe@Gmail.com", ssn: "123-45-6789" };

test("audit ledger chains rows and refuses edits and deletes", async () => {
  const env = testEnv();
  await appendAudit(env, { actor: "a", action: "LOGIN" });
  await appendAudit(env, { actor: "a", action: "REVEAL", target: "acct_x", field: "ssn", reason: "KYC_REVIEW" });
  assert.deepEqual((await verifyChain(env)).ok, true);
  assert.throws(() => env.DB.raw.exec("UPDATE audit_log SET actor = 'evil' WHERE seq = 1"), /append-only/);
  assert.throws(() => env.DB.raw.exec("DELETE FROM audit_log WHERE seq = 1"), /append-only/);
  await assert.rejects(appendAudit(env, { actor: "a", action: "MADE_UP" }), /unknown audit action/);
});

test("audit verify catches a row tampered outside the Worker", async () => {
  const env = testEnv();
  for (let i = 0; i < 3; i++) await appendAudit(env, { actor: "a", action: "LOGIN" });
  env.DB.raw.exec("DROP TRIGGER audit_log_no_update; UPDATE audit_log SET actor = 'evil' WHERE seq = 2;");
  const v = await verifyChain(env);
  assert.equal(v.ok, false);
  assert.equal(v.broken_at, 2);
});

test("vault stores only ciphertext and masks; reveal decrypts one field and is audited", async () => {
  const env = testEnv();
  const rec = await vault.createRecord(env, SUPER, person);
  assert.equal(rec.full_name, "J*** D***");
  assert.equal(rec.street_address, "••• Main St");
  assert.equal(rec.city_state_zip, "•••, OK •••••");
  assert.equal(rec.date_of_birth, "**/**/1990");
  assert.equal(rec.email, "j***@gmail.com");
  assert.equal(rec.ssn, "***-**-6789");
  const row = env.VAULT.raw.prepare("SELECT * FROM vault_records").get();
  const dump = JSON.stringify(row);
  for (const secret of ["Jane", "123 Main", "1990-04-12", "jane.doe", "123456789", "74103"]) assert.ok(!dump.toLowerCase().includes(secret.toLowerCase()), `leaked ${secret}`);
  const r = await vault.revealField(env, SUPER, rec.account_id, "ssn", "KYC_REVIEW");
  assert.equal(r.value, "123456789");
  assert.equal(r.expires_in, 30);
  assert.equal((await vault.revealField(env, SUPER, rec.account_id, "email", "SUPPORT_DISPUTE")).value, "jane.doe@gmail.com");
  const log = await listAudit(env, { action: "REVEAL" });
  assert.equal(log.length, 2);
  assert.ok(!JSON.stringify(log).includes("123456789"));
  await assert.rejects(vault.revealField(env, SUPER, rec.account_id, "ssn", "CURIOUS"), /reason/);
});

test("vault ciphertext is bound to its record and field (swapping fails)", async () => {
  const env = testEnv();
  const a = await vault.createRecord(env, SUPER, person);
  const b = await vault.createRecord(env, SUPER, { ...person, email: "other@x.com", ssn: "234-56-7890" });
  const ra = env.VAULT.raw.prepare("SELECT c_ssn FROM vault_records WHERE account_id = ?").get(a.account_id);
  env.VAULT.raw.prepare("UPDATE vault_records SET c_email = ? WHERE account_id = ?").run(ra.c_ssn, a.account_id);
  await assert.rejects(vault.revealField(env, SUPER, a.account_id, "email", "KYC_REVIEW"));
  assert.equal((await vault.revealField(env, SUPER, b.account_id, "ssn", "KYC_REVIEW")).value, "234567890");
});

test("vault search uses blind indexes only, and blocks duplicates", async () => {
  const env = testEnv();
  const rec = await vault.createRecord(env, SUPER, person);
  assert.equal((await vault.searchRecords(env, SUPER, { q: "jane.doe@gmail.com" }))[0].account_id, rec.account_id);
  assert.equal((await vault.searchRecords(env, SUPER, { q: "6789" })).length, 1);
  assert.equal((await vault.searchRecords(env, SUPER, { q: "1234" })).length, 0);
  await assert.rejects(vault.searchRecords(env, SUPER, { q: "Jane" }), /Search by/);
  await assert.rejects(vault.createRecord(env, SUPER, person), /already exists/);
});

test("vault validation refuses bad SSNs, dates and extra fields", async () => {
  const env = testEnv();
  await assert.rejects(vault.createRecord(env, SUPER, { ...person, ssn: "000-12-3456" }), /SSN/);
  await assert.rejects(vault.createRecord(env, SUPER, { ...person, ssn: "666-12-3456" }), /SSN/);
  await assert.rejects(vault.createRecord(env, SUPER, { ...person, date_of_birth: "2999-01-01" }), /past date/);
  await assert.rejects(vault.createRecord(env, SUPER, { ...person, date_of_birth: "1990-02-30" }), /past date/);
  await assert.rejects(vault.createRecord(env, SUPER, { ...person, note: "x" }));
});

test("update re-encrypts only changed fields; crypto-shred destroys the key", async () => {
  const env = testEnv();
  const rec = await vault.createRecord(env, SUPER, person);
  const up = await vault.updateRecord(env, SUPER, rec.account_id, { street_address: "9 Elm Ave" });
  assert.equal(up.street_address, "••• Elm Ave");
  assert.equal((await vault.revealField(env, SUPER, rec.account_id, "street_address", "KYC_REVIEW")).value, "9 Elm Ave");
  await vault.setRetention(env, SUPER, rec.account_id, { legal_hold: true });
  await assert.rejects(vault.shredRecord(env, SUPER, rec.account_id, "LEGAL_COMPLIANCE"), /legal hold/);
  await vault.setRetention(env, SUPER, rec.account_id, { legal_hold: false });
  await vault.shredRecord(env, SUPER, rec.account_id, "LEGAL_COMPLIANCE");
  const row = env.VAULT.raw.prepare("SELECT * FROM vault_records").get();
  assert.equal(row.wrapped_dek, null);
  assert.equal(row.c_ssn, null);
  assert.equal(row.m_ssn, "[shredded]");
  await assert.rejects(vault.revealField(env, SUPER, rec.account_id, "ssn", "KYC_REVIEW"), /shredded/);
});

test("retention sweep shreds expired records but not ones on hold", async () => {
  const env = testEnv();
  const a = await vault.createRecord(env, SUPER, person);
  const b = await vault.createRecord(env, SUPER, { ...person, email: "b@x.com", ssn: "234-56-7890" });
  await vault.setRetention(env, SUPER, a.account_id, { retention_until: "2020-01-01" });
  await vault.setRetention(env, SUPER, b.account_id, { retention_until: "2020-01-01", legal_hold: true });
  assert.equal(await vault.retentionSweep(env), 1);
  assert.equal(env.VAULT.raw.prepare("SELECT status FROM vault_records WHERE account_id = ?").get(a.account_id).status, "shredded");
  assert.equal(env.VAULT.raw.prepare("SELECT status FROM vault_records WHERE account_id = ?").get(b.account_id).status, "active");
});

test("KEK rotation re-wraps data keys and old values still open", async () => {
  const env = testEnv();
  const rec = await vault.createRecord(env, SUPER, person);
  env.VAULT_KEK_V2 = Buffer.from(crypto.getRandomValues(new Uint8Array(32))).toString("base64");
  env.VAULT_KEK_ACTIVE = "2";
  assert.equal((await vault.rewrapAll(env, SUPER)).rewrapped, 1);
  delete env.VAULT_KEK_V1;
  assert.equal((await vault.revealField(env, SUPER, rec.account_id, "ssn", "KYC_REVIEW")).value, "123456789");
  const ks = await vault.keyStatus(env);
  assert.deepEqual(ks.records_by_version, { v2: 1 });
});

test("unmasked export needs a second admin and works once", async () => {
  const env = testEnv();
  await vault.createRecord(env, SUPER, person);
  const req = await vault.requestUnmaskedExport(env, SUPER, "LEGAL_COMPLIANCE");
  await assert.rejects(vault.approveExport(env, SUPER, req.id), /different admin/);
  const other = { email: "comp@example.com", role: "COMPLIANCE_OFFICER", ip_hash: "x" };
  await vault.approveExport(env, other, req.id);
  const csv = await vault.downloadUnmasked(env, SUPER, req.id);
  assert.ok(csv.includes("123456789"));
  await assert.rejects(vault.downloadUnmasked(env, SUPER, req.id), /isn't approved/);
  const masked = await vault.exportMasked(env, SUPER);
  assert.ok(!masked.includes("123456789") && masked.includes("***-**-6789"));
});

test("CSV export defuses spreadsheet formulas", () => {
  assert.equal(vault.toCsv([{ a: "=HYPERLINK(1)" }], ["a"]), "a\n'=HYPERLINK(1)");
});

test("PII airgap strips SSNs, cards, emails, phones, birth dates and street addresses", () => {
  const t = "My SSN is 123-45-6789, card 4111 1111 1111 1111, email me at jane@x.com or call (405) 555-1234. I was born on 04/12/1990 and live at 123 Main St Apt 4.";
  const r = redactPii(t);
  for (const bad of ["123-45-6789", "4111", "jane@x.com", "555-1234", "04/12/1990", "123 Main St"]) assert.ok(!r.includes(bad), bad);
  assert.ok(r.includes("[SSN]") && r.includes("[CARD]") && r.includes("[EMAIL]") && r.includes("[PHONE]") && r.includes("[DOB]") && r.includes("[ADDRESS]"));
  assert.equal(redactPii("Drop is Dec 31 at 7 PM, 3 videos, 1080x1920."), "Drop is Dec 31 at 7 PM, 3 videos, 1080x1920.");
});

test("Lil XV requests and memory never carry PII", () => {
  const cfg = aiConfig("LITE_FREE", false);
  const r = buildChatRequest({ messages: [{ role: "user", content: "write a bio, my email is a@b.co and ssn 123-45-6789" }], pins: ["I live at 77 Oak Street"], summary: "phone 405-555-0000" }, cfg);
  const text = JSON.stringify(r.params);
  assert.ok(!text.includes("a@b.co") && !text.includes("123-45-6789") && !text.includes("77 Oak Street") && !text.includes("405-555-0000"));
  const m = validateMemory({ pins: ["ssn 123-45-6789"], summary: "a@b.co" });
  assert.ok(!JSON.stringify(m).includes("123-45-6789") && !JSON.stringify(m).includes("a@b.co"));
  const s = buildSkillRequest("hooks", { topic: "my email a@b.co new drop" }, cfg, { tier: "LITE_FREE", isOwner: false });
  assert.ok(!JSON.stringify(s.params.messages).includes("a@b.co"));
});

test("Google sign-in token: real signature, audience, expiry and verified email", async () => {
  const kp = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" }, true, ["sign", "verify"]);
  const jwk = { ...(await crypto.subtle.exportKey("jwk", kp.publicKey)), kid: "k1", alg: "RS256", use: "sig" };
  const f = async () => new Response(JSON.stringify({ keys: [jwk] }));
  const make = async (claims, kid = "k1") => {
    const h = b64url(new TextEncoder().encode(JSON.stringify({ alg: "RS256", kid })));
    const c = b64url(new TextEncoder().encode(JSON.stringify(claims)));
    const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", kp.privateKey, new TextEncoder().encode(`${h}.${c}`)));
    return `${h}.${c}.${b64url(sig)}`;
  };
  const good = { iss: "https://accounts.google.com", aud: "cid", exp: Math.floor(Date.now() / 1000) + 600, email: "Owner@Example.com", email_verified: true };
  resetGoogleKeyCache();
  assert.equal(await verifyGoogleToken(await make(good), "cid", f), "owner@example.com");
  await assert.rejects(verifyGoogleToken(await make({ ...good, aud: "other" }), "cid", f));
  await assert.rejects(verifyGoogleToken(await make({ ...good, exp: 1 }), "cid", f), /expired/);
  await assert.rejects(verifyGoogleToken(await make({ ...good, email_verified: false }), "cid", f), /verified/);
  const t = await make(good);
  await assert.rejects(verifyGoogleToken(t.slice(0, -4) + "AAAA", "cid", f));
});

test("roles: support can't reveal, auditors only read the ledger", () => {
  assert.equal(can("SUPPORT_OPS", "vault.reveal"), false);
  assert.equal(can("SUPPORT_OPS", "vault.read"), true);
  assert.equal(can("COMPLIANCE_OFFICER", "vault.reveal"), true);
  assert.equal(can("COMPLIANCE_OFFICER", "admins.manage"), false);
  assert.equal(can("READONLY_AUDITOR", "vault.read"), false);
  assert.equal(can("READONLY_AUDITOR", "audit.read"), true);
  assert.equal(can("SUPER_ADMIN", "launch.manage"), true);
});

test("public launch needs the typed words; switches are audited", async () => {
  const env = testEnv();
  await assert.rejects(ops.flipSwitch(env, SUPER, "public_launch", true, "yes"), /GO LIVE/);
  assert.equal((await ops.flipSwitch(env, SUPER, "public_launch", true, "GO LIVE")).public_launch, true);
  assert.equal((await ops.flipSwitch(env, SUPER, "ai_kill", true)).ai_kill, true);
  assert.equal((await listAudit(env, { action: "PUBLIC_LAUNCH_ON" })).length, 1);
});

test("waitlist emails are encrypted, masked and deduplicated", async () => {
  const env = testEnv();
  const a = await ops.addWaitlist(env, { email: "Fan@Example.com", name: "Big Fan" }, SUPER);
  assert.equal((await ops.addWaitlist(env, { email: "fan@example.com" }, SUPER)).duplicate, true);
  const row = env.DB.raw.prepare("SELECT * FROM waitlist").get();
  assert.ok(!JSON.stringify(row).toLowerCase().includes("fan@example.com"));
  assert.equal(row.email_mask, "f***@example.com");
  assert.deepEqual(await ops.waitlistEmails(env, SUPER, "LEGAL_COMPLIANCE"), ["fan@example.com"]);
  assert.ok(!(await ops.exportWaitlist(env, SUPER)).includes("fan@example.com"));
  assert.equal((await ops.markInvited(env, SUPER, a.id)).counts.invited, 1);
});

test("partner desk: deals validate and term sheets are marked non-binding", async () => {
  const env = testEnv();
  const deals = await ops.saveDeal(env, SUPER, null, { partner: "Anthropic", stage: "sent", term_months: 36, offer: "Enterprise access for 36 months", ask: "API keys for Lil XV", tools: ["Claude Code"] });
  assert.equal(deals[0].partner, "Anthropic");
  await assert.rejects(ops.saveDeal(env, SUPER, null, { partner: "A", stage: "won" }));
  const ts = ops.termSheet(deals[0], { name: "XV Industries LLC", email: null });
  assert.match(ts.note, /Not an offer or a contract/);
  assert.equal(ts.term_months, 36);
});

test("anomaly rules flag bursts of reveals", async () => {
  const env = testEnv();
  for (let i = 0; i < 5; i++) await appendAudit(env, { actor: "x@y.com", action: "REVEAL" });
  assert.equal((await anomalies(env))[0].level, "high");
});
