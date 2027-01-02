# NetMonster 5.5.0 — Google Maps on re-signed builds (NM-001)

Package: `cz.mroczis.netmonster`
Version: `5.5.0` (version code 289, base APK SHA-256
`ef3280991d5a71a19c1f70f8c86b568f364e062b24ad49165bdbf8e21457d64a`).
Original signing certificate: SHA-1 `0462774e7e6528e8e9b54dce5824f8115434eb7c`,
SHA-256 `792fc603f666db809d71b5e717c43ebf8b0cb076423bebe5ff484da94766c98b`.

## Symptom

The Map tab uses the Google Maps SDK (`com.google.android.geo.API_KEY`
`AIzaSyAaQ8_OCEcRi1BCa6cYiAnC6eVxjHGjFkU`). Google Play services requests the
Maps API token in the GMS process and reads the caller's signing certificate
there; Google validates that certificate against the embedded Maps API key.
A re-signed build carries the patcher's certificate instead of NetMonster's,
so Google rejects the pair: GMS logs `Error requesting API token` /
`INVALID_ARGUMENT` (`Authorization failure` in the app log) and the map stays
blank. The former default **Fix Google Maps** patch spoofed the certificate
inside the app process and injected an optional `mapsApiKey`, which cannot
help because GMS reads the real certificate in its own process. That patch,
its `mapsApiKey` option and the `NetMonsterHelper` extension were removed —
recorded as `NM-001` in `docs/PATCH_QA_BUGS.md`.

## Fix: MicroG-RE support

The opt-in **MicroG-RE support** patch redirects Google Play Services to MicroG
(Morphe MicroG 8 / MicroG-RE / custom vendor group ID) with package and
signature spoofing, so MicroG presents the spoofed stock certificate digest
with NetMonster's Maps API key and renders the map through MicroG's Mapbox-based
maps module (`org.microg.gms.maps.mapbox.GoogleMapImpl`) instead of Google Play
services.

### Fingerprints (NetMonster 5.5.0, R8-obfuscated)

- Play Services availability: `Lasko;->jtmfsm(Landroid/content/Context;I)I`
  (`GooglePlayServicesUtilLight.isGooglePlayServicesAvailable`, pinned by
  class, name, signature, `public static`, and the `GooglePlayServicesUtil` /
  `com.google.android.gms` / `com.google.android.gms.version` strings) —
  patched to `return 0`.
- Certificate verifier: `Lgusrzhoxu;->onjfe(Landroid/content/pm/PackageInfo;Z)Z`
  (`GoogleSignatureVerifier.zza`, pinned by class, name, signature, `public
  static final`) — prepends a check that returns `true` for the configured
  MicroG vendor package (`app.morphe.android.gms`, etc.).
- No `androidx.credentials` classes are bundled, so the shared Credential
  Manager hooks are skipped.

The shared `rewriteMicroGStrings` pass rewrites the GMS package, permission
(`com.google.android.gms.permission.AD_ID` → `app.morphe.android.gms.permission.AD_ID`),
service-action and content-authority literals. `microGResourcePatch` adds the
MicroG queries, `org.microg.gms.permission.FAKE_PACKAGE_SIGNATURE` and the
spoof metadata:
`app.morphe.android.gms.SPOOFED_PACKAGE_NAME=cz.mroczis.netmonster`,
`app.morphe.android.gms.SPOOFED_PACKAGE_SIGNATURE=0462774e…`,
`app.morphe.MICROG_PACKAGE_NAME=app.morphe.android.gms`.

### Runtime verification

Emulator-5562 (Android 16, API 36, x86_64) with **Morphe MicroG 8.0.2**
(`app.morphe.android.gms`, downloaded from
`https://github.com/MorpheApp/morphe-microg/releases/download/8.0.2/microg-8.0.2.apk`)
and the MicroG account restored. Patched base + `config.arm64_v8a` +
`config.xxhdpi` splits, signed with a test key, installed with
`install-multiple`.

- Cold launch: `TotalTime=884 ms`, `MainActivity` resumed, no PairIP or
  license logs, no crash.
- Static (patched binary): `asko.jtmfsm` begins `const/4 v0, 0x0 / return v0`;
  `gusrzhoxu.onjfe` returns `true` for `app.morphe.android.gms`; manifest
  metadata and permissions as listed above.
- Runtime: `GmsMapCreator: Mapbox-based Map initialized (preferred renderer was 0)`,
  `SpoofUtils: package signature of cz.mroczis.netmonster spoofed to 0462774e7e6528e8e9b54dce5824f8115434eb7c`,
  `Mbgl-HttpRequest: [HTTP] Request was successful (code = 200)` for
  `https://tiles.openfreemap.org/planet/...`, `GmsMap: Executing scheduled
  onMapLoaded callback`. The Map tab renders roads, water and labels via
  MapLibre/Mapbox; no `Authorization failure` or `INVALID_ARGUMENT`.
- Verified with **MicroG-RE support only** (Bypass PairIP pulled in as a
  dependency, base+default patches disabled) and with the default patch set
  plus MicroG (`Bypass PairIP`, `Unlock Premium`, `MicroG-RE support`) after
  the old Fix Google Maps patch was removed — both render the map identically.

Screenshots: `~/.cache/netmonster-microg-research/map-microg3.png` (MicroG-only)
and `~/.cache/netmonster-microg-research/map-combo.png` (default + MicroG).

### Notes

- The emulator's global HTTP proxy (`settings put global http_proxy
  10.0.2.2:8947`) was cleared before the map test; with the dead proxy left on,
  Mapbox logged `Failed to connect to /10.0.2.2:8947` and the map stayed blank —
  that is an emulator setup artifact, not the patch.
- The emulator's stock GMS logs `Error requesting API token.
  StatusCode=UNAVAILABLE` (no Google network/Play cert), so the failure mode is
  the same class as the real-device `Authorization failure`; stock NetMonster
  on the emulator also shows a blank map on the first launch.
- MicroG-RE 7.6.2 crashes in its Mapbox `GoogleMapImpl` (`std::bad_alloc`) per
  the WiFi Map investigation; Morphe MicroG 8.0.2 is the tested provider.
- Real device (Samsung SM-A135F, Android 14, armeabi-v7a) was not tested in
  this pass because it already had stock NetMonster 4.0.5 installed under the
  original signature; the patch targets 5.5.0 only.
