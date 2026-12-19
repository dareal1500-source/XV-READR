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
| Messages → Other in-app messages (Lil XV chats, studio tool inputs, pinned facts) | Yes | No (sent to Anthropic as a service provider that runs Claude for us; that is not "sharing" under Play's definition) | Optional (only if the user uses Lil XV) | App functionality |
| App info and performance → Other (AI usage counts per device, reported AI replies) | Yes | No | Required when Lil XV is used | App functionality, Fraud prevention / security (daily limits) |
| Audio → Voice recordings | Only if the user clones their own voice | To the voice provider the user connects | Optional | App functionality |
| Photos and videos | Only if the user clones their own likeness | To the avatar provider the user connects | Optional | App functionality |
| Financial info | **No** (payments happen on the web portal) | No | — | — |

**Other declarations**
- Ads: **Contains ads: Yes.** The free Lite tier shows XV promos and paid ads from other businesses, served by our own server and always labeled Sponsored. No third-party ad SDKs.
- AI-generated content: Lil XV (Claude by Anthropic) generates text. Every reply has an in-app **Report** button (Play's AI-Generated Content policy); reports go to `/v1/chat/report` and the owner reviews them at `/v1/admin/ai`.
- Target audience: 18+.
- Financial features: none in the app; purchases handled on the external web portal.
- Privacy policy URL: https://xv-cinematiq-api.xvindustries.workers.dev/privacy (also bundled in the app as `assets/privacy_policy.html`).
