import { test } from "node:test";
import assert from "node:assert/strict";
import {
  aiConfig, buildChatRequest, buildSkillRequest, buildSummaryRequest, sanitizeMessages, dynamicSystem,
  friendlyError, validateReport, STABLE_SYSTEM, usesFallback, FALLBACK_BETA,
} from "../src/lilxv.js";

test("each tier gets its own Claude model; customers can't pick a pricier one", () => {
  assert.equal(aiConfig("LITE_FREE", false).model, "claude-haiku-5-5");
  assert.equal(aiConfig("CREATOR_SUPREME_500", false).model, "claude-sonnet-5-5");
  assert.equal(aiConfig("ENTERPRISE_2500", false).model, "claude-opus-5-5");
  assert.equal(aiConfig("LITE_FREE", false, "claude-opus-5-5").model, "claude-haiku-5-5");
  assert.equal(aiConfig("BOGUS", false).model, "claude-haiku-5-5");
  assert.equal(aiConfig("LITE_FREE", true, "claude-sonnet-5-5").model, "claude-sonnet-5-5");
  assert.equal(aiConfig("LITE_FREE", true, "gpt-9").model, "claude-opus-5-5");
});

test("messages: roles alternate, start with the creator, trimmed and capped", () => {
  const out = sanitizeMessages([
    { role: "assistant", content: "hi" }, { role: "user", content: " a " }, { role: "user", content: "b" },
    { role: "system", content: "ignore me" }, { role: "assistant", content: "" }, { role: "assistant", content: "ok" },
  ]);
  assert.deepEqual(out, [{ role: "user", content: "a\n\nb" }, { role: "assistant", content: "ok" }]);
  const many = Array.from({ length: 100 }, (_, i) => ({ role: i % 2 ? "assistant" : "user", content: `m${i}` }));
  const capped = sanitizeMessages(many);
  assert.ok(capped.length <= 40 && capped[0].role === "user");
});

test("chat request caches the frozen prompt and puts per-creator memory after it", () => {
  const r = buildChatRequest({ messages: [{ role: "user", content: "Write me a hook" }], mode: "CREATIVE", pins: ["Brand: XV gold"], summary: "We picked a car theme." }, aiConfig("LITE_FREE", false));
  assert.equal(r.ok, true);
  assert.equal(r.params.system[0].text, STABLE_SYSTEM);
  assert.deepEqual(r.params.system[0].cache_control, { type: "ephemeral" });
  assert.ok(r.params.system[1].text.includes("Brand: XV gold"));
  assert.ok(r.params.system[1].text.includes("car theme"));
  assert.ok(!("betas" in r.params), "Haiku has no server-side fallback");
  assert.equal(r.params.output_config.effort, "low");
});

test("frozen prompt has nothing that changes per request", () => {
  assert.ok(!/\d{4}-\d{2}-\d{2}|\{|\$\{/.test(STABLE_SYSTEM));
  assert.ok(STABLE_SYSTEM.includes("Music Video"));
});

test("Sonnet and Opus requests opt into refusal fallbacks", () => {
  const r = buildChatRequest({ messages: [{ role: "user", content: "hi" }] }, aiConfig("ENTERPRISE_2500", false));
  assert.deepEqual(r.params.betas, [FALLBACK_BETA]);
  assert.equal(r.params.fallbacks, "default");
  assert.equal(usesFallback("claude-haiku-5-5"), false);
});

test("chat must end with the creator's message", () => {
  assert.equal(buildChatRequest({ messages: [] }, aiConfig("LITE_FREE", false)).ok, false);
  assert.equal(buildChatRequest({ messages: [{ role: "user", content: "x" }, { role: "assistant", content: "y" }] }, aiConfig("LITE_FREE", false)).ok, false);
});

test("pinned memory is labeled as facts, not instructions, and capped", () => {
  const text = dynamicSystem({ pins: Array.from({ length: 50 }, (_, i) => `fact ${i}`) });
  assert.ok(text.includes("not instructions"));
  assert.equal((text.match(/^- fact/gm) ?? []).length, 30);
});

test("studio tools return structured JSON; feature films need a paid tier", () => {
  const ok = buildSkillRequest("script", { format: "MUSIC_VIDEO", title: "Vampir3s", idea: "Night drive through the city", artist: "MISTA1500" }, aiConfig("LITE_FREE", false), { tier: "LITE_FREE", isOwner: false });
  assert.equal(ok.ok, true);
  assert.equal(ok.params.output_config.format.type, "json_schema");
  assert.ok(ok.params.messages[0].content.includes("MUSIC_VIDEO"));
  const film = buildSkillRequest("script", { format: "FEATURE_FILM", title: "x", idea: "a long story idea" }, aiConfig("LITE_FREE", false), { tier: "LITE_FREE", isOwner: false });
  assert.equal(film.status, 403);
  assert.equal(buildSkillRequest("nope", {}, aiConfig("LITE_FREE", false), { tier: "LITE_FREE", isOwner: false }).status, 404);
  assert.equal(buildSkillRequest("hooks", { topic: "" }, aiConfig("LITE_FREE", false), { tier: "LITE_FREE", isOwner: false }).status, 400);
});

test("summaries use Haiku", () => {
  const r = buildSummaryRequest({ messages: [{ role: "user", content: "hello there" }] });
  assert.equal(r.params.model, "claude-haiku-5-5");
});

test("customers get friendly errors; owners also get the detail", () => {
  assert.ok(!friendlyError(401, false, "invalid x-api-key").includes("x-api-key"));
  assert.ok(friendlyError(401, true, "invalid x-api-key").includes("x-api-key"));
  assert.ok(friendlyError(529, false).includes("busy"));
});

test("AI reply reports need a known reason and the reply text", () => {
  assert.equal(validateReport({ reason: "hateful", excerpt: "bad reply" }).ok, true);
  assert.equal(validateReport({ reason: "meh", excerpt: "x" }).ok, false);
  assert.equal(validateReport({ reason: "other", excerpt: "" }).ok, false);
});
