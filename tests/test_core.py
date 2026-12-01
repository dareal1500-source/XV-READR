import pytest

from xv_cinematiq import XVCinematiqCore

KEYS = {
    "anthropic_api_key": "a",
    "vendor_api_key": "b",
    "s3_access_key": "c",
    "s3_secret_key": "d",
}


@pytest.fixture
def core():
    c = XVCinematiqCore()
    c.register_lite_user("u1", "u1@example.com")
    return c


def test_lite_defaults(core):
    u = core.users["u1"]
    assert u["tier"] == "Lite_Free"
    assert u["watermark_enabled"] and u["ads_enabled"]


def test_reregister_does_not_wipe_pro(core):
    core.process_pro_checkout("u1", True)
    with pytest.raises(ValueError):
        core.register_lite_user("u1", "u1@example.com")
    assert core.users["u1"]["tier"] == "Pro_Pending_Keys"


def test_bad_email(core):
    with pytest.raises(ValueError):
        core.register_lite_user("u2", "not-an-email")


def test_full_pro_flow(core):
    with pytest.raises(PermissionError):
        core.process_pro_checkout("u1", False)
    core.process_pro_checkout("u1", True)
    assert core.validate_byo_api_keys("u1", {"anthropic_api_key": "a"})["status"] == "Error"
    assert core.validate_byo_api_keys("u1", KEYS)["state"] == "Pro_Active"
    assert all(v.endswith("***") for v in core.users["u1"]["api_keys"].values())
    job = core.route_exclusive_vendor_call("u1", "voice", {"text": "hi"})
    assert job["endpoint"].endswith("?affid=xv_industries_llc")


def test_keys_need_pro_and_known_user(core):
    with pytest.raises(PermissionError):
        core.validate_byo_api_keys("u1", KEYS)
    with pytest.raises(ValueError):
        core.validate_byo_api_keys("nobody", KEYS)


def test_lite_cannot_route(core):
    with pytest.raises(PermissionError):
        core.route_exclusive_vendor_call("u1", "video", {})


def test_clearinghouse(core):
    r = core.calculate_vendor_clearinghouse(1000)
    assert r["xv_industries_vendor_fee_25_pct"] == 250.0
    assert r["partner_retained_75_pct"] == 750.0


def test_merch_slug(core):
    m = core.trigger_creator_supreme_merch("Crowned in Drip! Built for the Culture.")
    assert "/products/crowned-in-drip-built-for-the-culture?" in m["checkout_url"]
    assert m["pricing"]["net_margin_usd"] == 27.99


@pytest.mark.parametrize("bad", [float("nan"), float("inf"), -1])
def test_clearinghouse_rejects_bad_spend(core, bad):
    with pytest.raises(ValueError):
        core.calculate_vendor_clearinghouse(bad)


@pytest.mark.parametrize("cost,price", [(-10, -5), (float("nan"), 10), (5, float("inf")), (30, 20)])
def test_merch_rejects_bad_prices(core, cost, price):
    with pytest.raises(ValueError):
        core.trigger_creator_supreme_merch("Drip", base_cost=cost, retail_price=price)
