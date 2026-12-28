#!/bin/bash
# Build, install, and launch WiredDude Arcade on a running Android
# emulator (or connected device). Start an emulator first:
#   Android Studio > Device Manager > play, or:
#   $ANDROID_HOME/emulator/emulator -avd <name> &
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_HOME="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
  [ -n "$JAVA_HOME" ] && export JAVA_HOME
fi
# Android Studio installs the SDK here by default; Gradle needs to be told.
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
if [ ! -d "$ANDROID_HOME" ]; then
  echo "Android SDK not found at $ANDROID_HOME"
  echo "Install Android Studio and run its setup wizard once, then re-run."
  echo "If your SDK lives elsewhere: ANDROID_HOME=/path/to/sdk ./scripts/run-android.sh"
  exit 1
fi
# local.properties is machine-specific (gitignored). Gradle reads sdk.dir
# from it, so make sure that line exists and points at a real SDK — an
# existing file without sdk.dir fails exactly like a missing one.
if ! grep -q "^sdk\.dir=$ANDROID_HOME\$" local.properties 2>/dev/null; then
  if [ -f local.properties ]; then
    grep -v '^sdk\.dir=' local.properties > local.properties.tmp || true
    mv local.properties.tmp local.properties
  fi
  echo "sdk.dir=$ANDROID_HOME" >> local.properties
  echo "Set sdk.dir=$ANDROID_HOME in local.properties"
fi
ADB="$ANDROID_HOME/platform-tools/adb"
command -v "$ADB" >/dev/null || ADB="$(command -v adb || true)"
[ -n "$ADB" ] || { echo "adb not found. Install Android Studio (includes the SDK), then re-run."; exit 1; }

if ! "$ADB" devices | grep -qE 'device$'; then
  echo "No emulator/device running. Start one:"
  echo "  Android Studio > Device Manager > ▶"
  echo "  or: \$ANDROID_HOME/emulator/emulator -list-avds   # see names"
  echo "      \$ANDROID_HOME/emulator/emulator -avd <name> &"
  exit 1
fi

echo "==> Building + installing debug APK"
./gradlew :androidApp:installDebug

echo "==> Launching"
"$ADB" shell am start -n com.wireddude.games.arcade/com.wireddude.arcade.MainActivity
echo "Launched. Purchases use the fake store gateway (instant, free)."
