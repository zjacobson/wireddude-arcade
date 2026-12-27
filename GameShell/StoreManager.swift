import StoreKit
import SwiftUI

/// StoreKit 2 for pick-your-own: products grant PICK ALLOWANCES, not fixed packs.
/// Pick 10 ($0.99) = 10 picks, Pick 20 ($1.99) = 20 picks, they STACK (both = 30),
/// All Access = unlimited. All non-consumable: restorable, Family Sharing eligible.
@MainActor
final class StoreManager: ObservableObject {
    @Published private(set) var products: [String: Product] = [:]
    @Published private(set) var ownedProductIDs: Set<String> = []
    @Published var purchaseError: String?
    private var updatesTask: Task<Void, Never>?

    init() { updatesTask = listen(); Task { await loadProducts(); await refreshEntitlements() } }
    deinit { updatesTask?.cancel() }

    var pickAllowance: Int {
        if ownedProductIDs.contains("com.wireddude.games.arcade.allaccess") { return Int.max }
        return Catalog.current.products.reduce(0) { sum, def in
            ownedProductIDs.contains(def.productId) ? sum + (def.picks ?? 0) : sum
        }
    }
    var hasAllAccess: Bool { ownedProductIDs.contains("com.wireddude.games.arcade.allaccess") }
    func canPlay(_ game: Catalog.Game, picks: PicksManager) -> Bool {
        Catalog.current.isFree(game) || hasAllAccess || picks.hasPicked(game)
    }
    func picksRemaining(picks: PicksManager) -> Int {
        hasAllAccess ? Int.max : max(0, pickAllowance - picks.activePickedSlugs.count)
    }

    func loadProducts() async {
        let ids = Catalog.current.products.map(\.productId)
        do {
            // Diagnostic: .xcode means the local StoreKit config is active;
            // .sandbox/.production means the scheme file isn't being applied.
            if let result = try? await AppTransaction.shared {
                let env: AppStore.Environment
                switch result {
                case .verified(let t): env = t.environment
                case .unverified(let t, _): env = t.environment
                }
                print("[StoreKit] environment: \(env)")
            } else {
                print("[StoreKit] no app transaction (local config likely not applied)")
            }
            let found = try await Product.products(for: ids)
            print("[StoreKit] requested \(ids), got \(found.map(\.id))")
            products = Dictionary(uniqueKeysWithValues: found.map { ($0.id, $0) })
            if found.isEmpty {
                purchaseError = "No products returned for \(ids.joined(separator: ", ")). "
                    + "In the simulator this means the StoreKit configuration file "
                    + "isn't attached to the scheme (Edit Scheme > Run > Options)."
            }
        } catch {
            purchaseError = "Couldn't load prices: \(error.localizedDescription)"
        }
    }
    func purchase(_ productID: String) async {
        guard let product = products[productID] else { purchaseError = "Price still loading — try again in a moment."; return }
        do {
            switch try await product.purchase() {
            case .success(let v):
                let tx = try checkVerified(v); await refreshEntitlements(); await tx.finish()
            case .userCancelled, .pending: break
            @unknown default: break
            }
        } catch { purchaseError = error.localizedDescription }
    }
    func restore() async { try? await AppStore.sync(); await refreshEntitlements() }
    func refreshEntitlements() async {
        var owned: Set<String> = []
        for await r in Transaction.currentEntitlements {
            if let tx = try? checkVerified(r), tx.revocationDate == nil { owned.insert(tx.productID) }
        }
        ownedProductIDs = owned
    }
    private func listen() -> Task<Void, Never> {
        Task.detached { [weak self] in
            for await r in Transaction.updates {
                guard let self else { return }
                if let tx = try? await self.checkVerified(r) { await self.refreshEntitlements(); await tx.finish() }
            }
        }
    }
    private func checkVerified<T>(_ r: VerificationResult<T>) throws -> T {
        switch r { case .unverified(_, let e): throw e; case .verified(let v): return v }
    }
}
