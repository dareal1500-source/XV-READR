"""
XV CINEMATIQ - CREATOR SUPREME EDITION
Core Platform Engine & Revenue Architecture
Copyright (c) 2026 XV Industries LLC. All Rights Reserved.
"""

import hashlib
import logging
import math
import re
from typing import Any, Dict

logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(message)s")
logger = logging.getLogger("XVCinematiqCore")

EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


class XVCinematiqCore:
    def __init__(self):
        self.engine_name = "XV Cinematiq Master Engine"
        self.owner = "XV Industries LLC"
        self.affiliate_tag = "affid=xv_industries_llc"
        self.vendor_fee_rate = 0.25
        self.exclusive_vendors = {
            "voice": "https://api.cartesia.ai/v1/sonic/stream",
            "video": "https://api.digen.ai/v1/agent/render",
        }
        self.storage_vaults = {
            "scripts": "xv-cinematiq-scripts-vault",
            "audio": "xv-cinematiq-audio-vault",
            "video": "xv-cinematiq-video-vault",
        }
        # In-memory only: users are lost when the process restarts.
        self.users: Dict[str, Dict[str, Any]] = {}

    def _get_user(self, user_id: str) -> Dict[str, Any]:
        user = self.users.get(user_id)
        if user is None:
            raise ValueError("User ID not found.")
        return user

    def register_lite_user(self, user_id: str, email: str) -> Dict[str, Any]:
        """Registers a free Lite user with 100% creator-retained IP and programmatic ads."""
        if user_id in self.users:
            # Re-registering must never wipe an existing (possibly paid Pro) account.
            raise ValueError("User ID already registered.")
        if not EMAIL_PATTERN.match(email or ""):
            raise ValueError("Invalid email address.")

        self.users[user_id] = {
            "user_id": user_id,
            "email": email,
            "tier": "Lite_Free",
            "export_resolution": "720p",
            "watermark_enabled": True,
            "watermark_asset": "image_ESqkKR.png",
            "ads_enabled": True,
            "ad_zones": ["xv_lite_sidebar_300x600", "xv_lite_render_preroll_video"],
            "creator_ip_ownership": "100%",
            "api_keys": {},
        }
        logger.info(f"Registered Lite user {user_id}. Creator IP set to 100%.")
        return self.users[user_id]

    def process_pro_checkout(self, user_id: str, stripe_payment_verified: bool) -> Dict[str, Any]:
        """Upgrades user to $500 perpetual Pro license and enforces BYO-API state gate.

        stripe_payment_verified must come from a server-side Stripe check
        (webhook or Checkout Session lookup), never from the client.
        """
        user = self._get_user(user_id)
        if not stripe_payment_verified:
            raise PermissionError("Payment verification failed.")
        if user["tier"] in ("Pro_Pending_Keys", "Pro_Active"):
            logger.info(f"User {user_id} already holds a Pro license; no change.")
            return user

        user["tier"] = "Pro_Pending_Keys"
        user["license_price_paid"] = 500.00
        user["license_term"] = "Perpetual"
        user["ads_enabled"] = False
        user["watermark_enabled"] = False
        user["export_resolution"] = "4K"
        user["portrait_clipping"] = "9:16_face_tracking"
        user["social_automation"] = True
        logger.info(f"User {user_id} upgraded to Pro_Pending_Keys. Ads and watermarks disabled.")
        return user

    def validate_byo_api_keys(self, user_id: str, keys: Dict[str, str]) -> Dict[str, Any]:
        """Checks the mandatory BYO-API keys (Anthropic Claude, voice/video vendor, S3) are present.

        Only a short SHA-256 fingerprint of each key is kept, so the raw keys
        are never stored here. Real vendor calls need the keys from a secrets
        store, not from this object.
        """
        user = self._get_user(user_id)
        if user["tier"] not in ("Pro_Pending_Keys", "Pro_Active"):
            raise PermissionError("Pro license required before adding API keys.")

        required = ["anthropic_api_key", "vendor_api_key", "s3_access_key", "s3_secret_key"]
        missing = [k for k in required if not keys.get(k)]
        if missing:
            return {"status": "Error", "state": user["tier"], "missing_keys": missing}

        user["api_keys"] = {k: hashlib.sha256(v.encode()).hexdigest()[:12] + "***" for k, v in keys.items() if v}
        user["tier"] = "Pro_Active"
        logger.info(f"User {user_id} API handshake verified. State transitioned to Pro_Active.")
        return {"status": "Success", "state": "Pro_Active"}

    def route_exclusive_vendor_call(self, user_id: str, service_type: str, payload: Dict[str, Any]) -> Dict[str, Any]:
        """Routes compute exclusively to approved vendor endpoints with affiliate tracking."""
        user = self.users.get(user_id)
        if not user or user["tier"] != "Pro_Active":
            raise PermissionError("Account must be in Pro_Active state to execute vendor workloads.")
        if service_type not in self.exclusive_vendors:
            raise ValueError(f"Unsupported vendor service type: {service_type}")

        endpoint = f"{self.exclusive_vendors[service_type]}?{self.affiliate_tag}"
        logger.info(f"Routing {service_type} job for {user_id} to {endpoint}")
        return {
            "endpoint": endpoint,
            "tracking_tag": self.affiliate_tag,
            "payload": payload,
            "status": "Queued",
        }

    def calculate_vendor_clearinghouse(self, gross_vendor_spend_usd: float) -> Dict[str, float]:
        """Calculates the 25% gross recurring vendor fee owed to XV Industries LLC."""
        if not math.isfinite(gross_vendor_spend_usd) or gross_vendor_spend_usd < 0:
            raise ValueError("Vendor spend must be a finite, non-negative amount.")
        fee = round(gross_vendor_spend_usd * self.vendor_fee_rate, 2)
        return {
            "gross_vendor_spend_usd": gross_vendor_spend_usd,
            "xv_industries_vendor_fee_25_pct": fee,
            "partner_retained_75_pct": round(gross_vendor_spend_usd - fee, 2),
        }

    @staticmethod
    def _slugify(text: str) -> str:
        slug = re.sub(r"[^a-z0-9]+", "-", text.lower().replace("'", ""))
        return slug.strip("-")

    def trigger_creator_supreme_merch(self, catchphrase: str, base_cost: float = 22.00, retail_price: float = 49.99) -> Dict[str, Any]:
        """Generates zero-inventory dropshipping listing payload for Shopify, TikTok Shop, and Printify."""
        slug = self._slugify(catchphrase)
        if not slug:
            raise ValueError("Catchphrase must contain letters or numbers.")
        if not (math.isfinite(base_cost) and math.isfinite(retail_price)) or base_cost < 0:
            raise ValueError("Prices must be finite and wholesale cost non-negative.")
        if retail_price <= base_cost:
            raise ValueError("Retail price must be above wholesale cost.")
        return {
            "product_title": f"XV Creator Supreme — {catchphrase}",
            "mockup_graphic_text": catchphrase,
            "brand_stamp": "image_ESqkKR.png",
            "channels": ["Shopify", "TikTok_Shop", "Printify"],
            "inventory_held": 0,
            "pricing": {
                "wholesale_cost": base_cost,
                "retail_price": retail_price,
                "net_margin_usd": round(retail_price - base_cost, 2),
            },
            "checkout_url": f"https://store.xv-cinematiq.com/products/{slug}?{self.affiliate_tag}",
        }
