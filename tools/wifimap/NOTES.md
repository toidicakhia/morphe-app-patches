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
| `libdp+0xae218` | master key | constant consumed by the stub |

The stub at `libdexprotector.so+0x80200` is called from the outer `JNI_OnLoad`
(instead of `blr x8` at `0x488`). It derives the `libdp` base as
`entry - 0x486b0`, temporarily `mprotect`s the text page containing the patched
code (`base + 0x48000`, length `0x3000`), applies the table above, writes the
master key, restores the text protection and `br x16` to the real entry with
`x0`/`x1` preserved.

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
    mismatch branch `nop`ed and `0x905c6` signer-count `ja` turned into `jmp`.
- master key is the same `b7905bff...` as arm64 (derived by offline
  decryptor using IKM byte 55 ^= 1, byte 58 ^= 0xab; tag `22d134f4` passes).
- business_subkey derived at runtime (`d9b905d4...`) matches the offline one.

Validation on x86_64 API-36 emulator (Berberis):
- patched x86_64 APK installs and runs far into DexProtector init: all
  integrity checks above are bypassed, self-hash branches and signature
  validator return success, stage keys match offline derivation.
- Runtime still terminates later in DexProtector: after loading
  `protected_01.dex` (the 153-class dex whose first class is named by the
  hash token `H28CD6A2...`) the class loader cannot find
  `io/wifimap/wifimap/LibWiFiMapApplication`; need to identify why the
  9661-class `protected_00.dex` is not added before that lookup.
- armv7 (armeabi-v7a, `libdexprotector.so` SHA-256
  `37a7c14046ac89d197cba47185acf68df41656f5dee6a81676d54194ca0cfc10`) not
  yet patched; its loader path uses Thumb/NEON code and Unicorn's ARM backend
  lacks NEON, so a Thumb-level decoder/hook or real device work is needed.
