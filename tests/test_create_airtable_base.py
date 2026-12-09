import importlib.util
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("cab", ROOT / "scripts" / "create_airtable_base.py")
cab = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cab)

SCHEMA = json.loads((ROOT / "pipeline" / "airtable_schema.json").read_text())


def test_plan_primary_first_and_manual_steps():
    tables, links, manual = cab.build_plan(SCHEMA)
    assert [t["name"] for t in tables] == [
        "Episodes_Master", "Character_Vault", "Merchandise_Designs", "Vendor_Revenue_Ledger"]
    for t in tables:
        assert t["fields"][0]["name"] == cab.PRIMARY[t["name"]]
        assert t["fields"][0]["type"] == "singleLineText"
    assert links == [{"table": "Merchandise_Designs", "name": "Linked_Episode", "target": "Episodes_Master"}]
    text = "\n".join(manual)
    for needed in ("Episode_ID", "Merch_ID", "Last_Modified", "XV_Vendor_Fee_25_Pct", "DEUCE DEEPLY", "49.99"):
        assert needed in text
    status = next(f for f in tables[0]["fields"] if f["name"] == "Status")
    assert [c["name"] for c in status["options"]["choices"]][1] == "Render"


def test_create_base_adds_link_after_tables():
    calls = []

    def fake_post(url, body):
        calls.append((url, body))
        if url.endswith("/bases"):
            return {"id": "appX", "tables": [{"name": t["name"], "id": f"tbl{i}"} for i, t in enumerate(body["tables"])]}
        return {"id": "fldX"}

    out = cab.create_base("wspTEST", SCHEMA, post=fake_post)
    assert out["base_id"] == "appX"
    assert calls[0][1]["workspaceId"] == "wspTEST"
    assert calls[1][0].endswith("/bases/appX/tables/tbl2/fields")
    assert calls[1][1]["options"]["linkedTableId"] == "tbl0"


def test_fill_existing_base():
    calls = []

    def fake_post(url, body):
        calls.append((url, body))
        return {"id": f"tbl{len(calls)}"}

    out = cab.fill_base("appEXIST", SCHEMA, post=fake_post)
    assert [c[0] for c in calls[:4]] == ["https://api.airtable.com/v0/meta/bases/appEXIST/tables"] * 4
    assert calls[4][1]["options"]["linkedTableId"] == out["table_ids"]["Episodes_Master"]
    assert "Table 1" in out["manual_steps"][-1]
