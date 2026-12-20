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
