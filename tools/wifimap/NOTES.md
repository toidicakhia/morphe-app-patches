# WiFi Map 8.6.83 — DexProtector native patch notes

Reference notes for `WiFiMapNativePatch.kt`. Everything below was verified
against the APKPure XAPK for `io.wifimap.wifimap` 8.6.83 (versionCode 9510):

- Base APK SHA-256: `bed30404b87ca000ff856b70f627e56e96f038ab4b9b34a975d8db3802dc739f`
- `lib/arm64-v8a/libdexprotector.so` SHA-256: `7f1f47cddeb0a894d3c89cb37f6ab0fada5b9e0d815b1881b7684759ea8e0a48`
- Signing certificate SHA-256: `8adafcc95451733230781b8664365407e2b464d6534d48874206ed5f3ee15a67`

## Why a native patch is needed

The app code is not in the outer `classes*.dex`; `MainActivity` and the rest of
the business code are packed in `assets/assets.dat` and loaded by DexProtector's
runtime engine (`libdexprotector.so` → unpacked `libdp` image). `libdp` derives a
32-byte master key from:

1. static salt/IKM embedded in `libdp`,
2. the APK signing block (v2/v3 certificate, AES-KWP unwrap material),
3. the first 1024 bytes of each outer `classes*.dex` (9 files),
4. the unpacked `libdp` image itself (integrity hash).

After key derivation `libdp` checks a 4-byte tag derived from the master context
against `22 d1 34 f4` and later authenticates `assets/assets.dat` with a MAC. Any
re-signed/repacked APK changes (2)/(3) and fails these checks, so the Java
`ProtectedWiFiMapApplication.b()` signature bypass alone is not enough.

## Recovered master key

```
b7905bffb278f08291ca1012a98025c5763bd0089fc4433da79d54bd239cfec5
```

Computed offline from the original APK (the runtime flips `IKM` byte 55 with
`^1` and byte 58 with `^0xab` before the HKDF chain; the tag check passes with
the key above). Decrypting `assets/assets.dat` with this key yields:

- `bootstrap.dex` (1,708 bytes),
- `protected_00.dex` (17,246,699 bytes, 9,661 classes, 41,828 methods; contains
  `io/wifimap/wifimap/main/view/MainActivity`),
- `protected_01.dex` (17,409,532 bytes fallback classes).

Business ChaCha20 key/nonce (rounds=8): `0c07f5f006020db404bbecdea5cde88e98e855011f4c9acdbd6afd1db642b61e`
/ `db13582ca5db9e9fc96c84a2`.

## `libdp` runtime patches (offsets inside the unpacked image)

| Address | Word | Effect |
| --- | --- | --- |
| `0x48ce8` | `0x52800000` | `mov w0, #0` — force the environment gate at `0x5e72c` to pass |
| `0x48d24` | `0x2a1f03e8` | `mov w8, wzr` — force the checker loop to branch to `0x48dec` |
| `0x48dec` | `0x1400006d` | `b 0x48fa0` — skip the anti-tamper check chain |
| `0x49278..0x49290` | 7 words (see stub) | after the hidden-image mix, copy the 32-byte master key from `libdp+0xae218` into the context at `sp+0xb8` and branch to `0x4930c` |
| `0x24fc8` | `0x14000003` | `b 0x24fd4` — skip the signer-count check in the APK signing-block validator (same gate as x86_64 `0x905c6`) |
| `0x25064` | `0xd503201f` | `nop` — force the SipHash compare in the signing-block validator to take the success path (same gate as x86_64 `0x90942`) |
| `0x4075c` | `0x14000004` | `b 0x4076c` — select the real native dispatcher (`0x40cc0`) instead of the poison JNI `CallStaticObjectMethod` pointer at `[jniEnv+0x390]` (same gate as x86_64 `0x53ba8`) |
| `0x49af8` | `0x14000007` | `b 0x49b14` — skip the zero-mix poison on the entry self-hash mismatch (same gate as x86_64 `0x7300c`) |
| `0x4925c` | `0x14000007` | `b 0x49278` — unconditional jump to the master-key context block, skipping the mismatch mix (same gate as x86_64 `0x72332`) |
| `0x497d0` | `0x14000009` | `b 0x497f4` — skip the 7-call mismatch response chain (same gate as x86_64 `0x72d5b`) |
| `0x6c9a4` | `0xaa0903ee` | `mov x14, x9` in the dex-container loader (`0x6c7b8`): make the expected image XXH64 equal to the computed one so the record loop takes the match path (same gate as x86_64 `0x94b89..0x94bd2`) |
| `0x83c5c` | `0xd503201f` | `nop` — force the class-loader image XXH64 compare (`0x83c58 cmp x0,x8; b.ne 0x83ca0` in `0x83afc`) to fall through to the match path (same gate as x86_64 `0xa50dd`) |
| `libdp+0xae218` | master key | constant consumed by the stub |

