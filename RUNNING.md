# Running the prototype — and how we iterate from here

## The short version
This project lives in a **git repository**. The .zip is just a snapshot of that
repo for your first run. After the first run, we stop passing zips around:
you `git pull` my changes, I work from your build errors, and the same repo
drives the automated App Store pipeline (GitHub Actions needs a repo anyway).

## First run (Mac required — iOS Simulator does not exist on Windows/Linux)
Prereqs: macOS with **Xcode 16+** installed from the App Store, and Homebrew.

```bash
unzip ios-game-shell-*.zip && cd ios-game-shell
brew install xcodegen          # one-time: generates the .xcodeproj from project.yml
xcodegen generate
open GameShell.xcodeproj
```
In Xcode:
1. Top bar: scheme **GameShell**, destination **any iPhone simulator** (e.g. iPhone 16).
2. Press **Run (▶)**. No Apple account, signing team, or App Store Connect
   setup is needed for the Simulator.
3. The app opens on the catalog: 3 free games play immediately.
4. **Testing purchases:** the scheme attaches `Games.storekit`, so "Get picks"
   shows Pick 10 ($0.99) / Pick 20 ($1.99) / All Access with fake money —
   purchases complete instantly in the Simulator and picks can be spent.
   (Xcode menu: Debug > StoreKit > Manage Transactions… to refund/reset while testing.)

Game Center sign-in will prompt in the Simulator — you can cancel it; games still play.

## If the first build errors (expected possibility — this code has never been compiled, this workspace is Linux)
Copy the red errors from Xcode's issue navigator and paste them to Muse in
this chat. Fixes come back as a new commit: you run `git pull`, then Run again.
Do NOT hand-fix and forget to mention it — your copy and the repo must stay in sync.

## Making it a real GitHub repo (one-time, ~5 minutes, needs YOUR GitHub login)
```bash
cd ios-game-shell
gh auth login                                   # or create the repo on github.com
gh repo create wireddude-arcade --private --source=. --push
# no gh? On github.com: New repository (private, no README), then:
# git remote add origin https://github.com/<you>/wireddude-arcade.git
# git push -u origin main
```
Use a **private** repo — the catalog includes trademark-flagged game titles
in its audit fields; no reason for that to be public.
Once it's on GitHub, tell Muse the repo URL. From then on: Muse commits and
pushes fixes/features, you pull and run, and later we add the App Store
Connect API key as repo secrets to switch on the publish workflow
(`.github/workflows/publish.yml`).

## What's what
| Path | What it is |
|---|---|
| `project.yml` | XcodeGen spec — the .xcodeproj is generated, never hand-edited |
| `GameShell/*.swift` | The app (catalog, picks, StoreKit, Game Center, updates) |
| `GameShell/Catalog.json` | The 57-game catalog (copy of `config/catalog.json`) |
| `GameShell/Games/` | The 27 bundled games (the other 30 stream until bundled) |
| `Games.storekit` | Fake store for Simulator purchase testing |
| `scripts/` | sync_games.py (download + offline audit), generate_apps.py (legacy) |
| `fastlane/`, `.github/` | Publishing automation (later phase) |

## Kotlin shared core (`shared/`)
The rules of the app (catalog, picks, updates) are Kotlin Multiplatform —
see `KOTLIN.md`. Verify them on ANY machine with a JDK, no Mac needed:
`./gradlew :shared:jvmTest` (Gradle wrapper arrives with the first Mac/Android
Studio sync; the same tests were verified against the Kotlin 2.1.20 compiler
on Linux at delivery). The iOS framework is produced on the Mac by Gradle's
Xcode task and consumed by the thin Swift shell.

## Git hooks (one-time setup per clone)

    git config core.hooksPath hooks

After that, any `git pull` or branch switch that changes `project.yml`
runs `xcodegen generate` automatically (post-merge / post-checkout hooks
in `hooks/`). Without this, remember to regenerate manually whenever
project.yml changes.
