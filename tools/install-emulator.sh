#!/usr/bin/env bash
# Install a Morphe-patched Locket 2.4.1 base APK on an x86_64 emulator.
#
# The APKMirror 2.4.1 set is split (base__abi, base__density) and Morphe
# rewrites the patched base versionCode to 2147483647, so stock splits
# (versionCode 676) are rejected by install-multiple. This rebuilds the
# x86_64 + xxhdpi splits with matching versionCode, signs everything with
# the debug key, and installs all three APKs.
#
# Usage: tools/install-emulator.sh <patched-base.apk> <serial> [split-dir]
#   split-dir defaults to /tmp/opencode/zflip241 (dir holding the stock
#   split_config.*.apk files from the APKMirror download).
set -euo pipefail

PATCHED=${1:?usage: install-emulator.sh <patched-base.apk> <serial> [split-dir]}
SERIAL=${2:?usage: install-emulator.sh <patched-base.apk> <serial> [split-dir]}
SPLIT_DIR=${3:-/tmp/opencode/zflip241}
SDK=${ANDROID_HOME:-/home/tdck/Android/Sdk}
BT=$SDK/build-tools/36.0.0
KS=${KEYSTORE:-/home/tdck/.android/debug.keystore}
WORK=$(mktemp -d /tmp/opencode/locket-install.XXXXXX)

sign() { "$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out "$2" "$1" 2>/dev/null; }

"$BT/zipalign" -f 4 "$PATCHED" "$WORK/base-aligned.apk"
sign "$WORK/base-aligned.apk" "$WORK/base.apk"

for s in x86_64 xxhdpi; do
  apktool d -s -f "$SPLIT_DIR/split_config.$s.apk" -o "$WORK/$s" >/dev/null 2>&1
  python3 - "$WORK/$s" <<'PY'
import re, sys, pathlib
root = pathlib.Path(sys.argv[1])
yml = root / "apktool.yml"
yml.write_text(re.sub(r"versionCode: '[^']*'", "versionCode: '2147483647'", yml.read_text()))
man = root / "AndroidManifest.xml"
man.write_text(re.sub(r'android:versionCode="[^"]*"', 'android:versionCode="2147483647"', man.read_text()))
PY
  apktool b "$WORK/$s" -o "$WORK/$s.apk" >/dev/null 2>&1
  sign "$WORK/$s.apk" "$WORK/split-$s.apk"
done

adb -s "$SERIAL" install-multiple "$WORK/base.apk" "$WORK/split-x86_64.apk" "$WORK/split-xxhdpi.apk"
echo "Installed. Staged APKs in $WORK"
