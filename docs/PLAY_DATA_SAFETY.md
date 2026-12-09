# Google Play — Data Safety form answers (XV Cinematiq)

Use these answers in Play Console → App content → Data safety.

**Does your app collect or share user data?** Yes.
**Is all data encrypted in transit?** Yes (HTTPS only; the app refuses non-HTTPS webhooks).
**Can users request deletion?** Yes, by emailing XVINDUSTRIESLLC@GMAIL.COM.

| Data type | Collected | Shared | Optional? | Purpose |
|---|---|---|---|---|
| Personal info → Name | Yes | No | Required | Account management |
| Personal info → Email address | Yes | Yes, only if user opts in | Required to collect; sharing optional | Account management, Advertising or marketing (opt-in) |
| Personal info → Address | Yes | No | Required | Account management (identity) |
| Personal info → Other info (date of birth) | Yes | No | Required | Account management (age 18+ verification) |
| Location → Approximate (state/region typed by user) | Yes | No | Optional | Analytics |
| App activity → App interactions | Yes | No | Required | Analytics, App functionality |
| App activity → Other user-generated content (scripts, episodes) | Yes | Only to services the user connects | Required | App functionality |
| Audio → Voice recordings | Only if the user clones their own voice | To the voice provider the user connects | Optional | App functionality |
| Photos and videos | Only if the user clones their own likeness | To the avatar provider the user connects | Optional | App functionality |
| Financial info | **No** (payments happen on the web portal) | No | — | — |

**Other declarations**
- Ads: **No ads** (no ad SDKs). Sponsorships are direct brand deals.
- Target audience: 18+.
- Financial features: none in the app; purchases handled on the external web portal.
- Privacy policy URL: host `docs/PRIVACY_POLICY.md` (or `assets/privacy_policy.html`) at a public link, e.g. GitHub Pages or store.xv-cinematiq.com/privacy.
