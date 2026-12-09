"""Create the XV_Cinematiq_Command_Center Airtable base from pipeline/airtable_schema.json.

Usage (either):
    AIRTABLE_TOKEN=<token> python scripts/create_airtable_base.py <workspace_id wsp...>   # new base
    AIRTABLE_TOKEN=<token> python scripts/create_airtable_base.py <base_id app...>        # fill an empty base

The token needs scopes schema.bases:read and schema.bases:write and access to that workspace.
Airtable's API cannot create autoNumber, formula or lastModifiedTime fields, or set field
defaults, so the script prints those as manual steps for the Airtable UI.
"""

import json
import os
import sys
from pathlib import Path
from typing import Any, Callable, Dict, List, Tuple
from urllib import request

API = "https://api.airtable.com/v0/meta"
SCHEMA_PATH = Path(__file__).resolve().parent.parent / "pipeline" / "airtable_schema.json"

# The first field of each table becomes its primary field, so it must be a text field.
PRIMARY = {
    "Episodes_Master": "Episode_Title",
    "Character_Vault": "Character_Name",
    "Merchandise_Designs": "Catchphrase_Hook",
    "Vendor_Revenue_Ledger": "Month_Period",
}

PostFn = Callable[[str, Dict[str, Any]], Dict[str, Any]]


def _post(url: str, body: Dict[str, Any]) -> Dict[str, Any]:
    token = os.environ.get("AIRTABLE_TOKEN", "")
    req = request.Request(
        url,
        data=json.dumps(body).encode(),
        headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json"},
        method="POST",
    )
    with request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read())


def convert_field(table: str, f: Dict[str, Any]) -> Tuple[Dict[str, Any] | None, str | None]:
    """Returns (api_field, manual_step). Exactly one is set, except a default adds a manual note."""
    name, ftype = f["name"], f["type"]
    if ftype == "SingleLineText":
        return {"name": name, "type": "singleLineText"}, None
    if ftype == "LongText":
        return {"name": name, "type": "multilineText"}, None
    if ftype == "Number":
        return {"name": name, "type": "number", "options": {"precision": 0}}, None
    if ftype == "URL":
        return {"name": name, "type": "url"}, None
    if ftype == "Currency":
        return {"name": name, "type": "currency", "options": {"precision": 2, "symbol": "$"}}, None
    if ftype == "SingleSelect":
        return {"name": name, "type": "singleSelect",
                "options": {"choices": [{"name": c} for c in f["options"]]}}, None
    if ftype == "LinkToRecord":
        return None, None  # created after all tables exist
    if ftype == "AutoNumber":
        return None, f"{table}: add field '{name}' as Autonumber"
    if ftype == "Formula":
        return None, f"{table}: add field '{name}' as Formula: {f['formula']}"
    if ftype == "LastModifiedTime":
        watched = ", ".join(f.get("watched_fields", [])) or "all fields"
        return None, f"{table}: add field '{name}' as Last modified time (watching {watched})"
    raise ValueError(f"Unknown field type {ftype} on {table}.{name}")


def build_plan(schema: Dict[str, Any]) -> Tuple[List[Dict[str, Any]], List[Dict[str, str]], List[str]]:
    """Returns (tables for base creation, link fields to add later, manual steps)."""
    tables, links, manual = [], [], []
    for t in schema["tables"]:
        tname = t["table_name"]
        fields = []
        for f in t["fields"]:
            api_field, step = convert_field(tname, f)
            if step:
                manual.append(step)
            if f["type"] == "LinkToRecord":
                links.append({"table": tname, "name": f["name"], "target": f["target"]})
            if api_field:
                fields.append(api_field)
            if "default" in f:
                manual.append(f"{tname}: set default of '{f['name']}' to {f['default']!r}")
        primary = PRIMARY[tname]
        fields.sort(key=lambda x: x["name"] != primary)  # primary field first, rest keep order
        if fields[0]["name"] != primary:
            raise ValueError(f"Primary field {primary} missing from {tname}")
        tables.append({"name": tname, "fields": fields})
    return tables, links, manual


def create_base(workspace_id: str, schema: Dict[str, Any], post: PostFn = _post) -> Dict[str, Any]:
    tables, links, manual = build_plan(schema)
    base = post(f"{API}/bases", {"name": schema["base_name"], "workspaceId": workspace_id, "tables": tables})
    base_id = base["id"]
    ids = {t["name"]: t["id"] for t in base["tables"]}
    for link in links:
        post(f"{API}/bases/{base_id}/tables/{ids[link['table']]}/fields", {
            "name": link["name"],
            "type": "multipleRecordLinks",
            "options": {"linkedTableId": ids[link["target"]]},
        })
    return {"base_id": base_id, "table_ids": ids, "manual_steps": manual}


def fill_base(base_id: str, schema: Dict[str, Any], post: PostFn = _post) -> Dict[str, Any]:
    """Adds the 4 tables to an existing (empty) base the user created in the Airtable UI."""
    tables, links, manual = build_plan(schema)
    ids = {}
    for t in tables:
        ids[t["name"]] = post(f"{API}/bases/{base_id}/tables", t)["id"]
    for link in links:
        post(f"{API}/bases/{base_id}/tables/{ids[link['table']]}/fields", {
            "name": link["name"],
            "type": "multipleRecordLinks",
            "options": {"linkedTableId": ids[link["target"]]},
        })
    manual.append("Delete the starter table Airtable made with the base (usually 'Table 1')")
    return {"base_id": base_id, "table_ids": ids, "manual_steps": manual}


def main() -> None:
    arg = sys.argv[1] if len(sys.argv) == 2 else ""
    schema = json.loads(SCHEMA_PATH.read_text())
    if arg.startswith("wsp"):
        result = create_base(arg, schema)
    elif arg.startswith("app"):
        result = fill_base(arg, schema)
    else:
        sys.exit("Usage: AIRTABLE_TOKEN=... python scripts/create_airtable_base.py <wsp... or app...>")
    print(f"Base ready {result['base_id']}: https://airtable.com/{result['base_id']}")
    print("Finish these in the Airtable UI:")
    for step in result["manual_steps"]:
        print(f"  - {step}")


if __name__ == "__main__":
    main()
