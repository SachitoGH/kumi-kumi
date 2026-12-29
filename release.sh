#!/usr/bin/env bash
# Puts the committed version online (GitHub release vX.Y with KumiKumi.apk). Every phone with the app then offers it.
set -euo pipefail
cd "$(dirname "$0")"
v=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
[ -z "$(git status --porcelain)" ] || { echo "commit first"; exit 1; }
! gh release view "v$v" >/dev/null 2>&1 || { echo "v$v is already online: raise versionCode and versionName"; exit 1; }
./build.sh
mkdir -p build/release; cp kumikumi.apk build/release/KumiKumi.apk
git push origin main
gh release create "v$v" build/release/KumiKumi.apk --target "$(git rev-parse HEAD)" --title "Kumi Kumi $v" --notes "${1:-$(git log -1 --format=%s)}"
