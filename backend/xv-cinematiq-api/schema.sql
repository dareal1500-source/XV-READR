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
  is_owner INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS jobs_device ON jobs (device_id, created_at);
CREATE INDEX IF NOT EXISTS jobs_day ON jobs (day, is_owner);
