# Personal and Business access

This guide separates **what your app does** from **which Spotify access mode the app is granted**. Personal and Business describe access tracks for the **same Spotify Web API**; they are not different endpoint families or alternate SDKs. OAuth flow and scopes remain separate decisions.

Spotify's current terminology is **Development Mode** for a personal/development app and **Extended Quota Mode** for an app approved for wider use. Spotify's dashboard and policy pages are authoritative; review them before creating or distributing an app.

| Personal / Development Mode | Business / Extended Quota Mode |
| --- | --- |
| For learning, prototyping, or accessing/managing data in a small app. | For an app intended for a wider audience after Spotify review. |
| The app owner needs Spotify Premium; an app can have up to five authorized users, who may need to be allowlisted. Since July 2026, developers can create up to 25 Client IDs; development quotas are counted per developer account and shared across those apps. | Approval removes the development-mode allowlist/user cap and grants a higher rate limit, subject to Spotify's current criteria and policy. |
| Access is limited to a smaller supported endpoint set. Confirm current endpoint restrictions and user eligibility in the Dashboard. | Spotify's February 2026 migration guide says Extended Quota apps are not affected by those Development Mode endpoint changes; they still use the same Web API. |
| Good for the owner smoke test and single-account hobbyist tools. | Appropriate only when the app is eligible and approved for the intended distribution/use. |

Do not treat “Business” as a switch that makes a personal app's endpoints available. Both modes use the Spotify Web API, with endpoint access, quota, user eligibility, and distribution rules controlled by Spotify. Business access is not a workaround for user consent, brand, or policy requirements.

For wider access, follow the current quota-mode page and Dashboard process. Spotify evaluates each application against its current criteria and Developer Policy; filing a request is not approval.

## SDK support status (read before coding)

Spotify's February 2026 Development Mode changes replace playlist `/tracks` routes with `/items`, change playlist response fields, move playlist creation to `/me/playlists`, and replace per-type library save/remove/contains operations with URI-based `/me/library` operations. The library limit is 40 URIs per request; search defaults to 5 results and accepts at most 10. Extended Quota apps retain the legacy behavior described by Spotify.

The upcoming SDK update will use the current routes and retain deprecated source-level aliases, without undocumented fallbacks. Exact Kotlin API names and the release version are not yet available; 4.1.3 does not automatically acquire these changes. Consult the [migration guide](migration-4.1.3.md) and SDK release notes before upgrading.

If a call returns `403`, check the endpoint's current availability for the app's mode and the user's access. More scopes do not grant endpoints withheld by an app access mode.

## Official sources

- [Spotify quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes)
- [Spotify's developer access and platform security update (February 2026)](https://developer.spotify.com/blog/2026-02-06-update-on-developer-access-and-platform-security)
- [Spotify's July 2026 quota and app-limit changes](https://developer.spotify.com/documentation/web-api/references/changes/july-2026)
- [Spotify's February 2026 Development Mode migration guide](https://developer.spotify.com/documentation/web-api/tutorials/february-2026-migration-guide)
- [Spotify Developer Policy](https://developer.spotify.com/policy)
