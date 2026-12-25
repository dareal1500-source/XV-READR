-- XV Player play counts: one row per song start in the app (muted plays counted separately).
CREATE TABLE IF NOT EXISTS music_plays (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  track_id INTEGER NOT NULL,
  device_id TEXT NOT NULL,
  muted INTEGER NOT NULL DEFAULT 0,
  day TEXT NOT NULL,
  at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS music_plays_track ON music_plays (track_id, day);
CREATE INDEX IF NOT EXISTS music_plays_device ON music_plays (device_id, at);
