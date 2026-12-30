#!/usr/bin/env bash
# Signs the APKs of a nightly with the release key, so each nightly installs over the one before it. The build itself never has the key, as it may run the code of a pull request nobody merged yet. Only the debug apps are signed, so no such build can pass for the real app.
set -euo pipefail

from="$1"
key="$2"
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
count=0
for apk in "$from"/Sumizuri-*.apk; do
  id=$("$tools/aapt2" dump packagename "$apk" | tr -d '\r')
  case "$id" in
    com.sumizuri.app.debug | com.sumizuri.app.tv.debug) ;;
    *)
      echo "::error::$apk is the app $id, which is not a debug app"
      exit 1
      ;;
  esac
  name=$(basename "$apk")
  "$tools/apksigner" sign --ks "$key" --ks-pass env:ANDROID_KEYSTORE_PASSWORD --ks-key-alias "$ANDROID_KEY_ALIAS" --key-pass env:ANDROID_KEY_PASSWORD \
    --v4-signing-enabled false --out "$name" "$apk"
  "$tools/apksigner" verify "$name"
  echo "$name is signed as $id"
  count=$((count + 1))
done
if [ "$count" -eq 0 ]; then
  echo "::error::There are no APKs to sign"
  exit 1
fi
