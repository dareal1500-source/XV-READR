-- Identity vault: its own D1 database (binding VAULT), separate from the app, AI, memory and logs.
-- c_* columns hold AES-256-GCM ciphertext; m_* hold masks made at write time; *_bidx are HMAC blind indexes.
CREATE TABLE IF NOT EXISTS vault_records (
  account_id TEXT PRIMARY KEY,
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active','shredded')),
  wrapped_dek TEXT,
  dek_version INTEGER NOT NULL DEFAULT 1,
  c_full_name TEXT, c_street_address TEXT, c_city_state_zip TEXT, c_date_of_birth TEXT, c_email TEXT, c_ssn TEXT,
  m_full_name TEXT, m_street_address TEXT, m_city_state_zip TEXT, m_date_of_birth TEXT, m_email TEXT, m_ssn TEXT,
  email_bidx TEXT,
  ssn_bidx TEXT,
  ssn4_bidx TEXT,
  retention_until INTEGER,
  legal_hold INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  shredded_at INTEGER
);
CREATE INDEX IF NOT EXISTS vault_email_bidx ON vault_records (email_bidx);
CREATE INDEX IF NOT EXISTS vault_ssn_bidx ON vault_records (ssn_bidx);
CREATE INDEX IF NOT EXISTS vault_ssn4_bidx ON vault_records (ssn4_bidx);
CREATE INDEX IF NOT EXISTS vault_retention ON vault_records (status, retention_until);

CREATE TABLE IF NOT EXISTS dsr_requests (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  type TEXT NOT NULL CHECK (type IN ('ACCESS','DELETE','CORRECT','OPT_OUT')),
  account_id TEXT,
  channel TEXT,
  status TEXT NOT NULL DEFAULT 'open',
  received_at INTEGER NOT NULL,
  due_at INTEGER NOT NULL,
  closed_at INTEGER,
  note TEXT,
  outcome TEXT
);
