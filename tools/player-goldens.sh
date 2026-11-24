#!/usr/bin/env bash
# Records or verifies screenshots of every current player design on a connected device or emulator.
#
#   scripts/player-goldens.sh record   # capture and store references in app/src/androidTest/goldens/player
#   scripts/player-goldens.sh verify   # capture again and compare with the stored references
#
# Use the same emulator image for record and verify: different screens or densities never match.
set -euo pipefail

MODE="${1:-verify}"
if [[ "$MODE" != "record" && "$MODE" != "verify" ]]; then
  echo "usage: $0 record|verify" >&2
  exit 2
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# arm64 for phones; set ABI=x86_64 for an emulator. Gradle flavor names: Arm64 / X86_64.
ABI="${ABI:-arm64}"
case "$ABI" in
  arm64) FLAVOR="Arm64"; DIR="arm64Foss" ;;
  x86_64) FLAVOR="X86_64"; DIR="x86_64Foss" ;;
  universal) FLAVOR="Universal"; DIR="universalFoss" ;;
  *) echo "unknown ABI $ABI" >&2; exit 2 ;;
esac
ADB="${ADB:-adb}"
APP_ID="com.convx.music.debug"
TEST_ID="com.convx.music.debug.test"
RUNNER="com.convx.music.player.PlayerGoldenInstrumentation"
DEVICE_DIR="/sdcard/Android/data/$APP_ID/files/player-goldens"
REFERENCES="$ROOT/app/src/androidTest/goldens/player"
OUT="$ROOT/app/build/player-goldens"

cd "$ROOT"
if [[ "${SKIP_BUILD:-0}" != "1" ]]; then
  ./gradlew ":app:assemble${FLAVOR}FossDebug" ":app:assemble${FLAVOR}FossDebugAndroidTest" --console=plain -q
fi
# -d allows installing over a newer debug build from another branch without wiping its data.
"$ADB" install -r -d "$(ls "$ROOT"/app/build/outputs/apk/$DIR/debug/*.apk | head -1)" >/dev/null
"$ADB" install -r -d "$(ls "$ROOT"/app/build/outputs/apk/androidTest/$DIR/debug/*.apk | head -1)" >/dev/null

"$ADB" shell settings put global window_animation_scale 1
"$ADB" shell settings put global transition_animation_scale 1
"$ADB" shell settings put global animator_duration_scale 1
"$ADB" shell rm -rf "$DEVICE_DIR"
"$ADB" shell mkdir -p "$DEVICE_DIR/reference"
if [[ "$MODE" == "verify" ]]; then
  if [[ ! -d "$REFERENCES" ]] || [[ -z "$(ls -A "$REFERENCES" 2>/dev/null)" ]]; then
    echo "No references in $REFERENCES. Run: $0 record" >&2
    exit 1
  fi
  "$ADB" push "$REFERENCES/." "$DEVICE_DIR/reference/" >/dev/null
fi

set +e
REPORT="$("$ADB" shell am instrument -w -e mode "$MODE" "$TEST_ID/$RUNNER")"
set -e
echo "$REPORT"

rm -rf "$OUT"
mkdir -p "$OUT"
"$ADB" pull "$DEVICE_DIR/actual" "$OUT/" >/dev/null
"$ADB" pull "$DEVICE_DIR/diff" "$OUT/" >/dev/null 2>&1 || true

if [[ "$MODE" == "record" ]]; then
  if grep -q "^FAILED" <<<"$REPORT"; then
    echo "Recording failed; references left unchanged." >&2
    exit 1
  fi
  rm -rf "$REFERENCES"
  mkdir -p "$REFERENCES"
  cp "$OUT/actual/"*.png "$REFERENCES/"
  echo "Stored $(ls "$REFERENCES" | wc -l | tr -d ' ') references in $REFERENCES"
else
  if grep -qE "^(MISMATCH|MISSING|FAILED)" <<<"$REPORT"; then
    echo "Differences found. Diff images: $OUT/diff" >&2
    exit 1
  fi
  echo "All player designs match their references."
fi
