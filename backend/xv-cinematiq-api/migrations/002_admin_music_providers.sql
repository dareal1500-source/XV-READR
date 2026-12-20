-- Run once on the live database (schema.sql already has the new tables for fresh installs).
ALTER TABLE jobs ADD COLUMN provider TEXT;
