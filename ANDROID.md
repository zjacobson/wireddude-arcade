# Android app — built now, so "easy later" is a fact, not a promise

## Parity contract (how iPhone changes get tested on Android)
| Shared input | iOS | Android |
|---|---|---|
| `Catalog.json` (same file, byte-for-byte) | `GameShell/Catalog.json` | `androidApp/src/main/assets/Catalog.json` |
| Games (same HTML) | `GameShell/Games/` bundle | `androidApp/src/main/assets/games/` |
| All rules (picks, stacking, re-credit, badges, load-source) | Kotlin `shared/` via framework | Kotlin `shared/` directly |
| Live manifest updates | `UpdateManager` (Swift) on `ManifestMerge` | `UpdateChecker` on `ManifestMerge` |
| Store | StoreKit 2 (`StoreManager`) | Play Billing 7 (`PlayBillingGateway`), `FakeStoreGateway` for tests |
| Game services | GameKit bridge `GameShell.*` | Play Games seam, **same** `window.GameShell` JS bridge |
| Picks storage | UserDefaults + iCloud KV | SharedPreferences (`PicksStore`) |

If a change touches anything in the left column, both apps change behaviour
together — and the tests below prove the Android side before any device.

## Test pyramid (all runnable without a phone)
1. `:shared:jvmTest` — PickRulesTest: stacking, permanence, All Access,
   re-credit, discovery defaults. Runs on any JDK.
2. `:androidApp:testDebugUnitTest` — LibraryModelTest: section splits,
   pick flow, load-source tree, badge wording (the Android readings of the
   iOS scenarios).
3. `:androidApp:assembleDebug` — full compile + APK.
GitHub Actions (`.github/workflows/android.yml`) runs all three on every push.

## Running it
- Android Studio: open the repo root, run `androidApp` on any emulator/device.
- CLI: `./gradlew :androidApp:assembleDebug` (JDK 17+; SDK platform 35).
- Purchases in the prototype use `FakeStoreGateway` (instant, free) — swap
  one line in `MainActivity` for `PlayBillingGateway` once the products
  exist in Play Console (same product IDs as iOS, minus the bundle prefix:
  `picks10`, `picks20`, `allaccess`).

## Deliberate differences (platform, not drift)
- Application ID `com.wireddude.games.arcade` (same as the iOS bundle ID).
- Play Games Services replaces Game Center behind the same JS bridge.
- No iCloud on Android: picks restore from Play purchase records +
  on-device storage (account-level sync is a Play Games snapshot, later).

## Verification status
- ✅ CI green since Dec 25, 2026 (shared tests + Android unit tests +
  debug APK artifact on every push).
- ⏳ Android shell does not yet apply Patches.json (parity TODO);
  glam UI (cabinet/grid) is iOS-only so far.

## Verification history (Dec 10, in the Linux sandbox)
- ✅ Shared rules tests: pass (kotlinc harness, incl. the real 57-game catalog).
- ✅ Android logic tests (LibraryModel scenarios): 10/10 pass.
- ✅ **Full compile of all Android + shared Kotlin sources** against Android
  SDK 35, Compose 1.7.6, Material3 1.3.1, Play Billing 7.1.1 — clean,
  via the embeddable Kotlin compiler (Gradle's daemon needs local socket
  access, which this sandbox's network permissions block; on a normal
  machine / CI, Gradle runs the same code through testDebugUnitTest +
  assembleDebug).
- ⏳ APK packaging: runs in CI (android.yml) or Android Studio.

## Game patches policy
Per-game phone-presentation overrides live in GameShell/Patches.json
(CSS/JS injected at load; survives website updates). Real game bugs
get fixed upstream via PR to wireddude/ai-games from a fork; remove
the patch once merged. Android shell should apply the same Patches.json.
