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

## Install on your own iPhone (free Apple ID, USB cable)

No paid Apple Developer Program membership needed. Builds signed with a
free personal team expire after 7 days; just press Run again to refresh.

1. Do steps 1 and 2 above (`./scripts/setup.sh`).
2. Xcode → **Settings → Accounts** → **+** → add your Apple ID.
3. `project.yml` hard-codes the author's team and bundle ID, and
   `xcodegen` regenerates the project on every pull, so set these in
   `project.yml` locally rather than in Xcode:
   - `DEVELOPMENT_TEAM:` your personal team ID (Xcode → Settings →
     Accounts → your Apple ID → Personal Team shows it).
   - `PRODUCT_BUNDLE_IDENTIFIER:` something unique to you, e.g.
     `com.yourname.arcade`. Bundle IDs are global, and the default one
     is already registered to the author's team.
   - `Debug: { CODE_SIGN_ENTITLEMENTS: ... }`: remove that line (or point
     it at an empty entitlements file). Free personal teams can't sign
     the iCloud and Game Center entitlements, so leaderboards and iCloud
     pick sync are off on this build.
   Then run `xcodegen generate`. To keep these edits out of commits:
   `git update-index --skip-worktree project.yml`.
4. iPhone: connect by cable, tap **Trust** on the phone, then enable
   **Settings → Privacy & Security → Developer Mode** (restarts the phone).
5. Xcode: scheme **GameShell**, destination = your iPhone, **Run (⌘R)**.
6. First launch only: iPhone → **Settings → General → VPN & Device
   Management** → your Apple ID → **Trust**. Then open the app.

Notes: free teams are limited to 3 sideloaded apps per device. In-app
purchases use the attached `Games.storekit` test config only when
launched from Xcode.

### Over the air (no cable)

Not possible with a free account. Wireless installs need the paid
Apple Developer Program ($99/yr), via **TestFlight** (best: invite
testers by email, builds last 90 days) or an **Ad Hoc** build
distributed from a page with an `itms-services://` manifest link
(each device's UDID must be registered first). `fastlane ios ship_all`
in `publish.yml` already targets TestFlight once an App Store Connect
key is added as repo secrets.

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

## Android emulator, step by step

1. **Install prerequisites** (one time):
   - Android Studio from https://developer.android.com/studio
     (includes the Android SDK; first launch runs its setup wizard —
     accept the defaults, SDK platform 35).
   - JDK 17 (setup.sh installs Temurin 17 on a Mac).
2. **Create an emulator** (one time): Android Studio → **Device
   Manager** → **Create Device** → pick a Pixel → system image
   **API 35 or newer** (the installer's default, e.g. API 37, is fine) → Finish.
3. **Start the emulator**: Device Manager → ▶ next to your device.
   Wait for the Android home screen.
4. **Build, install, launch:**
   ```bash
   ./scripts/run-android.sh
   ```
   It checks an emulator is running, builds + installs the debug APK
   (`./gradlew :androidApp:installDebug`), and launches the app.
5. **What you'll see:** the game library (free games + catalog).
   Purchases use `FakeStoreGateway` — instant and free, no Play
   Console needed. Picks persist in SharedPreferences.

Alternatives:
- **Android Studio GUI:** open the repo root, let Gradle sync, choose
  the emulator in the top bar, press **Run (▶)** on `androidApp`.
- **No local build:** download the debug APK from the latest green
  GitHub Actions run (`.github/workflows/android.yml`) and drag it
  onto the emulator window, or `adb install app-debug.apk`.
- **Tests only:** `./gradlew :shared:jvmTest :androidApp:testDebugUnitTest`

Note: the glam cabinet UI and Patches.json are iOS-only so far;
Android runs the same catalog/picks logic on the shared Kotlin core.
Details: `ANDROID.md`.
