import { test } from "node:test";
import assert from "node:assert/strict";
import {
  validateRender, mapStatus, isLaunched, isFinal, STOCK_VOICES, STOCK_AVATARS, OWNER_VOICE, OWNER_AVATAR,
} from "../src/logic.js";

const script = "This is a real script for a short video.";

test("launch gate opens at midnight Central on Dec 31", () => {
  assert.equal(isLaunched("2026-12-31", new Date("2026-12-31T05:59:59Z")), false);
  assert.equal(isLaunched("2026-12-31", new Date("2026-12-31T06:00:00Z")), true);
});

test("customers get stock voice and avatar by default", () => {
  const v = validateRender({ title: "Ep 1", script }, { tier: "LITE_FREE", isOwner: false });
  assert.equal(v.ok, true);
  assert.equal(v.job.voice_id, STOCK_VOICES[0].id);
  assert.equal(v.job.avatar_id, STOCK_AVATARS[0].id);
});

test("customers cannot use the owner's voice clone or avatar", () => {
  assert.equal(validateRender({ title: "x", script, voice_id: OWNER_VOICE }, { tier: "ENTERPRISE_2500", isOwner: false }).ok, false);
  assert.equal(validateRender({ title: "x", script, avatar_id: OWNER_AVATAR }, { tier: "ENTERPRISE_2500", isOwner: false }).ok, false);
});

test("owner defaults to own avatar and voice", () => {
  const v = validateRender({ title: "Intro", script }, { tier: "LITE_FREE", isOwner: true });
  assert.equal(v.job.voice_id, OWNER_VOICE);
  assert.equal(v.job.avatar_id, OWNER_AVATAR);
});

test("script length is capped by tier", () => {
  const long = "a".repeat(700);
  assert.equal(validateRender({ title: "x", script: long }, { tier: "LITE_FREE", isOwner: false }).ok, false);
  assert.equal(validateRender({ title: "x", script: long }, { tier: "CREATOR_SUPREME_500", isOwner: false }).ok, true);
});

test("rejects empty title, short script and bad IDs", () => {
  assert.equal(validateRender({ title: "", script }, { tier: "LITE_FREE", isOwner: false }).ok, false);
  assert.equal(validateRender({ title: "x", script: "short" }, { tier: "LITE_FREE", isOwner: false }).ok, false);
  assert.equal(validateRender({ title: "x", script, voice_id: "../../etc" }, { tier: "LITE_FREE", isOwner: true }).ok, false);
  assert.equal(validateRender(null, { tier: "LITE_FREE", isOwner: false }).ok, false);
});

test("maps Airtable statuses", () => {
  assert.equal(mapStatus("Render"), "queued");
  assert.equal(mapStatus("Processing"), "rendering");
  assert.equal(mapStatus("Ready_For_Distribution"), "ready");
  assert.equal(mapStatus("Render_Failed"), "failed");
  assert.equal(isFinal("ready"), true);
  assert.equal(isFinal("queued"), false);
});
