# Kotlin for this project — what's possible, what I built, what stays Swift

## The honest constraint
There is no "Kotlin app" on iOS the way there is on Android. Apple ships one
toolchain (Xcode) and its platform APIs — WKWebView, StoreKit 2, GameKit —
are Swift/Objective-C APIs with **no Kotlin bindings**. Kotlin reaches iOS
only through Kotlin Multiplatform (KMP): Kotlin compiles to a native
framework that Swift code calls. Compose Multiplatform (Kotlin UI for iOS)
went stable in May 2025 (v1.8.0), so a mostly-Kotlin UI is now legitimate —
but even there, a WebView is not a Compose component: the game view would
still be a UIKit WKWebView embedded via interop, and StoreKit/GameKit
would still be hand-bridged.

## The three routes
| Route | Kotlin share | What it costs you |
|---|---|---|
| **A. KMP shared core + thin Swift shell (BUILT, recommended)** | All logic: catalog, pick rules, update merging — and 100% of a future Android app's logic | Swift shell stays ~5 small files for WebView/StoreKit/GameKit. Xcode project gains a Gradle step. |
| B. Compose Multiplatform UI + KMP core | Logic + all UI in Kotlin | UI renders via Skia, Material-flavoured by default (doesn't feel native iOS); WKWebView/StoreKit/GameKit still bridged by hand; bigger binary, slower builds (Kotlin/Native + Xcode), younger tooling. Buys real value ONLY if an Android version is planned. |
| C. Kotlin everywhere except literal API calls | — | Not a real option. The API calls ARE the app: a WebView shell with purchases and leaderboards. You'd write Swift bridges for everything and Kotlin would own nothing that matters. |

## What I built (Route A, in `shared/`)
- `Catalog.kt` — the catalog model (games, products, network tiers + badges),
  parsed from the same `Catalog.json`.
- `PickRules.kt` — the decided rules as pure functions: stacking allowances
  (10+20=30), All Access unlimited, picks permanent (no un-pick in the API),
  removed-game re-credit, free games never cost a pick.
- `ManifestMerge.kt` — live-manifest update/discovery logic.
- `PickRulesTest.kt` — unit tests for every rule above. Unlike the Swift
  code, **these run anywhere** (JVM target): `./gradlew :shared:jvmTest`
  on any machine with a JDK — including Linux CI, no Mac needed.
- Targets: `jvm()`, `iosArm64()`, `iosSimulatorArm64()`.

## How the Swift shell consumes it (next step, on the Mac side)
1. `./gradlew :shared:embedAndSignAppleFrameworkForXcode` (KMP's Xcode task)
   produces `shared.framework`; XcodeGen adds it + a "Run Script" phase.
2. Swift `StoreManager` keeps doing StoreKit, then asks Kotlin for the math:
   `PickRules.shared.picksRemaining(catalog:owned:picked:)` — the Swift
   copies of that logic get deleted so the rules exist exactly once.
3. Known rough edge: Kotlin→Swift interop is Objective-C-flavoured
   (JetBrains' idiomatic Swift export is still alpha), so the shared API is
   deliberately kept small and flat — data in, numbers/booleans out.

## Android (happened Dec 10, 2026)
The Android app exists (`androidApp/`, Compose + Play Billing) on this
shared core — see ANDROID.md. The iOS framework binaries and Gradle
Run Script phase are wired in project.yml; Swift does not `import shared`
yet, so duplicated Swift logic still runs on iOS. Swapping it over is
the next step.
