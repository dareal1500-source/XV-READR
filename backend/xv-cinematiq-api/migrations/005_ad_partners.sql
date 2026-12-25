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