The stub at `libdexprotector.so+0x80200` is called from the outer `JNI_OnLoad`
(instead of `blr x8` at `0x488`). It derives the `libdp` base as
`entry - 0x486b0`, temporarily `mprotect`s the text pages containing the patched
code (`base + 0x48000` length `0x3000`, `base + 0x24000` length `0x2000`,
`base + 0x40000` length `0x1000`, `base + 0x6c000` length `0x1000`,
`base + 0x83000` length `0x1000`), applies the table above, writes the master
key, restores the text protection and `br x16` to the real entry with
`x0`/`x1` preserved.

arm64 XXH64 helper is at `libdp+0x99e94` (hashing `image[0..0xa1370]`); the
dex-container loader `0x6c7b8` (called from entry `0x49b50`) and the
class-loader/setup function `0x83afc` (called from entry `0x49ba0`) are the
analogues of x86_64 `0x94940` and `0xa4f80`.

The outer ELF gets a ninth `PT_LOAD` at file offset `0x74000` / vaddr `0x80000`
because the original program-header table has no spare slot; `e_phoff`/`e_phnum`
and `PT_PHDR` are relocated there. The new segment is `R|X` and contains the
relocated headers, the stub and the write table.

## Validation done offline

- Unit tests: `WiFiMapNativePatchTest` checks the ELF relocation, branch and
  rejection of unknown builds.
- Unicorn emulation of the patched `libdexprotector.so` stub: applies all writes
  and returns to the original `libdp` entry with registers restored.
- Full Unicorn emulation of `libdp` with the patch and a fake repacked APK
  (one byte flipped in `classes.dex` + both signing-certificate copies): master
  context, tag check, asset MAC and entry stages pass.
- Morphe Desktop patch run on the stock XAPK succeeds and produces
  `libdexprotector.so` bytes identical to the tested patched library.

Not yet validated: installation and runtime on a real Android arm64 device (the
x86_64 emulator cannot run the stock arm64 DexProtector native libraries because
the loader derives its key from linker bytes and libdp's custom loader is
arm64-only). Check on device: app starts without `MessageGuardException`, the
main screen loads, and ad/telemetry patches behave as expected.

### arm64 runtime diagnostics under Berberis (x86_64 Android 16 emulator)

