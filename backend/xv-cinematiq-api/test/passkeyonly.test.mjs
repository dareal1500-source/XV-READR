import { test } from "node:test";
import assert from "node:assert/strict";
import { testEnv } from "./helpers.mjs";
import { passkeyDirectOptions, passkeyDirectLogin } from "../src/auth.js";
import { listAudit } from "../src/audit.js";

const env0 = () => testEnv({ ADMIN_ORIGIN: "https://x.workers.dev" });
const req = (cookie, ip = "1.1.1.1") => new Request("https://x.workers.dev/admin/api/auth/passkey/direct", { method: "POST", headers: { "cf-connecting-ip": ip, ...(cookie ? { cookie } : {}) } });
const pendingCookie = (res) => res.headers.get("set-cookie").split(";")[0];
const okVerify = async () => ({ verified: true, authenticationInfo: { newCounter: 7 } });
const badVerify = async () => ({ verified: false });

async function setup(env, status = "active") {
  await passkeyDirectOptions(req(), env); // seeds the owner
  env.DB.raw.prepare("UPDATE admin_users SET status = ? WHERE email = ?").run(status, env.OWNER_EMAIL);
  env.DB.raw.prepare("INSERT INTO admin_passkeys (id, email, public_key, counter, transports, device_name, created_at) VALUES ('cred1', ?, 'AAAA', 0, '[]', 'Phone', 1)").run(env.OWNER_EMAIL);
}

test("passkey-only sign-in: the passkey alone starts a session and is audited", async () => {
  const env = env0(); await setup(env);
  const opt = await passkeyDirectOptions(req(), env);
  const body = await opt.json();
  assert.ok(body.options.challenge);
  assert.equal(body.options.allowCredentials?.length ?? 0, 0); // any passkey on the device
  const res = await passkeyDirectLogin(req(pendingCookie(opt)), env, { response: { id: "cred1" } }, okVerify);
  assert.equal(res.status, 200);
  assert.match(res.headers.get("set-cookie"), /__Host-/);
  assert.equal(env.DB.raw.prepare("SELECT counter FROM admin_passkeys WHERE id = 'cred1'").get().counter, 7);
  assert.ok((await listAudit(env, { action: "LOGIN" })).length >= 1);
  // the challenge can't be reused
  const again = await passkeyDirectLogin(req(pendingCookie(opt)), env, { response: { id: "cred1" } }, okVerify);
  assert.equal(again.status, 401);
});

test("passkey-only sign-in refuses unknown passkeys, failed checks and disabled admins", async () => {
  const env = env0(); await setup(env);
  let opt = await passkeyDirectOptions(req(), env);
  assert.equal((await passkeyDirectLogin(req(pendingCookie(opt)), env, { response: { id: "nope" } }, okVerify)).status, 401);
  opt = await passkeyDirectOptions(req(), env);
  assert.equal((await passkeyDirectLogin(req(pendingCookie(opt)), env, { response: { id: "cred1" } }, badVerify)).status, 401);
  assert.equal((await passkeyDirectLogin(req(null), env, { response: { id: "cred1" } }, okVerify)).status, 401);
  const env2 = env0(); await setup(env2, "disabled");
  opt = await passkeyDirectOptions(req(), env2);
  assert.equal((await passkeyDirectLogin(req(pendingCookie(opt)), env2, { response: { id: "cred1" } }, okVerify)).status, 401);
  assert.ok((await listAudit(env, { action: "LOGIN_FAILED" })).length >= 2);
});

test("passkey-only sign-in is rate limited after repeated failures", async () => {
  const env = env0(); await setup(env);
  for (let i = 0; i < 10; i++) {
    const opt = await passkeyDirectOptions(req(null, "9.9.9.9"), env);
    await passkeyDirectLogin(req(pendingCookie(opt), "9.9.9.9"), env, { response: { id: "nope" } }, okVerify);
  }
  assert.equal((await passkeyDirectOptions(req(null, "9.9.9.9"), env)).status, 429);
});
