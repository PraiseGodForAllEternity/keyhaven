#!/usr/bin/env bash
# Fails if any given APK requests the INTERNET permission.
# Keyhaven's promise is that the keyboard can never go online; this check enforces it on every build.
set -euo pipefail

aapt2="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -n 1)aapt2"
status=0
for apk in "$@"; do
  perms="$("$aapt2" dump permissions "$apk")"
  echo "Permissions in $(basename "$apk"):"
  echo "$perms" | sed 's/^/  /'
  if echo "$perms" | grep -q 'android.permission.INTERNET'; then
    echo "::error file=$apk::APK requests android.permission.INTERNET. The Keyhaven keyboard must stay offline."
    status=1
  fi
  # Android's cloud/device backup would copy learned words and clipboard history off the phone
  if ! "$aapt2" dump xmltree --file AndroidManifest.xml "$apk" | grep -q 'allowBackup(0x01010280)=false'; then
    echo "::error file=$apk::APK allows Android backup. The Keyhaven keyboard must set allowBackup=false."
    status=1
  fi
done
exit $status
