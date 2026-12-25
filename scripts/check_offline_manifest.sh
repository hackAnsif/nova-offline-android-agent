#!/usr/bin/env bash
set -euo pipefail

MANIFEST="app/src/main/AndroidManifest.xml"
if grep -q "android.permission.INTERNET" "$MANIFEST" | grep -vq "NO android.permission.INTERNET"; then
  echo "FAIL: android.permission.INTERNET found in $MANIFEST"
  exit 1
fi
# Check strictly for <uses-permission ... INTERNET ...>
if grep -E '<uses-permission[^>]*INTERNET' "$MANIFEST"; then
  echo "FAIL: INTERNET uses-permission element detected!"
  exit 1
fi
echo "PASS: Offline privacy check passed — no INTERNET permission declared."