With the 0x80000 `PT_LOAD` stub it is possible to instrument the ARM64 outer
loader under Berberis (the emulator's aarch64 translation) via raw `svc` file
logging. Findings:

- the constructor at `0x380` calls `0x2454`; stock arm64 returns `-1` under
  Berberis, so `JNI_OnLoad` returns `-500` (`Bad JNI version`);
- `0x2240` (`/proc/self/stat` parse) and `0x2378` (auxv/phdr/dynamic → `r_debug`)
  return values that make the VM parser `0x938` at `0x12b0` produce garbage on
  Berberis (mmap length `0x121e0a4ef` instead of `0xbc000`);
- feeding `0x2378` a synthetic `r_debug` (`r_version=1, r_map=0, r_brk=<ret>`)
  makes `0x12b0` parse correctly (mmap `0xbc000`, 4 `0x1c7c` unwrap calls) and
  return success;
- `0x169c` then fails because the second relocation pass `0x1840` cannot resolve
  symbols inside the unpacked image on Berberis. The emulator therefore cannot
  validate the arm64 path end-to-end; real-device testing is still required.

## x86_64 (WiFi Map 8.6.83, `split_config.x86_64.apk`)

`lib/x86_64/libdexprotector.so` (SHA-256
`476733d6502fb62f30126a69764e608355811f5a131fea8e984a5b34f4bcd26e`,
500729 bytes) uses the same 64-bit DexProtector scheme but different offsets:

- outer `JNI_OnLoad` at `0x550`; hook site at `0x566`
  (`test rax,rax; je +0x1d` -> 5-byte `call stub`);
- new `PT_LOAD` at file offset/vaddr `0x84000`, stub at `0x84200`;
- `libdp` base = entry - `0x71dd0`; hidden image size `0xcc000`;
- runtime patches written by the stub:
  - `0x726f4` tag-KDF call replaced by a helper that copies the original
    master key into the context and calls `0x67200`;
  - `0x72332`, `0x72697`, `0x7300c` self-hash `je` turned into unconditional
    `jmp` (same as a matching hash);
  - `0x72d5b` mismatch-response `je` turned into `jmp` to `0x72345`;
  - inside `0x8fe30` (APK signature validator): `0x90942/0x90943` SipHash
    mismatch branch `nop`ed and `0x905c6` signer-count `ja` turned into `jmp`;
  - `0x53ba8` native-dispatch table `je` turned into `jmp` so the real
    DexProtector native dispatcher (`0x54110`) is picked instead of the poison
    JNI `CallStaticObjectMethod` pointer (`jniEnv+0x390`);
  - `0x94b89..0x94bd2` forces the dex-container integrity loop to the match
    result (method table entries stay valid, no rewrite);
  - `0xa50dd` libdp-image hash `jne` noped so the JNI/class setup at `0x65430`
    (class loader, `mprotect`, native registration) runs before the protected
    dexes are added.
- master key is the same `b7905bff...` as arm64 (derived by offline
  decryptor using IKM byte 55 ^= 1, byte 58 ^= 0xab; tag `22d134f4` passes).
- business_subkey derived at runtime (`d9b905d4...`) matches the offline one.

Validation on x86_64 API-36 emulator (Berberis):
- patched x86_64 APK installs, launches and stays on
  `io.wifimap.wifimap/.main.view.MainActivity`; no `TerminateException`, no
  SIGSEGV, no `MessageGuard` after 20+ seconds (both trace stub and final
  minimal 744-byte stub).
- armv7 (armeabi-v7a, `libdexprotector.so` SHA-256
  `37a7c14046ac89d197cba47185acf68df41656f5dee6a81676d54194ca0cfc10`) not
  yet patched; its loader path uses Thumb/NEON code and Unicorn's ARM backend
  lacks NEON, so a Thumb-level decoder/hook or real device work is needed.

## armeabi-v7a (research in progress)

`lib/armeabi-v7a/libdexprotector.so` (SHA-256
`37a7c14046ac89d197cba47185acf68df41656f5dee6a81676d54194ca0cfc10`,
406026 bytes, ELF32 ARM/Thumb) uses the same DexProtector scheme with a
manual loader:

- outer loader entry `0x1914` (Thumb) unpacks the hidden image and returns
  the hidden `libdp` entry pointer via the fini/relocation list.
- Unpacked `libdp` image: 528384 bytes (`0x81000`), hidden entry offset
  `0x3cec8` (Thumb, returned pointer `base + 0x3cec9`), dynamic table at
  `0x789a0`, PLTGOT `0x78ad0`, needed libraries `libc.so`, `liblog.so`,
  `libandroid.so`.
- Key material block at `0x7a1a7`: salt (32 bytes), IKM (64 bytes at
  `+0x21`), expected tag `22 d1 34 f4` at `+0x61`, wraps at `+0x1e1`
  (240 bytes). Values are identical to the arm64/x86_64 image.
- Tag check: `0x3d95a..0x3d9ca` builds `check_info = 0x91a4fb076b659459`,
  calls `0x5505c(ctx @ sp+176, info, 8, out, 4)` and compares the 4-byte
  result with `config+0x61`; mismatch calls `0x182b0(11)` /
  `0x18124`.
- Master ctx construction: `0x55036(salt, 32, ikm, 64, out @ sp+176)`;
  optional `0x440ac(ctx)` when `config[0x21]&1`; optional
  `0x55140(ctx, config+0x65..68 = 9 dex files)` when `config[0x31]&1 == 0`;
  then `0x44b14(ctx)` (mixes APK/signature/linker material).
- Two hash/anti-tamper checks are visible before the tag check:
  - `0x3d164..0x3d522` hashes memory and on mismatch increments
    `config[0x2f]` and calls `0x4fcc0`;
  - `0x3d5da..0x3d946` (uses the same mix constants
    `0xddd357d1a6b9f967`, `0xd316983fa8218e04`, `0xc31c8e3cbf31841a`,
    `0xc2c55dd1b8afee73`) hashes memory and on mismatch calls
    `0x55084` (mix with `0x07ffcfc433e03432`) with a zero byte, poisoning
    the master ctx so the tag check fails.
- Emulator note: the outer loader’s relocation resolver needs the Android
  linker `r_debug->r_map` link_map entries for libc/liblog/libandroid; a
  null link_map fails at `0x112c` (symbol binding check) with 0. Forcing
  the relocation validator to pass and skipping the ELF init callbacks in
  the emulator was enough to get the hidden entry pointer and dump the
  decrypted `libdp` image (`/tmp/wifimapANOGzO/libdp_armv7.bin`).
- Implemented `armeabi-v7a` native patch (`WiFiMapNativePatch.kt`):
  - appends a 10th `PT_LOAD` segment at file/vaddr `0x70000` (R|X,
    align `0x4000`) holding the relocated program-header table at
    `0x70000` and a 616-byte Thumb-2 stub at `0x70200`;
  - points `e_phoff=0x70000`, `e_phnum=10` and `PT_PHDR` at the new table;
  - replaces the 4 bytes at `JNI_OnLoad+0x1a` (`0x30a`, original
    `movs r1,#0; movs r6,#0`) with a Thumb `bl 0x70200`.
  - The stub derives the libdp base from the entry pointer in `r2`
    (`(r2 & ~1) - 0x3cec8`), `mprotect`s `base+0x3d000`, `base+0x1c000`,
    `base+0x24000`, `base+0x3e000`, `base+0x51000` and `base+0x72000`
    to RWX, writes `movs r0,#0` (0x2000) at `base+0x3d512` and
    `base+0x3d944` to suppress both hash-mismatch branches, patches the
    APK signing-block validator (mirroring arm64/x86_64): `base+0x1c710`
    `bhi.n +2` -> `b.n +2` (0xe002) to skip the signer-count check and
    `base+0x1c784` `bne.w` -> `nop.w` (0xf3af 0x8000) to force the
    SipHash compare to match, forces the dex-container image-hash checks
    to match (`base+0x246b0` `clz r4,r4` -> `movs r4,#32; nop` =
    0xbf002420 and `base+0x246e4` `orrs.w r5,r0,r1` -> `movs r5,#0; nop`
    = 0xbf002500), forces the class-loader image-hash compare to match
    (`base+0x51d8a` `bne.n 0x51dc4` -> `nop` = 0x483bbf00 keeping the
    following `ldr`), skips the entry self-hash mismatch responses
    (`base+0x3e048` `beq.n 0x3e066` -> `b.n 0x3e066` = 0xe00d, avoiding
    the 7-call poison chain at 0x3e04a, and `base+0x3e3f8` `beq.n
    0x3e40c` -> `b.n 0x3e40c` = 0xe008, avoiding the zero-mix 0x55084 at
    0x3e408), forces the native-dispatch selection to the real dispatcher
    (`base+0x720dc` `cbz r0, 0x720e6` -> `b 0x720e6` = 0xe003; the
    matching branch at 0x720e6 loads the PC-relative real dispatcher
    `0x724dd` instead of the poison JNI `CallStaticObjectMethod` pointer
    at `[env+0x1c8]`, the same gate as x86_64 0x53ba8 / arm64 0x4075c),
    copies a 104-byte Thumb block to `base+0x3d95a` that stores the
    original master key at `[sp,#176..204]`, restores `r5` from
    `[sp,#72]`, and branches to `base+0x3d9ca`, restores RX on all pages
    and sets `r1=r6=0` before returning to `blx r2`.
- The signing-block validator error codes on armv7 (`0x2d2`, `0x2ca`,
  `0x2c9`, `0x2ce`, `0x2cc`, `0x2ee`, `0x2d1`) and the 64-bit
  constant `0x9c86dad541d663d6` were found at `0x1c1ce..0x1c2f0`; the
  signer-count check is `cmp r0,#3; bhi 0x1c718` at `0x1c70e` and the
  SipHash compare is `orrs r0,r1; bne.w 0x1c960` at `0x1c782`.
- The armv7 XXH64 helper is at `libdp+0x1f4fc` (hashing `image[0..0x75aa0]`).
  Its two image-hash consumers are the dex-container loader `0x24518`
  (XXH64 at `0x24644`, record loop at `0x24694..0x246f2` comparing
  `[r6,#24]/lr` against `sl/r8`, mismatch branch `0x246bc` and the
  post-loop `orrs.w`/`moveq` match flag at `0x246e4..0x246ec`) and the
  class-loader/setup function `0x517d4` (XXH64 at `0x51d7c`, compare at
  `0x51d84..0x51d8a`). They are the armv7 analogues of arm64 `0x6c7b8` /
  `0x83afc` and x86_64 `0x94940` / `0xa4f80`.
- The armv7 native-dispatch selection gate is inside the `0x71e38`
  function at `0x720dc`: after `bl 0x1d3a8` it does `cbz r0, 0x720e6`;
  the zero branch loads a PC-relative real dispatcher literal
  (`0x724dd` = `[0x72130] + 0x720ec`) while the non-zero branch fetches
  the poison JNI `CallStaticObjectMethod` pointer `[env+0x1c8]` (32-bit
  JNI slot 114). It is the armv7 analogue of x86_64 `0x53ba8` / arm64
  `0x4075c`.
- Unicorn checks: stub patches libdp as expected (0x3d512/0x3d944,
  0x1c710, 0x1c784, 0x246b0, 0x246e4, 0x51d8a, 0x3e048, 0x3e3f8,
  0x720dc); injected Thumb block writes `b7905bff...cfec5` at `sp+176`
  and lands at `0x3d9ca`; patched `JNI_OnLoad` runs the stub before
  `blx r2` and returns 4.
- Morphe CLI applied the native + signature + ad-ID patches to the
  armeabi-v7a XAPK cleanly with the v3/v4/v5 stubs embedded.
- Real-device validation (Samsung SM-A135F, Android 14/armv7-only, Android
  selects `primaryCpuAbi=armeabi-v7a` for this APK): the v5 stub/100-byte
  block crashed the app with `SIGSEGV` at `libdp+0x3d9d0`
  (`ldr r0, [r5, #0]`, fault addr 0) right after branching to `0x3d9ca`.
  The original tag-check block did `ldr r5, [sp, #72]` at `0x3d98c` on
  every path; the injected block skipped it, leaving `r5` (the JNIEnv /
  application context pointer consumed at `0x3d9d0`) uninitialised and
  returning the stub's untouched `r5` from `JNI_OnLoad`. Fix: the injected
  block is now 104 bytes and ends with `ldr r5, [sp, #72]; b.w 0x3d9ca`
  (same as the skipped block, before its tag-compare branch). With that
  fix the patched armv7 APK installs and reaches the WiFi Map onboarding
  screen (`MainActivity` displayed, no crash in logcat) on the real
  device.

## Google Maps SDK authorization on re-signed builds (fixed by MicroG-RE support)

The map screen on 8.6.83 uses the Google Maps SDK for Android
(`com.google.android.gms.maps.MapView`, `kh0.c`/`kh0.e`; `kh0.f` calls
`MapsInitializer.initialize`) for the "Google maps" map mode; the app also
ships a GLOBMAP/GLMap vector engine (`libglmap.so`, `globus.glmap.GLMapView`,
`gh0.g`) for its other map modes. The Google Maps SDK needs an API token
issued by Google Play services, which the app requests from GMS's
`com.google.android.gms.maps.auth.ApiTokenService`
(`ApiTokenChimeraService`). GMS reads the calling app's signing certificate
**in the GMS process** (`cmuz.a` → `azqn.k` →
`PackageManager.getPackageInfo(pkg, GET_SIGNING_CERTIFICATES)`), sends it with
the manifest's `com.google.android.geo.API_KEY`
(`AIzaSyBhe5w4ATTBB-IJDZwhYDBx_q_UX4jyx24`, also in
`res/values/strings.xml` and the `place_search` remote-config default) to
Google, and returns the API token or an error code. Google validates the
key/certificate pair server-side.

- Patched/re-signed build (Morphe key, cert SHA-1
  `61:C3:37:DD:C1:29:36:6B:73:FD:31:9A:9A:79:92:D3:08:8C:73:61`): the app
  logs `Google Android Maps SDK: Authorization failure. … API Key:
  AIzaSyBhe5w4ATTBB-IJDZwhYDBx_q_UX4jyx24 … Android Application
  (<cert_fingerprint>;<package_name>): D4:98:F7:18:8B:BE:00:99:36:8C:FA:47:E6:8B:C6:EA:F3:BE:6B:6F;io.wifimap.wifimap`
  and GMS logs `Google Maps Android API … Error requesting API token.
  StatusCode=INVALID_ARGUMENT`. The map stays blank (dark grey) with no error
  dialog; tiles and markers are never rendered.
- An in-app certificate spoof (e.g. `SignatureSpoof`, rewriting
  `PackageInfo.signatures`/`SigningInfo` in the app process) does **not** help:
  the certificate that matters is the one GMS reads in its own process.
- Stock 8.6.83, same device, same GMS (`PrebuiltGmsCore` 25.26.35, maps
  renderer 264320701): the map renders normally ("93 WiFi lân cận", tiles and
  markers), and neither log line appears. The device has working internet
  (tiles resolve and the stock app renders them), so this is not a network or
  GLMap renderer issue.
- Consequence without the fix: a patched 8.6.83 build shows a blank map
  unless it is given a Google Maps API key that accepts the re-signed
  certificate (e.g. a key without Android-app restrictions, or one restricted
  to `io.wifimap.wifimap` + the re-signed SHA-1). No such key is available to
  the patch bundle. Everything else (startup, onboarding, account, Wi-Fi
  lists, app features) works.
- Investigated fix that is not shipped: a `mapsApiKey` patch option replacing
  the key in the manifest/remote config. It needs a valid key to be useful and
  could not be validated; none was embedded in the bundle.
- Shipped fix: the opt-in **MicroG-RE support** patch (`default = false`)
  redirects Google Play Services to MicroG (Morphe MicroG 8 / MicroG-RE /
  custom vendor group ID) with package and signature spoofing. MicroG then
  renders the map through its Mapbox-based maps module instead of Google Play
  services.
  - Hooks `GooglePlayServicesUtilLight.isGooglePlayServicesAvailable(Context, int)`
    to return 0 and `GoogleSignatureVerifier.zza(PackageInfo, boolean)` to
    accept the configured MicroG vendor package; adds the manifest queries and
    the `SPOOFED_PACKAGE_NAME` / `SPOOFED_PACKAGE_SIGNATURE` metadata
    (`io.wifimap.wifimap`, stock cert SHA-1
    `d498f7188bbe0099368cfa47e68bc6eaf3be6b6f`).
  - Verified on Samsung SM-A135F (Android 14, armeabi-v7a) with the patched
    armv7 XAPK (4 patches: Bypass DexProtector native integrity checks, Bypass
    signature check, MicroG-RE support, Remove ad ID permissions) and Morphe
    MicroG 8.0.2 (`app.morphe.android.gms`): logcat shows
    `GmsMapCreator: Mapbox-based Map initialized (preferred renderer was 0)`,
    `SpoofUtils: package name of io.wifimap.wifimap spoofed to io.wifimap.wifimap`,
    Mapbox tile requests and screenshots with tiles, labels, POIs and the
    location marker; no `Authorization failure` / `INVALID_ARGUMENT`.
  - MicroG-RE 7.6.2 crashes inside MicroG's Mapbox
    `GoogleMapImpl.getLowestAnnotationLayerId` (`std::bad_alloc`); Morphe
    MicroG 8.0.2 is required. A re-signed build without MicroG still shows a
    blank map.
