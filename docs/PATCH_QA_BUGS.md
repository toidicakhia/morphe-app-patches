# Patch QA bugs

Bugs found during patch QA, with fix status.

| ID | App | Version | Patch | Bug | Status |
|---|---|---|---|---|---|
| WARP-001 | 1.1.1.1 | 6.38.12 | Disable analytics / telemetry | `zzdq.<init>` returned before assigning its final fields, leaving `AppMeasurementSdk` null; `AnalyticsConnectorImpl.<init>` threw an NPE and the app died right after onboarding (`Failed to initialize Firebase` on every cold start). | Fixed (5b25da8) |
| WARP-002 | 1.1.1.1 | 6.38.12 | Hide upsell and referral UI | Upsell stayed visible: the Settings `Upgrade to WARP+` banner and referral card, the Account upgrade subtitle / `Upgrade to UNLIMITED` / share row, and drawer upsell copy. | Fixed (5b25da8) |
| WARP-003 | 1.1.1.1 | 6.38.12 | Tunnel protocol picker | The picker checkmark stayed on `Auto`: the forced protocol was written to `AppConfiguration` but `WarpDataStore.e()` (`user_forced_tunnel_protocol`) still returned the stock value. | Fixed (5b25da8) |
| L114 | Locket Widget | 2.6.2 | VIP auto-save | The prompt showed the raw UID (`XHa9pQI8KT6bPhA77aFM`) instead of the friend name `Lin` and would create `Pictures/Locket/<UID>`. Needs an emulator retest and stock comparison. | Fixed (02c029a) |
| NM-001 | NetMonster | 5.5.0 | Fix Google Maps | Default build spoofs signing certificate `E9:4E…`, but Google rejects the embedded API key (`INVALID_ARGUMENT` / `Authorization failure`) and the map stays blank. The custom `mapsApiKey` option is injected correctly, but a valid key was unavailable to test. | Unfixed |
