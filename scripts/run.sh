#!/bin/bash
# Regenerate the Xcode project (if needed) and open it in Xcode.
# Then: pick an iPhone simulator in the top bar and press Run (Cmd+R).
set -euo pipefail
cd "$(dirname "$0")/.."
command -v xcodegen >/dev/null || { echo "Run ./scripts/setup.sh first."; exit 1; }
xcodegen generate
open GameShell.xcodeproj
echo "Xcode opening. Choose an iPhone simulator, press Run (Cmd+R)."
