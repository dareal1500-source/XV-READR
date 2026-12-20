CREATE TABLE IF NOT EXISTS devices (
  id TEXT PRIMARY KEY,
  token_hash TEXT NOT NULL UNIQUE,
  tier TEXT NOT NULL DEFAULT 'LITE_FREE',
  created_at INTEGER NOT NULL,
  ip_hash TEXT
);
CREATE INDEX IF NOT EXISTS devices_ip ON devices (ip_hash);

CREATE TABLE IF NOT EXISTS jobs (
  id TEXT PRIMARY KEY,
  device_id TEXT NOT NULL REFERENCES devices (id),
  title TEXT NOT NULL,
  status TEXT NOT NULL,
  record_id TEXT,
  video_url TEXT,
  error TEXT,
  created_at INTEGER NOT NULL,
  checked_at INTEGER NOT NULL,
  day TEXT NOT NULL,
  is_owner INTEGER NOT NULL DEFAULT 0,
  provider TEXT
);
CREATE INDEX IF NOT EXISTS jobs_device ON jobs (device_id, created_at);
CREATE INDEX IF NOT EXISTS jobs_day ON jobs (day, is_owner);

-- Sponsored ads sold on /advertise (shown to Lite devices).
CREATE TABLE IF NOT EXISTS ads (
  id TEXT PRIMARY KEY,
  advertiser TEXT NOT NULL,
  email TEXT NOT NULL,
  headline TEXT NOT NULL,
  body TEXT NOT NULL,
  url TEXT NOT NULL,
  package TEXT NOT NULL,
  impressions_bought INTEGER NOT NULL,
  impressions_served INTEGER NOT NULL DEFAULT 0,
  clicks INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL,
  view_key_hash TEXT NOT NULL,
  ip_hash TEXT,
  created_at INTEGER NOT NULL,
  paid_at INTEGER,
  review_note TEXT
);
CREATE INDEX IF NOT EXISTS ads_status ON ads (status);
CREATE INDEX IF NOT EXISTS ads_ip ON ads (ip_hash);

-- Lil XV (Claude): usage for the 70/30 split and tier caps, AI-reply reports, per-creator memory.
CREATE TABLE IF NOT EXISTS ai_usage (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  device_id TEXT NOT NULL,
  day TEXT NOT NULL,
  kind TEXT NOT NULL,
  model TEXT NOT NULL,
  input_tokens INTEGER NOT NULL DEFAULT 0,
  output_tokens INTEGER NOT NULL DEFAULT 0,
  cache_read_tokens INTEGER NOT NULL DEFAULT 0,
  cache_write_tokens INTEGER NOT NULL DEFAULT 0,
  is_owner INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS ai_usage_device_day ON ai_usage (device_id, day, kind);
CREATE INDEX IF NOT EXISTS ai_usage_day ON ai_usage (day, is_owner);

CREATE TABLE IF NOT EXISTS ai_reports (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  device_id TEXT NOT NULL,
  reason TEXT NOT NULL,
  excerpt TEXT NOT NULL,
  note TEXT,
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS ai_memory (
  device_id TEXT PRIMARY KEY,
  pins TEXT NOT NULL DEFAULT '[]',
  summary TEXT NOT NULL DEFAULT '',
  updated_at INTEGER NOT NULL
);

-- Mi$ta1500 in-app music playlist (the app streams these; files live in the xv-media store).
CREATE TABLE IF NOT EXISTS music_tracks (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  title TEXT NOT NULL,
  artist TEXT NOT NULL DEFAULT 'Mi$ta1500',
  url TEXT NOT NULL,
  media_key TEXT,
  position INTEGER NOT NULL DEFAULT 0,
  enabled INTEGER NOT NULL DEFAULT 1,
  created_at INTEGER NOT NULL
);

-- Owner settings edited in the admin console (for example the customer stock avatars).
CREATE TABLE IF NOT EXISTS settings (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL,
  updated_at INTEGER NOT NULL
);

-- Social posts sent from the admin console through Zernio.
CREATE TABLE IF NOT EXISTS social_posts (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  post_id TEXT,
  video_url TEXT NOT NULL,
  caption TEXT NOT NULL,
  accounts TEXT NOT NULL,
  status TEXT NOT NULL,
  links TEXT,
  scheduled_for TEXT,
  created_at INTEGER NOT NULL
);
