#!/usr/bin/env bash
# Fresh cloud sessions may have no Android SDK: install platform 35 + build-tools 35 and point Gradle at it.
set -e
SDK="${ANDROID_HOME:-}"
for d in "$SDK" /opt/android-sdk /root/android-sdk; do
  if [ -n "$d" ] && [ -d "$d/platforms/android-35" ] && [ -d "$d/build-tools/35.0.0" ]; then
    echo "sdk.dir=$d" > local.properties; echo "Android SDK found: $d"; exit 0
  fi
done
SDK=/root/android-sdk
mkdir -p "$SDK/cmdline-tools"
cd /tmp
curl -sSfLo cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
rm -rf cmdline-tools && unzip -q cmdtools.zip && rm -rf "$SDK/cmdline-tools/latest" && mv cmdline-tools "$SDK/cmdline-tools/latest"
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses >/dev/null
"$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platforms;android-35" "build-tools;35.0.0" "platform-tools" >/dev/null
cd - >/dev/null
echo "sdk.dir=$SDK" > local.properties
echo "Android SDK installed: $SDK"
