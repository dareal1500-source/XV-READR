// Sponsored ads: advertisers buy impressions through Stripe, the owner approves each ad,
// and the app shows approved ads to Lite users, always labeled "Sponsored".

export const AD_PACKAGES = {
  STARTER: { impressions: 10000, cents: 4900, link: "https://buy.stripe.com/28EbIVdfu9rBdrncESfAc0k", plink: "plink_1UkrsT9vO4m2xzBgty98OtgB" },
  PRO: { impressions: 50000, cents: 19900, link: "https://buy.stripe.com/fZu14hgrGbzJbjf20efAc0l", plink: "plink_1UkrsU9vO4m2xzBgbr6WkrBH" },
  MAX: { impressions: 250000, cents: 79900, link: "https://buy.stripe.com/eVqcMZ7Va33devr6gufAc0m", plink: "plink_1UkrsU9vO4m2xzBgBiKG9j0I" },
  // XV Christmas Sale: paid in full, ends Dec 31, 2026 at 11:59 PM Central. Hidden until its Stripe link is filled in.
  CHRISTMAS: { impressions: 150000, cents: 49999, link: "https://buy.stripe.com/8x200dgrGcDN5YV5cqfAc0n", plink: "plink_1UqZN59vO4m2xzBgvtS7LlGn", sale: "XV Christmas Sale", ends: Date.parse("2027-01-01T05:59:59Z") },
};

/** True when a package can be bought right now: it has a Stripe link and its sale hasn't ended. */
export function packageOpen(pkg, now = Date.now()) {
  const p = AD_PACKAGES[pkg];
  return !!p && !!p.link && !!p.plink && (!p.ends || now <= p.ends);
}

/** Packages to show buyers right now. */
export function openPackages(now = Date.now()) {
  return Object.fromEntries(Object.entries(AD_PACKAGES).filter(([k]) => packageOpen(k, now))
    .map(([k, p]) => [k, { impressions: p.impressions, price_usd: p.cents / 100, ...(p.sale ? { sale: p.sale, ends_at: new Date(p.ends).toISOString() } : {}) }]));
}

const EMAIL_RE = /^[^\s@<>"']{1,64}@[^\s@<>"']{1,190}\.[A-Za-z]{2,24}$/;

/** Validates an advertiser's order. Returns { ok, error?, ad? }. */
export function validateAd(body, now = Date.now()) {
  if (!body || typeof body !== "object") return { ok: false, error: "Send JSON." };
  const clean = (v, max) => String(v ?? "").trim().replace(/\s+/g, " ").slice(0, max + 1);
  const advertiser = clean(body.advertiser, 60);
  const email = String(body.email ?? "").trim();
  const headline = clean(body.headline, 60);
  const text = clean(body.body, 140);
  const url = String(body.url ?? "").trim();
  const pkg = String(body.package ?? "");
  if (advertiser.length < 2 || advertiser.length > 60) return { ok: false, error: "Business name must be 2 to 60 characters." };
  if (!EMAIL_RE.test(email) || email.length > 254) return { ok: false, error: "Enter a valid email." };
  if (headline.length < 5 || headline.length > 60) return { ok: false, error: "Headline must be 5 to 60 characters." };
  if (text.length < 10 || text.length > 140) return { ok: false, error: "Ad text must be 10 to 140 characters." };
  let parsed;
  try { parsed = new URL(url); } catch { return { ok: false, error: "Enter a full link starting with https://" }; }
  if (parsed.protocol !== "https:" || url.length > 300 || !parsed.hostname.includes(".")) return { ok: false, error: "Enter a full link starting with https://" };
  if (!AD_PACKAGES[pkg]) return { ok: false, error: "Pick a package." };
  if (!packageOpen(pkg, now)) return { ok: false, error: AD_PACKAGES[pkg].sale ? "That sale has ended. Pick another package." : "Pick a package." };
  return { ok: true, ad: { advertiser, email, headline, body: text, url: parsed.toString(), package: pkg } };
}

/** Checkout link that tells Stripe which ad this payment is for. */
export function checkoutUrl(pkg, adId, email) {
  const p = AD_PACKAGES[pkg];
  return `${p.link}?client_reference_id=${encodeURIComponent(adId)}&prefilled_email=${encodeURIComponent(email)}`;
}

/** True when a Stripe payment matches the ad's package (right link, full amount). */
export function paymentMatches(pkg, paymentLink, amountTotal) {
  const p = AD_PACKAGES[pkg];
  return !!p && !!p.plink && paymentLink === p.plink && Number(amountTotal) >= p.cents;
}

/** Picks an ad, weighted by impressions still owed. `r` is a random number in [0, 1). */
export function pickAd(ads, r) {
  const live = ads.filter((a) => a.impressions_served < a.impressions_bought);
  const total = live.reduce((s, a) => s + (a.impressions_bought - a.impressions_served), 0);
  if (!total) return null;
  let x = r * total;
  for (const a of live) {
    x -= a.impressions_bought - a.impressions_served;
    if (x < 0) return a;
  }
  return live[live.length - 1];
}

export function publicAd(a) {
  return { ad_id: a.id, advertiser: a.advertiser, headline: a.headline, body: a.body, url: a.url, label: "Sponsored" };
}

export function statsView(a) {
  return {
    ad_id: a.id, advertiser: a.advertiser, headline: a.headline, package: a.package, status: a.status,
    impressions_bought: a.impressions_bought, impressions_served: a.impressions_served, clicks: a.clicks,
    click_rate: a.impressions_served ? Math.round((a.clicks / a.impressions_served) * 10000) / 100 : 0,
    review_note: a.review_note || null,
  };
}
