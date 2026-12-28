# WiredDude Arcade

A native iPhone + Android arcade shell for the HTML games at
[wireddude.github.io/ai-games](https://wireddude.github.io/ai-games/).
One free app, 57 games: 3 free, the rest unlocked with pick-your-own
in-app purchases.

| Product | Price | Grant |
|---|---:|---|
| Pick 10 | $0.99 | Any 10 catalog games |
| Pick 20 | $1.99 | Any 20 catalog games (stacks with Pick 10 = 30) |
| All Access | $3.99 | Entire catalog, including future games |

Picks are **permanent** (no un-pick). Every game is badged before a pick
is spent: 📴 Offline / 🎨 Best online / 🌐 Needs internet. The app
fetches the live manifest on launch, updates known games in the
background, and surfaces new games as they appear upstream.

## Run it on an iPhone simulator (Mac required)

Prerequisites: macOS, Xcode (App Store), Homebrew.

```bash
git clone https://github.com/zjacobson/wireddude-arcade.git
cd wireddude-arcade
./scripts/setup.sh   # installs XcodeGen + JDK 17, generates project, enables hooks
./scripts/run.sh     # regenerates + opens Xcode
```

Then in Xcode: choose any iPhone simulator in the top bar, press
**Run (⌘R)**. No paid Apple Developer account is needed for the
simulator or your own device (free personal team; device builds expire
in 7 days).

What you'll see: INSERT COIN loading screen → **Arcade** tab (rendered
cabinet, live game preview in the CRT, swipe through playable games,
PLAY) and **Catalog** tab (neon grid of all 57, tap to pick/play).

Testing purchases: the scheme attaches `GameShell/Games.storekit`, so
Pick 10/20/All Access work with fake money in the simulator
(Debug → StoreKit → Manage Transactions to reset).

Step-by-step details, troubleshooting, and dev tools: **RUNNING.md**.

## Run it on an Android emulator

Prerequisites: Android Studio (includes the SDK), JDK 17.

```bash
# 1. Android Studio > Device Manager > create a Pixel, API 35+, press ▶
./scripts/run-android.sh   # builds, installs, launches on the emulator
```

Full step-by-step (including the no-build APK option): **RUNNING.md**.

## How it works

- **iOS**: SwiftUI shell (`GameShell/`) + WKWebView. Games load from
  background-updated copy → bundled copy (27 games bundled) → live site.
  StoreKit 2, Game Center (lazy auth, trophy button), iCloud KV pick sync.
- **Android**: Compose app (`androidApp/`) mirroring iOS; Play Billing 7.
  See `ANDROID.md`. CI builds a debug APK on every push.
- **Shared core**: Kotlin Multiplatform (`shared/`) holds catalog/pick/
  manifest rules for both platforms. See `KOTLIN.md`.
  (Swift still runs duplicated logic; swapping to the framework is next.)
- **Patch layer**: `GameShell/Patches.json` — CSS/JS injected into games
  at load (hide keyboard instructions, safe-area padding, joystick for
  Adventure Quest, HUD fixes). Hot-swappable: the app fetches the latest
  from the fork's `arcade-patches` branch; shake the device to sync.
  Shake toast shows patch count + content hash.
- **Game fixes**: real game bugs are fixed on the fork
  [zjacobson/ai-games](https://github.com/zjacobson/ai-games) branch
  `phone-fixes`, one commit per game, PR'd upstream in a batch.
  The app can switch game source (upstream vs fork) in the toolbar —
  a dev tool, removed before any store submission.
- **Fix ledger**: `FIXES.md`. `scripts/phone_audit.py` statically audits
  all 57 games for phone issues.

## Status (Dec 27, 2026)

- ✅ iOS app running in simulator; full loop proven (picks stack, spend,
  fullscreen touch play). Glam UI: loading/launch screen, cabinet
  carousel with live CRT previews, neon catalog grid.
- ✅ Android app built; shared + Android tests green in CI; debug APK.
- ✅ Phone-fix PR prepared for upstream (Nova, Cat, Breakout, Adventure Quest).
- ⏳ Not published: free Apple account by choice ($99/yr program gates
  TestFlight/App Store/real IAP/leaderboards). 25 of 57 games flagged
  trademark risk (`ipRisk` in catalog) — must be addressed before any
  store submission. Legacy `publish.yml` workflow disabled pending decision.

## Docs

| File | What |
|---|---|
| `RUNNING.md` | Simulator setup step-by-step, dev tools, troubleshooting |
| `ANDROID.md` | Android parity contract + testing |
| `KOTLIN.md` | Shared-core architecture decision |
| `FIXES.md` | Per-game phone-compatibility ledger |
| `OFFLINE_AUDIT.md` | Network audit of the catalog |
| `scripts/setup.sh`, `scripts/run.sh`, `scripts/run-android.sh` | Setup / iOS / Android launch |
