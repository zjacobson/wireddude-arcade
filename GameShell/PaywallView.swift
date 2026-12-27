import SwiftUI
import StoreKit

/// Buy picks. Prices come from StoreKit (displayPrice), never hardcoded.
/// Products stack: Pick 10 + Pick 20 = 30 picks. All Access = whole catalog.
struct PickStoreView: View {
    @EnvironmentObject var store: StoreManager
    @EnvironmentObject var picks: PicksManager
    @Environment(\.dismiss) var dismiss
    var body: some View {
        VStack(spacing: 14) {
            Text("Get Picks").font(.title2.bold())
            Text(store.hasAllAccess ? "You have All Access — everything is unlocked."
                 : "You have \(picks.activePickedSlugs.count) game(s) picked · \(remainingText) picks left")
                .font(.subheadline).foregroundStyle(.secondary).multilineTextAlignment(.center)
            ForEach(Catalog.current.products) { def in
                if !store.ownedProductIDs.contains(def.productId) {
                    Button {
                        Task { await store.purchase(def.productId) }
                    } label: {
                        HStack {
                            VStack(alignment: .leading) {
                                Text(def.name).font(.headline)
                                Text(def.picks.map { "Pick any \($0) games from the catalog" } ?? "Unlock the entire catalog, forever")
                                    .font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Text(store.products[def.productId]?.displayPrice ?? String(format: "$%.2f", def.priceUSD))
                                .font(.headline)
                        }.padding(.vertical, 4)
                    }.buttonStyle(.bordered)
                    .disabled(store.products[def.productId] == nil)
                    .opacity(store.products[def.productId] == nil ? 0.5 : 1)
                }
            }
            Text("Picks are permanent and stack. A pick is only spent when you unlock a game, and the app always asks first.")
                .font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.center)
            Button("Restore Purchases") { Task { await store.restore() } }.font(.footnote)
            if let e = store.purchaseError { Text(e).font(.footnote).foregroundStyle(.red) }
            Button("Done") { dismiss() }
        }.padding()
        .task { await store.loadProducts() }   // retry on appear; first load may race scheme setup
    }
    private var remainingText: String {
        let r = store.picksRemaining(picks: picks); return r == Int.max ? "∞" : "\(r)"
    }
}
