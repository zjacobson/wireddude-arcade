# Running WiredDude Arcade in the iOS Simulator

## Step by step (first time)

1. **Install prerequisites** (one time):
   - Xcode from the Mac App Store (then open it once and let it install
     additional components).
   - Homebrew from https://brew.sh if you don't have it.
2. **Clone and set up:**
   ```bash
   git clone https://github.com/zjacobson/wireddude-arcade.git
   cd wireddude-arcade
   ./scripts/setup.sh
   ```
   `setup.sh` installs XcodeGen and Temurin JDK 17 (for the Kotlin
   shared core), enables the git hooks, and generates
   `GameShell.xcodeproj` from `project.yml`. The .xcodeproj is always
   generated — never hand-edit it.
3. **Open and run:**
   ```bash
   ./scripts/run.sh
   ```
   In Xcode: scheme **GameShell**, destination **any iPhone simulator**,
   press **Run (⌘R)**.
4. **First launch:** INSERT COIN loading screen, then the Arcade tab —
   cabinet with a live preview of Breakout Classic in the CRT. Swipe or
   use the arrows to browse playable games; PLAY launches fullscreen
   (floating back button top-left, fades after 3s).
5. **Catalog tab:** all 57 games. Tap a PICK tile to spend a pick
   (confirmation first — picks are permanent), tap a PLAY tile to play.
6. **Purchases:** fake money via `GameShell/Games.storekit` attached to
   the scheme. 🎟️ counter (top-left) opens the pick store.
   Debug → StoreKit → Manage Transactions resets/refunds test purchases.

No Apple Developer Program membership is needed for any of this.
A free personal team also runs it on your own iPhone (7-day expiry).

## Day-to-day iteration

```bash
git pull          # hooks auto-run xcodegen when project.yml or sources change
./scripts/run.sh  # or just press Run if Xcode is already open
```

If Xcode says a file/type can't be found after a pull, run
`xcodegen generate` once — new source files only enter the project at
generation time. If the scheme changed on disk, quit and reopen Xcode.

## Dev tools (remove before any store submission)

- **Shake to sync** (Simulator: Device → Shake, or ⌃⌘Z): refreshes
  patches, clears downloaded game updates, re-fetches from the selected
  source. Toast shows source + patch count + patch content hash —
  compare the hash with the published one to confirm you have the latest.
- **Source switcher** (toolbar server icon): upstream site vs fork
  `phone-fixes` branch. Use fork to test game fixes before they merge.
- **Patch hot-swap**: patch tweaks publish to the fork's
  `arcade-patches` branch; shake to fetch — no rebuild needed.
  (GitHub CDN caching is bypassed with a timestamp query.)

## Troubleshooting

| Symptom | Fix |
|---|---|
| Black screen at launch | Launch screen cached: delete app from simulator, Run again |
| "Cannot find X in scope" after pull | `xcodegen generate`, reopen Xcode |
| StoreKit products don't load | Scheme must attach `Games.storekit` (project.yml does); check Debug → StoreKit |
| Entitlement/signing errors | Select your personal team in Signing & Capabilities; team ID in project.yml is the author's |
| Game preview cropped in CRT | Known per-game layout issue — see FIXES.md |
| Gradle phase fails | JDK 17 required: `/usr/libexec/java_home -v 17`; script sandboxing must stay OFF in project.yml |

## Android

Open the repo root in Android Studio, run `androidApp`, or
`./gradlew :androidApp:assembleDebug` (JDK 17, SDK 35).
CI (`.github/workflows/android.yml`) runs shared tests, Android unit
tests, and builds a debug APK on every push. Details: `ANDROID.md`.
