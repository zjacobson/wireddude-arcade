# GameShell — white-label iPhone shell for wireddude/ai-games

One SwiftUI codebase. One config file per variant. Everything else is generated.

## What exists right now (checked, Dec 4)
- **27 games** on the site today (not 50 yet — the manifest is the source of truth, the system scales to 50 by adding a line to `config/apps.json`)
- All 27 downloaded into `GameShell/Games/` (3.5 MB total) by `scripts/sync_games.py`
- **Offline audit: 20/27 play fully offline** after vendoring Three.js/Tailwind locally. See `OFFLINE_AUDIT.md`.
  7 need fixes before they can ship: city (Three.js addons importmap), cube (cube-solver + Three addons),
  solar-system-1 (Three r128 + OrbitControls), solar-system (one CDN copy not rewritten — importmap),
  road-rage (links out to a separate site), pixel_blackjack (Google Font — cosmetic, degrades gracefully),
  solar-system-offline (false positive: a W3C namespace string, not a network call — actually offline OK).
- **29 variants generated** by `scripts/generate_apps.py`: 27 singles + Top 10 ($0.99) + All Games ($1.99),
  each with its own bundle ID, Config.json, xcconfig, and Fastlane store metadata.
- Duplicates to decide on: flight-simulator v1/v2, and 3 solar-system games — shipping near-identical
  variants compounds the spam risk below.

## Run the prototype (requires a Mac — iOS Simulator does not exist on Linux/Windows)
```
brew install xcodegen
cd ios-game-shell && xcodegen generate
open GameShell.xcodeproj   # prototype target = Breakout Classic, single-game mode
# Pick any iPhone simulator, press Run. Game Center sign-in is stubbed gracefully in Simulator.
```
To prototype the collection instead, copy `generated/top-10/Config.json` over `GameShell/Config.json`.

## Architecture
- `WebGameView` — WKWebView loading **only** bundled files (`loadFileURL`, folder reference). No network at play time.
- JS bridge injected at document start, no game changes needed to launch:
  `GameShell.postScore(n)` / `gameOver(n)` / `unlockAchievement(id)` / `showLeaderboard()`
  Games that never call it still work; add a 1-line call at each game's game-over to light up Game Center.
- `GameCenterManager` — auth, `GKLeaderboard.submitScore`, achievements, leaderboard UI. One leaderboard per game (IDs in apps.json).
- `AdManager` — seam only. `showAds=false` in **every paid variant**. Reserve ads for a future free sampler app.
- White-label = `Config.json` + bundle ID + icon + accent color. Code is identical across all variants, by design.

## Publishing automation
`sync_games.py` → (offline gate) → `generate_apps.py` → XcodeGen → Fastlane `ship_all`
- Fastlane uses an **App Store Connect API key** (no password / 2FA in CI).
- `.github/workflows/publish.yml` runs that whole chain on a macOS runner weekly + on demand:
  new game upstream → synced, audited, generated, built, uploaded to TestFlight, metadata delivered.
- Submission for review is left as a deliberate manual step in the lane (`submit_for_review: false`)
  until the first 2-3 apps are approved and the pattern is proven.
- One-time per app (cannot be automated away): Apple Developer account ($99/yr), bundle ID + App Store
  Connect record creation (`fastlane produce`), Game Center leaderboard creation, price tier, age rating,
  privacy questionnaire (answer: no data collected — true if ads stay off), screenshots.

## ⚠️ Two risks that can kill the 50-app plan — read before publishing anything
1. **Apple Guideline 4.3 (Spam):** "Don't create multiple Bundle IDs of the same app" and apps that are
   slight variations of one template are routinely rejected / the account gets warned. 50 shells differing
   only in the bundled HTML + name is *textbook* 4.3 territory. Mitigations, in order of safety:
   (a) Ship the 2 collections only (Top 10 + All Games) — safest, and they're your stated price points anyway;
   (b) Ship collections + a handful of genuinely distinct hero singles;
   (c) Ship all 50 singles and accept rejections/removals as a cost. The generator supports all three —
   it's a config choice, not a rebuild.
2. **Trademark / IP in the source games:** GALAGA, Tetris (+ "Weird Al"), Mario, Zelda/Hyrule, GTA,
   Rubik's Cube, Geometry Dash, Zaxxon are other companies' marks. Publishing under those names/art is a
   takedown + developer-account risk. `apps.json` already carries **renamed store titles** (e.g. Galaga →
   Galaxy Defender, Tetris → Block Drop Puzzle, smb → Super 8-Bit Platformer) and flags each with `ipRisk`.
   Renaming the listing is necessary but not sufficient if the in-game art/text still uses the marks —
   those games need an in-game text pass too before submission.
   Also confirm you own / have rights to publish this repo's games commercially — they're under `wireddude/`.

## Developer website
`site/index.html` — generated, lists both bundles + every single, App Store links auto-filled on publish.
Host it as a second GitHub Pages site (or a /apps page on the existing one).

---
# PIVOT (Dec 5) — single app with in-app purchases [CURRENT MODEL]
The 50-app white-label plan above is **superseded**. Current model, per the user's call:

**One free app. 3 games free. Packs of 10 games = $0.99 each (non-consumable IAP).**

