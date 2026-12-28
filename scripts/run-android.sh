#!/bin/bash
# Build, install, and launch WiredDude Arcade on a running Android
# emulator (or connected device). Start an emulator first:
#   Android Studio > Device Manager > play, or:
#   $ANDROID_HOME/emulator/emulator -avd <name> &
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 17 2>/dev/null || true)}"
# Android Studio installs the SDK here by default; Gradle needs to be told.
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
if [ ! -d "$ANDROID_HOME" ]; then
  echo "Android SDK not found at $ANDROID_HOME"
  echo "Install Android Studio and run its setup wizard once, then re-run."
  exit 1
fi
# local.properties is machine-specific (gitignored); create if missing.
if [ ! -f local.properties ]; then
  echo "sdk.dir=$ANDROID_HOME" > local.properties
  echo "Wrote local.properties (sdk.dir=$ANDROID_HOME)"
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
"$ADB" shell am start -n com.wireddude.games.arcade/.MainActivity
echo "Launched. Purchases use the fake store gateway (instant, free)."
