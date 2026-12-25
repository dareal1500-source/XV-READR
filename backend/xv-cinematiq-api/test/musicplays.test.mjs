import { test } from "node:test";
import assert from "node:assert/strict";
import { testEnv } from "./helpers.mjs";
import * as admin from "../src/admin.js";

function seed(env) {
  env.DB.raw.prepare("INSERT INTO music_tracks (id, title, url, position, enabled, created_at) VALUES (1, 'Freedom', 'https://xv-media.xvindustries.workers.dev/m/freedom.mp3', 1, 1, 1), (2, 'Off', 'https://xv-media.xvindustries.workers.dev/m/off.mp3', 2, 0, 1)").run();
}
const dev = (id = "dev_a") => ({ id, tier: "LITE_FREE" });

test("plays are counted per song, with muted plays kept separate", async () => {
  const env = testEnv(); seed(env);
  assert.equal((await admin.recordPlay(env, dev(), { track_id: 1, muted: false })).status, 201);
  assert.equal((await (await admin.recordPlay(env, dev(), { track_id: 1 })).json()).reason, "duplicate"); // within 30 s
  env.DB.raw.prepare("UPDATE music_plays SET at = at - 60000").run();
  assert.equal((await admin.recordPlay(env, dev(), { track_id: 1, muted: true })).status, 201);
  assert.equal((await admin.recordPlay(env, dev("dev_b"), { track_id: 1 })).status, 201);
  assert.equal((await admin.recordPlay(env, dev(), { track_id: 2 })).status, 404); // turned off
  assert.equal((await admin.recordPlay(env, dev(), { track_id: "x" })).status, 400);
  const list = await (await admin.listMusic(env)).json();
  const t = list.tracks.find((x) => x.id === 1);
  assert.equal(t.plays, 3); assert.equal(t.audible, 2); assert.equal(t.muted, 1); assert.equal(t.listeners, 2); assert.equal(t.week, 3);
  assert.equal(list.spotify_url, admin.DEFAULT_SPOTIFY);
});

test("each phone is capped at 300 counted plays a day", async () => {
  const env = testEnv(); seed(env);
  const ins = env.DB.raw.prepare("INSERT INTO music_plays (track_id, device_id, muted, day, at) VALUES (1, 'dev_a', 0, '2026-12-25', ?)");
  for (let i = 0; i < 300; i++) ins.run(Date.now() - 60_000 - i);
  assert.equal((await (await admin.recordPlay(env, dev(), { track_id: 1 })).json()).reason, "daily cap");
});

test("the Spotify link must be an open.spotify.com link and shows in the public playlist", async () => {
  const env = testEnv(); seed(env);
  assert.equal((await admin.setSpotify(env, { url: "https://evil.example/x" })).status, 400);
  const ok = await admin.setSpotify(env, { url: "https://open.spotify.com/playlist/0lSHH4SxCWNpMKqtfZDmLu?si=abc" });
  assert.equal((await ok.json()).spotify_url, "https://open.spotify.com/playlist/0lSHH4SxCWNpMKqtfZDmLu");
  const pub = await (await admin.publicPlaylist(env)).json();
  assert.equal(pub.spotify_url, "https://open.spotify.com/playlist/0lSHH4SxCWNpMKqtfZDmLu");
  assert.equal(pub.tracks.length, 1);
});

test("YouTube picker: links parse, only added videos can be picked, picks show in the public playlist", async () => {
  const env = testEnv(); seed(env);
  assert.equal(admin.youtubeId("https://youtu.be/jj1rlJXxNTM?si=x"), "jj1rlJXxNTM");
  assert.equal(admin.youtubeId("https://www.youtube.com/watch?v=jBRIlwIStdI&t=3"), "jBRIlwIStdI");
  assert.equal(admin.youtubeId("https://youtube.com/shorts/zM0haTVe3Ws"), "zM0haTVe3Ws");
  assert.equal(admin.youtubeId("https://evil.com/watch?v=jj1rlJXxNTM"), null);
  const fakeFetch = async () => new Response(JSON.stringify({ title: "MISTA 1500-FREEDOM", author_name: "MISTA1500" }), { status: 200 });
  const added = await (await admin.addYoutube(env, { url: "https://youtu.be/jj1rlJXxNTM" }, fakeFetch)).json();
  assert.equal(added.candidates[0].title, "MISTA 1500-FREEDOM");
  assert.equal((await admin.saveYoutube(env, { picked: ["zzzzzzzzzzz"] })).status, 400);
  assert.equal((await admin.saveYoutube(env, { picked: ["jj1rlJXxNTM"] })).status, 200);
  const pub = await (await admin.publicPlaylist(env)).json();
  assert.deepEqual(pub.youtube, [{ id: "jj1rlJXxNTM", title: "MISTA 1500-FREEDOM", url: "https://www.youtube.com/watch?v=jj1rlJXxNTM" }]);
  const gone = async () => new Response("Not Found", { status: 404 });
  assert.equal((await admin.addYoutube(env, { url: "https://youtu.be/aaaaaaaaaaa" }, gone)).status, 400);
});
