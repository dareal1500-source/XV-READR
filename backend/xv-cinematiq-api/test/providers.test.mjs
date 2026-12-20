import { test } from "node:test";
import assert from "node:assert/strict";
import {
  keyStatus, directRenderReady, heygenVideoBody, mapHeygenStatus, heygenStatus, directRender, buildZernioPost,
  zernioPost, explain, checkEleven, AI_LABEL,
} from "../src/providers.js";
import { sniffAudio, validateTrack, validateOrder } from "../src/music.js";

const env = { ELEVENLABS_API_KEY: "el-k", HEYGEN_API_KEY: "hg-k", ZERNIO_API_KEY: "z-k" };
const resJson = (obj, status = 200) => new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json" } });

test("key status never leaks values and spots placeholders", () => {
  const s = keyStatus({ ...env, ANTHROPIC_API_KEY: "YOUR_KEY" });
  assert.equal(s.find((k) => k.name === "ANTHROPIC_API_KEY").set, false);
  assert.equal(s.find((k) => k.name === "HEYGEN_API_KEY").set, true);
  assert.ok(!JSON.stringify(s).includes("hg-k"));
  assert.equal(directRenderReady(env), true);
  assert.equal(directRenderReady({ HEYGEN_API_KEY: "x" }), false);
});

test("HeyGen body: vertical, captioned, audio-driven, photo avatars supported", () => {
  const b = heygenVideoBody({ avatar_id: "abc12345", avatar_type: "avatar", audio_asset_id: "as1", title: "T" });
  assert.deepEqual(b.dimension, { width: 1080, height: 1920 });
  assert.equal(b.caption, true);
  assert.deepEqual(b.video_inputs[0].voice, { type: "audio", audio_asset_id: "as1" });
  assert.equal(b.video_inputs[0].character.avatar_id, "abc12345");
  const p = heygenVideoBody({ avatar_id: "abc12345", avatar_type: "talking_photo", audio_asset_id: "as1", title: "T" });
  assert.deepEqual(p.video_inputs[0].character, { type: "talking_photo", talking_photo_id: "abc12345" });
});

test("HeyGen statuses map to app statuses; ready needs a URL", async () => {
  assert.equal(mapHeygenStatus("pending"), "queued");
  assert.equal(mapHeygenStatus("processing"), "rendering");
  assert.equal(mapHeygenStatus("completed"), "ready");
  assert.equal(mapHeygenStatus("failed"), "failed");
  const f1 = async () => resJson({ data: { status: "completed", video_url: "https://v/x.mp4", video_url_caption: "https://v/xc.mp4" } });
  assert.deepEqual(await heygenStatus(env, f1, "vid"), { status: "ready", url: "https://v/xc.mp4", error: null });
  const f2 = async () => resJson({ data: { status: "completed" } });
  assert.equal((await heygenStatus(env, f2, "vid")).status, "rendering");
});

test("direct render: ElevenLabs voice, HeyGen upload, then generate (retrying as photo avatar)", async () => {
  const calls = [];
  const f = async (url, opts = {}) => {
    calls.push([url, opts.headers]);
    if (url.includes("text-to-speech/yEf9")) return new Response(new Uint8Array(5000), { status: 200 });
    if (url.endsWith("/v1/asset")) return resJson({ data: { id: "asset1" } });
    if (url.endsWith("/v2/video/generate")) {
      const body = JSON.parse(opts.body);
      if (body.video_inputs[0].character.type === "avatar") return resJson({ error: { message: "avatar not found" } }, 400);
      return resJson({ data: { video_id: "vid42" } });
    }
    return resJson({}, 404);
  };
  const id = await directRender(env, f, { voice_id: "yEf9bHTYZwVmU2tKh8yS", script: "Hello world script", avatar_id: "c97bea51ec034a28a7ac347f83996373", avatar_type: "avatar", title: "T" });
  assert.equal(id, "vid42");
  assert.equal(calls[0][1]["xi-api-key"], "el-k");
  assert.equal(calls[1][1]["x-api-key"], "hg-k");
});

test("provider errors read in plain words", () => {
  assert.match(explain("HeyGen", 401, "x"), /refused the key/);
  assert.match(explain("ElevenLabs", 400, "quota_exceeded"), /out of credits/);
  assert.match(explain("Zernio", 429, ""), /busy/);
});

