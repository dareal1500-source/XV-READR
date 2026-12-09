import { test } from "node:test";
import assert from "node:assert/strict";
import { validateAd, checkoutUrl, paymentMatches, pickAd, publicAd, AD_PACKAGES } from "../src/ads.js";

const good = { advertiser: "Joe's Tacos", email: "joe@example.com", headline: "Best tacos in OKC", body: "Show this ad for 10% off your first order.", url: "https://example.com/tacos", package: "STARTER" };

test("accepts a valid ad and rejects bad fields", () => {
  assert.equal(validateAd(good).ok, true);
  assert.equal(validateAd({ ...good, url: "http://example.com" }).ok, false);
  assert.equal(validateAd({ ...good, url: "javascript:alert(1)" }).ok, false);
  assert.equal(validateAd({ ...good, email: "nope" }).ok, false);
  assert.equal(validateAd({ ...good, headline: "x".repeat(61) }).ok, false);
  assert.equal(validateAd({ ...good, package: "FREE" }).ok, false);
});

test("checkout link carries the ad id", () => {
  const u = checkoutUrl("PRO", "ad_" + "a".repeat(24), "joe@example.com");
  assert.ok(u.startsWith(AD_PACKAGES.PRO.link));
  assert.ok(u.includes("client_reference_id=ad_"));
});

test("payment must match the package link and amount", () => {
  assert.equal(paymentMatches("STARTER", AD_PACKAGES.STARTER.plink, 4900), true);
  assert.equal(paymentMatches("MAX", AD_PACKAGES.STARTER.plink, 79900), false);
  assert.equal(paymentMatches("PRO", AD_PACKAGES.PRO.plink, 100), false);
});

test("picks only ads with impressions left, weighted by remaining", () => {
  const ads = [{ id: "a", impressions_bought: 10, impressions_served: 10 }, { id: "b", impressions_bought: 10, impressions_served: 0 }];
  assert.equal(pickAd(ads, 0.99).id, "b");
  assert.equal(pickAd([ads[0]], 0.5), null);
});

test("public ad is always labeled Sponsored and hides the email", () => {
  const p = publicAd({ id: "x", ...good });
  assert.equal(p.label, "Sponsored");
  assert.equal(p.email, undefined);
});
