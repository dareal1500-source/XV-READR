import { test } from "node:test";
import assert from "node:assert/strict";
import {
  validateRender, mapStatus, isLaunched, isFinal, STOCK_VOICES, OWNER_VOICE, OWNER_AVATAR, MARC_AVATARS, validateStockAvatars,
} from "../src/logic.js";

const STOCK = [{ id: "Abigail_expressive_2024112501", name: "Abigail", type: "avatar" }];
const lite = { tier: "LITE_FREE", isOwner: false, stockAvatars: STOCK };

const script = "This is a real script for a short video.";

test("launch gate opens at midnight Central on Dec 31", () => {
  assert.equal(isLaunched("2026-12-31", new Date("2026-12-31T05:59:59Z")), false);
  assert.equal(isLaunched("2026-12-31", new Date("2026-12-31T06:00:00Z")), true);
});

test("customers get stock voice and avatar by default", () => {
  const v = validateRender({ title: "Ep 1", script }, lite);
  assert.equal(v.ok, true);
  assert.equal(v.job.voice_id, STOCK_VOICES[0].id);
  assert.equal(v.job.avatar_id, STOCK[0].id);
});

test("customers cannot use the owner's voice clone or avatar", () => {
  const ent = { tier: "ENTERPRISE_2500", isOwner: false, stockAvatars: STOCK };
  assert.equal(validateRender({ title: "x", script, voice_id: OWNER_VOICE }, ent).ok, false);
  for (const id of MARC_AVATARS) assert.equal(validateRender({ title: "x", script, avatar_id: id }, ent).ok, false);
  // Even if one of Marc's avatars slipped into the stock list, customers still can't use it.
  const leaked = { ...ent, stockAvatars: [{ id: MARC_AVATARS[0], name: "x", type: "avatar" }] };
  assert.equal(validateRender({ title: "x", script }, leaked).ok, false);
});

test("owner defaults to own avatar and voice", () => {
  const v = validateRender({ title: "Intro", script }, { tier: "LITE_FREE", isOwner: true });
  assert.equal(v.job.voice_id, OWNER_VOICE);
  assert.equal(v.job.avatar_id, OWNER_AVATAR);
});

test("script length is capped by tier", () => {
  const long = "a".repeat(700);
  assert.equal(validateRender({ title: "x", script: long }, lite).ok, false);
  assert.equal(validateRender({ title: "x", script: long }, { ...lite, tier: "CREATOR_SUPREME_500" }).ok, true);
});

test("rejects empty title, short script and bad IDs", () => {
  assert.equal(validateRender({ title: "", script }, lite).ok, false);
  assert.equal(validateRender({ title: "x", script: "short" }, lite).ok, false);
  assert.equal(validateRender({ title: "x", script, voice_id: "../../etc" }, { tier: "LITE_FREE", isOwner: true }).ok, false);
  assert.equal(validateRender(null, lite).ok, false);
});

test("maps Airtable statuses", () => {
  assert.equal(mapStatus("Render"), "queued");
  assert.equal(mapStatus("Processing"), "rendering");
  assert.equal(mapStatus("Ready_For_Distribution"), "ready");
  assert.equal(mapStatus("Render_Failed"), "failed");
  assert.equal(isFinal("ready"), true);
  assert.equal(isFinal("queued"), false);
});

test("customers can't render until the owner picks stock avatars", () => {
  const v = validateRender({ title: "Ep 1", script }, { tier: "LITE_FREE", isOwner: false, stockAvatars: [] });
  assert.equal(v.ok, false);
  assert.match(v.error, /being set up/);
});

test("Marc's avatars only speak with Marc's voice, even for the owner", () => {
  for (const id of MARC_AVATARS) {
    assert.equal(validateRender({ title: "x", script, avatar_id: id, voice_id: STOCK_VOICES[0].id }, { tier: "LITE_FREE", isOwner: true }).ok, false);
    const v = validateRender({ title: "x", script, avatar_id: id }, { tier: "LITE_FREE", isOwner: true });
    assert.equal(v.ok, true);
    assert.equal(v.job.voice_id, OWNER_VOICE);
  }
  const stock = validateRender({ title: "x", script, avatar_id: STOCK[0].id, voice_id: STOCK_VOICES[1].id }, { tier: "LITE_FREE", isOwner: true, stockAvatars: STOCK });
  assert.equal(stock.ok, true);
});

test("stock avatar list refuses Marc's avatars and bad entries", () => {
  assert.equal(validateStockAvatars([{ id: MARC_AVATARS[2], name: "DA ONE5" }]).ok, false);
  assert.equal(validateStockAvatars([{ id: "bad id!", name: "x" }]).ok, false);
  assert.equal(validateStockAvatars(new Array(13).fill({ id: "Abigail_expressive_1", name: "A" })).ok, false);
  const v = validateStockAvatars([{ id: "Abigail_expressive_1", name: " Abigail ", type: "talking_photo" }, { id: "Abigail_expressive_1", name: "dup" }]);
  assert.deepEqual(v.avatars, [{ id: "Abigail_expressive_1", name: "Abigail", type: "talking_photo" }]);
});
