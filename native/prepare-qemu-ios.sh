#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="${1:-$ROOT/native/upstream/qemu-ios}"
REV="5cf978107abc26e3a5cb60996b964c0ad39424ef"
URL="https://github.com/samhenrigold/qemu-ios.git"
if [[ -e "$DEST" ]]; then
  echo "Destination already exists: $DEST" >&2
  echo "Remove it explicitly before fetching again." >&2
  exit 2
fi
mkdir -p "$(dirname "$DEST")"
git clone --filter=blob:none "$URL" "$DEST"
git -C "$DEST" checkout --detach "$REV"
test -f "$DEST/configure"
test -f "$DEST/hw/arm/ipod_touch_1g.c"
grep -q 'iPhone-2G' "$DEST/docs/m68/README.md"
grep -q 'm68_board' "$DEST/hw/arm/ipod_touch_1g.c"
printf 'QEMU-iOS source ready\n  revision: %s\n  path: %s\n' "$REV" "$DEST"
echo "Next: implement and validate the Android ARM64 cross-build and FirmwareKit port."