| Tier | Games | Price |
|---|---|---|
| Free | Breakout Classic, Neon Maze, Nova Invaders | $0 |
| Pack 1 — Arcade Action | Galaxy Defender, Block Drop, Geometry Rush, Doodle Climb, Super 8-Bit Platformer, Aegis Drift, Road Rage, 8-Bit City Mayhem, Cat Chaos, Cow Abduction | $0.99 |
| Pack 2 — Space, Flight & Sim | Deep Space, Sky Drift, Skybound, Solar Explorer, Solar 3D Flyby, City Blocks, Cube Puzzle, Zen Garden, ELIZA, Treble Clef | $0.99 |
| Pack 3 — More Games | Climate Arcade, Pixel Jack, Adventure Quest, Solar Explorer Offline (4 today, fills to 10 as new games land, then Pack 4 opens) | $0.99 |
| All Access (defined, not promoted yet) | All packs — at 27 games the packs total $2.97, so $3.99 only becomes the smart buy at ~40+ games | $3.99 |

At 50 games: 3 free + 47 paid = 5 packs = **$4.95 max per user**.

Why this is better: kills the Guideline 4.3 spam risk entirely (one bundle ID), one app to
screenshot/review/update instead of 29–52, one listing that accumulates ratings, users who'd
never pay $0.99 up front still install it, and a new game is just a catalog update + app update —
no new App Store listing. Source of truth is now `config/catalog.json` (copied into the app as
`GameShell/Catalog.json`).

Code for this model: `Catalog.swift` (decodes the catalog), `StoreManager.swift` (StoreKit 2 —
load products, purchase, Transaction.updates listener, entitlements, Restore), `PaywallView.swift`
(price comes from StoreKit `displayPrice`, never hardcoded), `ContentView.swift` (free section +
locked pack sections; locked tap → paywall). `Games.storekit` lets the whole purchase flow be
tested in the Simulator with no App Store Connect account. Publishing automation is now the same
Fastlane/GitHub Actions chain with exactly **one** target to ship.

Still applies from the old plan: offline audit (packs can only *ship* games marked OFFLINE OK —
Pack 1 contains Road Rage and Pack 2 contains City Blocks / Cube Puzzle, which are in the
needs-fix group, so those fixes are now on the critical path for v1), the trademark renames,
and Game Center (one leaderboard per game, IDs in the catalog).

---
# PIVOT 2 (Dec 5) — pick-your-own + hybrid online/offline [CURRENT MODEL]
Supersedes the fixed packs above. User's model: **pick any games you want —
$0.99 = 10 picks, $1.99 = 20 picks** — and the offline requirement is relaxed
per-game instead of dropped wholesale.

## Live-site discovery that forced this design (checked Dec 5, ~00:15 CST)
The site's `manifest.json` now lists **57 games, up from 27 the day before**
(30 new: Chess, Asteroids 1979, Donkey Kong 1981, Frogger, Defender, Joust,
Tempest, Missile Command, Pac-Man 1980, Super Mario 1985, 2 grooveboxes,
more flight sims...). Raw network audit of all 57:
**20 zero-external-call (offline) · 18 cosmetic-online (only fonts/Tailwind
CDN) · 19 functional-online (Three.js / Stockfish / etc. load from CDN).**
So "network games" are no longer a 3-game edge case — they're the majority
of the new catalog. Holding the 3 named games (Road Rage, City Blocks,
Cube Puzzle) would NOT have solved it: Solar Explorer + Solar Flyby are
functional-online too, and 25 of the 57 are now flagged ipRisk (the new
batch leans even harder into named arcade tributes; Leisure Suit Larry
also has age-rating implications).

## How v2 works
- **Products (non-consumable, stack):** picks10 $0.99 = 10 picks ·
  picks20 $1.99 = 20 picks · both owned = 30 picks ($2.98 — buying the 20
  first is cheaper) · allaccess $3.99 = everything incl. future games.
- **Picks are permanent.** Spent on unlock, confirmed first ("This pick
  can't be undone" + a Needs-internet warning when applicable), no un-pick.
  Picks restore via StoreKit; the selection list syncs via iCloud KV
  (`PicksManager`) so a new phone restores the same library.
- **Per-game network tiers, badged before you spend a pick:**
  📴 Offline (bundled) · 🎨 Best online (logic local, styling from CDN) ·
  🌐 Needs internet (gameplay loads from CDN — streamed from the live site).
- **Updates without an App Store release** (`UpdateManager`): on launch,
  fetch `manifest.json`; newer versions of known games re-download in the
  background and are preferred over the bundled copy; brand-new games show
  up in a "New on the site" section, labelled Needs internet until a
  shipped catalog audit classifies them. Game-content updates only —
  nothing that changes the app's purpose past App Review (2.5.2 / 4.7).
- Catalog source of truth is `config/catalog.json` v2: 57 games
  (3 free + 54 pickable). Only the original 27 are bundled in the v1 build;
  the other 30 stream until the next app update bundles the audited ones.

Superseded code kept for reference: fixed-pack sections of this README,
`generated/` white-label variants. `AppConfig.swift`/`AdManager.swift` are
unused in v2.

## Pick permanence — DECIDED (user, Dec 5)
Picks are **permanent**: spent on unlock, confirmed first, no un-pick anywhere
in the app (verified: no remove/deselect path exists in the code). One
exception, and it is not user un-picking: if *we* remove a game from the
catalog (IP takedown, unfixable breakage), picks spent on it stop counting
against the user's allowance (`PicksManager.activePickedSlugs`) — the user
is automatically re-credited and can pick a replacement.
