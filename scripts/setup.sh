#!/bin/bash
# One-time setup for WiredDude Arcade on a Mac.
# Installs prerequisites, generates the Xcode project, enables git hooks.
set -euo pipefail
cd "$(dirname "$0")/.."

echo "==> Checking prerequisites"
command -v xcodebuild >/dev/null || { echo "Xcode not found. Install Xcode from the App Store first."; exit 1; }
xcodebuild -version | head -1

if ! command -v brew >/dev/null; then
  echo "Homebrew not found. Install it from https://brew.sh then re-run."
  exit 1
fi

command -v xcodegen >/dev/null || { echo "==> Installing XcodeGen"; brew install xcodegen; }
xcodegen --version

# JDK 17 for the Kotlin shared core / Gradle framework build phase.
if ! /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
  echo "==> Installing Temurin JDK 17"
  brew install --cask temurin@17 || brew install temurin@17 || true
fi
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
java -version 2>&1 | head -1

echo "==> Enabling git hooks (auto-regenerate project on pull)"
git config core.hooksPath hooks

echo "==> Generating Xcode project from project.yml"
xcodegen generate

echo ""
echo "Done. Next: ./scripts/run.sh   (or open GameShell.xcodeproj and press Run)"