test("ElevenLabs check reports characters left", async () => {
  const r = await checkEleven(env, async () => resJson({ tier: "creator", character_limit: 100000, character_count: 2500 }));
  assert.deepEqual(r, { ok: true, plan: "creator", characters_left: 97500 });
  assert.equal((await checkEleven({}, async () => resJson({}))).ok, false);
});

test("Zernio post: AI label, account platforms, schedule in Central time", () => {
  const accounts = [{ id: "a1", platform: "tiktok", name: "x" }, { id: "a2", platform: "instagram", name: "y" }];
  const v = buildZernioPost({ video_url: "https://v/x.mp4", caption: "New drop", account_ids: ["a1", "a2"] }, accounts);
  assert.equal(v.ok, true);
  assert.ok(v.body.content.endsWith(AI_LABEL));
  assert.equal(v.body.publishNow, true);
  assert.deepEqual(v.body.platforms, [{ platform: "tiktok", accountId: "a1" }, { platform: "instagram", accountId: "a2" }]);
  const s = buildZernioPost({ video_url: "https://v/x.mp4", caption: "c Made with AI", account_ids: ["a1"], schedule_at: "2026-12-31T19:00" }, accounts);
  assert.equal(s.body.scheduledFor, "2026-12-31T19:00:00");
  assert.equal(s.body.timezone, "America/Chicago");
  assert.equal(s.body.content, "c Made with AI");
  assert.equal(buildZernioPost({ video_url: "http://v/x.mp4", caption: "c", account_ids: ["a1"] }, accounts).ok, false);
  assert.equal(buildZernioPost({ video_url: "https://v/x.mp4", caption: "c", account_ids: ["zz"] }, accounts).ok, false);
  assert.equal(buildZernioPost({ video_url: "https://v/x.mp4", caption: "", account_ids: ["a1"] }, accounts).ok, false);
});

test("Zernio post sends the idempotency key and treats a duplicate as done", async () => {
  let seen;
  const f = async (url, opts) => { seen = opts.headers; return resJson({ error: "duplicate" }, 409); };
  const out = await zernioPost(env, f, { content: "c" }, "key-1234567890abcdef");
  assert.equal(seen["idempotency-key"], "key-1234567890abcdef");
  assert.equal(seen.authorization, "Bearer z-k");
  assert.equal(out.status, "duplicate");
});

test("audio sniffing accepts MP3 and M4A, refuses WAV and junk", () => {
  assert.equal(sniffAudio(new Uint8Array([0x49, 0x44, 0x33, 4, 0, 0, 0, 0, 0, 0, 0, 0])), "mp3");
  assert.equal(sniffAudio(new Uint8Array([0xff, 0xfb, 0x90, 0, 0, 0, 0, 0, 0, 0, 0, 0])), "mp3");
  assert.equal(sniffAudio(new Uint8Array([0, 0, 0, 0x20, 0x66, 0x74, 0x79, 0x70, 0x4d, 0x34, 0x41, 0x20])), "m4a");
  assert.equal(sniffAudio(new TextEncoder().encode("RIFF....WAVEfmt ")), null);
  assert.equal(sniffAudio(new Uint8Array(4)), null);
});

test("track links must be https on XV media or Shopify and be MP3/M4A", () => {
  assert.equal(validateTrack({ title: "Walk Alone", url: "https://xv-media.xvindustries.workers.dev/m/mus-ab.mp3" }).ok, true);
  assert.equal(validateTrack({ title: "x", url: "https://evil.example/a.mp3" }).ok, false);
  assert.equal(validateTrack({ title: "x", url: "http://cdn.shopify.com/a.mp3" }).ok, false);
  assert.equal(validateTrack({ title: "x", url: "https://cdn.shopify.com/a.wav" }).ok, false);
  assert.equal(validateTrack({ title: " ", url: "https://cdn.shopify.com/a.mp3" }).ok, false);
});

test("reorder needs every id exactly once", () => {
  assert.equal(validateOrder([3, 1, 2], [1, 2, 3]).ok, true);
  assert.equal(validateOrder([1, 1, 2], [1, 2, 3]).ok, false);
  assert.equal(validateOrder([1, 2], [1, 2, 3]).ok, false);
});
