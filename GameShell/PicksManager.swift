import Foundation
import SwiftUI

/// Which games the user spent picks on. The picks themselves are StoreKit
/// non-consumables (restorable from Apple); this selection list syncs via
/// iCloud Key-Value Store so a restored/new phone rebuilds the same library,
/// with UserDefaults as the on-device fallback.
@MainActor
final class PicksManager: ObservableObject {
    @Published private(set) var pickedSlugs: Set<String> = []
    private let key = "pickedGameSlugs"
    /// True only when an iCloud account is actually signed in. Touching
    /// NSUbiquitousKeyValueStore without one logs a SyncedDefaults
    /// "No account" error on every launch and syncs nothing.
    private var cloudAvailable: Bool { FileManager.default.ubiquityIdentityToken != nil }
    init() {
        let local = UserDefaults.standard.stringArray(forKey: key) ?? []
        let cloud = cloudAvailable
            ? NSUbiquitousKeyValueStore.default.array(forKey: key) as? [String] ?? []
            : []
        pickedSlugs = Set(local).union(cloud)
    }
    func hasPicked(_ game: Catalog.Game) -> Bool { pickedSlugs.contains(game.slug) }
    /// Picks that still count against the allowance. DECIDED Dec 5: picks are
    /// permanent for the USER (no un-pick, ever), but if WE remove a game from
    /// the catalog (takedown, broken beyond fix), that pick stops counting —
    /// the user is automatically re-credited and can pick a replacement.
    var activePickedSlugs: Set<String> {
        pickedSlugs.intersection(Set(Catalog.current.allGames.map(\.slug)))
    }
    /// Spends one pick. Permanent by design — there is deliberately no un-pick.
    func pick(_ game: Catalog.Game) {
        pickedSlugs.insert(game.slug); persist()
    }
    private func persist() {
        let arr = Array(pickedSlugs)
        UserDefaults.standard.set(arr, forKey: key)
        if cloudAvailable {
            let kv = NSUbiquitousKeyValueStore.default; kv.set(arr, forKey: key); kv.synchronize()
        }
    }
}
