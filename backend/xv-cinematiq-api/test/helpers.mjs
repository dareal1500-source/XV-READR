import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";

/** A D1-shaped database backed by real SQLite, so tests run the actual SQL. */
export function d1(schemaFiles) {
  const db = new DatabaseSync(":memory:");
  for (const f of schemaFiles) db.exec(readFileSync(new URL(`../${f}`, import.meta.url), "utf8"));
  const norm = (a) => a.map((v) => (typeof v === "boolean" ? (v ? 1 : 0) : v === undefined ? null : v));
  return {
    raw: db,
    prepare(sql) {
      const st = {
        args: [],
        bind(...a) { st.args = norm(a); return st; },
        async first() { return db.prepare(sql).get(...st.args) ?? null; },
        async run() { const r = db.prepare(sql).run(...st.args); return { meta: { changes: Number(r.changes), last_row_id: Number(r.lastInsertRowid) } }; },
        async all() { return { results: db.prepare(sql).all(...st.args) }; },
      };
      return st;
    },
    async batch(sts) { for (const s of sts) await s.run(); return []; },
  };
}

export function testEnv(extra = {}) {
  const kek = Buffer.from(crypto.getRandomValues(new Uint8Array(32))).toString("base64");
  return {
    DB: d1(["schema.sql"]),
    VAULT: d1(["vault-schema.sql"]),
    VAULT_KEK_V1: kek,
    VAULT_KEK_ACTIVE: "1",
    VAULT_BIDX_PEPPER: "p".repeat(48),
    OWNER_EMAIL: "owner@example.com",
    ...extra,
  };
}

export const SUPER = { email: "owner@example.com", role: "SUPER_ADMIN", ip_hash: "ip1", ua: "test", fresh: true };
export const SUPPORT = { email: "ops@example.com", role: "SUPPORT_OPS", ip_hash: "ip2", ua: "test", fresh: true };
