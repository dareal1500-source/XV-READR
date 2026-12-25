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
-- XV Command Center: admins, passkeys, sessions, audit ledger, waitlist, partner desk, exports.
CREATE TABLE IF NOT EXISTS admin_users (
  email TEXT PRIMARY KEY,
  role TEXT NOT NULL CHECK (role IN ('SUPER_ADMIN','COMPLIANCE_OFFICER','SUPPORT_OPS','READONLY_AUDITOR')),
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active','disabled')),
  invited_by TEXT,
  created_at INTEGER NOT NULL,
  last_login_at INTEGER
);
CREATE TABLE IF NOT EXISTS admin_passkeys (
  id TEXT PRIMARY KEY,
  email TEXT NOT NULL REFERENCES admin_users (email),
  public_key TEXT NOT NULL,
  counter INTEGER NOT NULL DEFAULT 0,
  transports TEXT,
  device_name TEXT,
  created_at INTEGER NOT NULL,
  last_used_at INTEGER
);
CREATE INDEX IF NOT EXISTS admin_passkeys_email ON admin_passkeys (email);
CREATE TABLE IF NOT EXISTS admin_sessions (
  id_hash TEXT PRIMARY KEY,
  email TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  last_seen_at INTEGER NOT NULL,
  stepup_at INTEGER NOT NULL,
  ip_hash TEXT,
  ua TEXT,
  revoked_at INTEGER
);
CREATE TABLE IF NOT EXISTS admin_challenges (
  id TEXT PRIMARY KEY,
  email TEXT NOT NULL,
  kind TEXT NOT NULL,
  challenge TEXT NOT NULL,
  expires_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS auth_attempts (
  ip_hash TEXT NOT NULL,
  at INTEGER NOT NULL,
  ok INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS auth_attempts_ip ON auth_attempts (ip_hash, at);

CREATE TABLE IF NOT EXISTS audit_log (
  seq INTEGER PRIMARY KEY,
  at INTEGER NOT NULL,
  actor TEXT NOT NULL,
  actor_role TEXT,
  action TEXT NOT NULL,
  target TEXT,
  field TEXT,
  reason TEXT,
  ip_hash TEXT,
  ua TEXT,
  detail TEXT,
  prev_hash TEXT NOT NULL,
  hash TEXT NOT NULL UNIQUE
);
CREATE INDEX IF NOT EXISTS audit_log_action ON audit_log (action, at);
CREATE INDEX IF NOT EXISTS audit_log_actor ON audit_log (actor, at);
CREATE TRIGGER IF NOT EXISTS audit_log_no_update BEFORE UPDATE ON audit_log BEGIN SELECT RAISE(ABORT, 'audit_log is append-only'); END;
CREATE TRIGGER IF NOT EXISTS audit_log_no_delete BEFORE DELETE ON audit_log BEGIN SELECT RAISE(ABORT, 'audit_log is append-only'); END;

CREATE TABLE IF NOT EXISTS waitlist (
  id TEXT PRIMARY KEY,
  email_enc TEXT NOT NULL,
  email_bidx TEXT NOT NULL UNIQUE,
  email_mask TEXT NOT NULL,
  name_enc TEXT,
  name_mask TEXT,
  wrapped_dek TEXT NOT NULL,
  source TEXT,
  status TEXT NOT NULL DEFAULT 'waiting',
  created_at INTEGER NOT NULL,
  invited_at INTEGER
);

CREATE TABLE IF NOT EXISTS partner_deals (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  partner TEXT NOT NULL,
  stage TEXT NOT NULL,
  data TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS export_requests (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  requested_by TEXT NOT NULL,
  reason TEXT NOT NULL,
  status TEXT NOT NULL,
  approved_by TEXT,
  created_at INTEGER NOT NULL,
  approved_at INTEGER,
  used_at INTEGER
);
-- XV Cinematiq Enterprise: workspaces, members, passkeys, sessions, Lil XV threads, memory snapshots,
-- knowledge vault, usage, approvals, webhooks and activity. Every table carries ws_id.
CREATE TABLE IF NOT EXISTS ent_workspaces (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  tier TEXT NOT NULL,
  billing TEXT NOT NULL DEFAULT 'monthly',
  status TEXT NOT NULL DEFAULT 'active',
  seat_limit INTEGER,
  ai_credit_limit INTEGER,
  ai_paused INTEGER NOT NULL DEFAULT 0,
  branding TEXT NOT NULL DEFAULT '{}',
  prompts_since_wrap INTEGER NOT NULL DEFAULT 0,
  term_ends_at INTEGER,
  created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS ent_members (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL REFERENCES ent_workspaces (id),
  email TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('OWNER','ADMIN','CREATOR','ANALYST','VIEWER')),
  status TEXT NOT NULL DEFAULT 'invited' CHECK (status IN ('invited','active','disabled')),
  invite_hash TEXT,
  invite_expires INTEGER,
  created_at INTEGER NOT NULL,
  last_login_at INTEGER,
  UNIQUE (ws_id, email)
);
CREATE INDEX IF NOT EXISTS ent_members_invite ON ent_members (invite_hash);
CREATE TABLE IF NOT EXISTS ent_passkeys (
  id TEXT PRIMARY KEY,
  member_id TEXT NOT NULL REFERENCES ent_members (id),
  ws_id TEXT NOT NULL,
  public_key TEXT NOT NULL,
  counter INTEGER NOT NULL DEFAULT 0,
  transports TEXT,
  created_at INTEGER NOT NULL,
  last_used_at INTEGER
);
CREATE TABLE IF NOT EXISTS ent_sessions (
  id_hash TEXT PRIMARY KEY,
  member_id TEXT NOT NULL,
  ws_id TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  last_seen_at INTEGER NOT NULL,
  ip_hash TEXT,
  revoked_at INTEGER
);
CREATE TABLE IF NOT EXISTS ent_challenges (
  id TEXT PRIMARY KEY,
  member_id TEXT,
  kind TEXT NOT NULL,
  challenge TEXT NOT NULL,
  expires_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS ent_threads (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL,
  member_id TEXT NOT NULL,
  title TEXT NOT NULL,
  mode TEXT NOT NULL,
  folder TEXT NOT NULL DEFAULT '',
  shared INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS ent_threads_ws ON ent_threads (ws_id, updated_at);
CREATE TABLE IF NOT EXISTS ent_messages (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  ws_id TEXT NOT NULL,
  thread_id TEXT NOT NULL,
  member_id TEXT,
  role TEXT NOT NULL,
  content TEXT NOT NULL,
  sources TEXT,
  created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS ent_messages_thread ON ent_messages (ws_id, thread_id, created_at);
CREATE TABLE IF NOT EXISTS ent_pins (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL,
  text TEXT NOT NULL,
  created_by TEXT,
  created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS ent_snapshots (
  ws_id TEXT NOT NULL,
  seq INTEGER NOT NULL,
  at INTEGER NOT NULL,
  reason TEXT,
  data TEXT NOT NULL,
  prev_hash TEXT NOT NULL,
  hash TEXT NOT NULL,
  PRIMARY KEY (ws_id, seq)
);
CREATE TRIGGER IF NOT EXISTS ent_snapshots_no_update BEFORE UPDATE ON ent_snapshots BEGIN SELECT RAISE(ABORT, 'snapshots are append-only'); END;
CREATE TABLE IF NOT EXISTS ent_usage (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  ws_id TEXT NOT NULL,
  member_id TEXT,
  month TEXT NOT NULL,
  model TEXT NOT NULL,
  input INTEGER NOT NULL DEFAULT 0,
  output INTEGER NOT NULL DEFAULT 0,
  cache_read INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS ent_usage_ws_month ON ent_usage (ws_id, month);
CREATE TABLE IF NOT EXISTS ent_docs (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL,
  name TEXT NOT NULL,
  kind TEXT NOT NULL,
  bytes INTEGER NOT NULL,
  chunks INTEGER NOT NULL,
  status TEXT NOT NULL,
  sha256 TEXT,
  created_by TEXT,
  created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS ent_chunks (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL,
  doc_id TEXT NOT NULL,
  idx INTEGER NOT NULL,
  text TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS ent_chunks_doc ON ent_chunks (ws_id, doc_id);
CREATE TABLE IF NOT EXISTS ent_webhooks (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL,
  name TEXT NOT NULL,
  url TEXT NOT NULL,
  secret TEXT NOT NULL,
  created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS ent_approvals (
  id TEXT PRIMARY KEY,
  ws_id TEXT NOT NULL,
  requested_by TEXT NOT NULL,
  webhook_id TEXT NOT NULL,
  payload TEXT NOT NULL,
  status TEXT NOT NULL,
  decided_by TEXT,
  decided_at INTEGER,
  created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS ent_audit (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  ws_id TEXT NOT NULL,
  member_id TEXT,
  action TEXT NOT NULL,
  detail TEXT,
  at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS ent_audit_ws ON ent_audit (ws_id, at);

-- Ad Partners & Investors desk: advertisers, ad networks, ad investors and promoters.
-- Contact emails are encrypted with the vault keys; only a mask is stored in the clear.
CREATE TABLE IF NOT EXISTS ad_partners (
  id TEXT PRIMARY KEY,
  kind TEXT NOT NULL CHECK (kind IN ('advertiser', 'ad_network', 'investor', 'promoter')),
  name TEXT NOT NULL,
  stage TEXT NOT NULL,
  website TEXT,
  contact_enc TEXT,
  contact_bidx TEXT,
  contact_mask TEXT,
  wrapped_dek TEXT,
  budget TEXT,
  notes TEXT,
  next_step TEXT,
  source TEXT NOT NULL,
  consent INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS ad_partners_bidx ON ad_partners (contact_bidx);
CREATE INDEX IF NOT EXISTS ad_partners_kind ON ad_partners (kind, stage);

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
