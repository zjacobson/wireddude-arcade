import SwiftUI
import UIKit

/// Pick-your-own home. Free games play instantly. Catalog games show their
/// network badge BEFORE a pick is spent; picking asks for confirmation and
/// is permanent. Picked games move to "My Games".
struct ContentView: View {
    private static var lastShake: TimeInterval = 0
    @StateObject private var store = StoreManager()
    @StateObject private var picks = PicksManager()
    @StateObject private var updates = UpdateManager()
    @State private var showStore = false
    @State private var pendingPick: Catalog.Game?
    @State private var searchText = ""
    @State private var toast: String?
    private let catalog = Catalog.current

    var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack {
                        Text("🎟️ Picks remaining").font(.headline)
                        Spacer()
                        Text(remainingText).font(.headline)
                        Button("Get picks") { showStore = true }.buttonStyle(.borderedProminent)
                    }
                }
                Section("Free — included") { ForEach(filtered(catalog.freeGames)) { playRow($0) } }
                if !picks.pickedSlugs.isEmpty {
                    Section("My Games") {
                        ForEach(filtered(catalog.catalogGames.filter { picks.hasPicked($0) })) { playRow($0) }
                    }
                }
                Section("Catalog — pick your own") {
                    ForEach(filtered(catalog.catalogGames.filter { !picks.hasPicked($0) })) { game in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(game.title)
                                Text(game.networkBadge).font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            if store.hasAllAccess {
                                playLink(game)
                            } else {
                                Button("Pick") {
                                    if store.picksRemaining(picks: picks) > 0 { pendingPick = game } else { showStore = true }
                                }.buttonStyle(.bordered)
                            }
                        }
                    }
                }
                if !updates.discoveredGames.isEmpty {
                    Section("New on the site — not yet audited") {
                        ForEach(filtered(updates.discoveredGames)) { game in
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(game.title); Text("🌐 Needs internet · new").font(.caption).foregroundStyle(.secondary)
                                }
                                Spacer()
                                Text("Soon").font(.caption).foregroundStyle(.secondary)
                            }
                        }
                    }
                }
            }
            .navigationTitle(catalog.app.displayName)
            .searchable(text: $searchText, prompt: "Search games")
            .overlay(alignment: .bottom) {
                if let toast {
                    Text(toast)
                        .font(.subheadline.weight(.semibold))
                        .padding(.horizontal, 16).padding(.vertical, 10)
                        .background(.black.opacity(0.8), in: Capsule())
                        .foregroundStyle(.white)
                        .padding(.bottom, 60)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(.easeInOut(duration: 0.25), value: toast)
            .onReceive(NotificationCenter.default.publisher(for: .deviceShaken)) { _ in
                // Debounce: motionEnded can fire more than once per shake,
                // which toggled fork->upstream instantly ("always upstream").
                let now = Date().timeIntervalSince1970
                guard now - ContentView.lastShake > 1.5 else { return }
                ContentView.lastShake = now
                // Shake toggles upstream <-> fork and force-syncs games.
                let next: GameSource = GameSource.current == .fork ? .upstream : .fork
                GameSource.current = next
                updates.resetDownloads()
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                Task {
                    await GamePatches.refresh()
                    toast = (next == .fork ? "Synced with fork" : "Back to upstream") + " · \(GamePatches.all.count) patches"
                    await updates.checkForUpdates()
                    try? await Task.sleep(for: .seconds(2.5))
                    toast = nil
                }
            }
            .toolbar {
                Menu {
                    ForEach(GameSource.allCases, id: \.self) { source in
                        Button {
                            GameSource.current = source
                            updates.resetDownloads()
                            Task { await updates.checkForUpdates() }
                        } label: {
                            if GameSource.current == source {
                                Label(source.rawValue, systemImage: "checkmark")
                            } else { Text(source.rawValue) }
                        }
                    }
                } label: { Image(systemName: "server.rack") }
                Button("Restore") { Task { await store.restore() } }
                Button("🏆") { GameCenterManager.shared.showLeaderboard() }
            }
        }
        .environmentObject(store).environmentObject(picks).environmentObject(updates)
        .task { await GamePatches.refresh(); await updates.checkForUpdates() }
        .sheet(isPresented: $showStore) { PickStoreView().environmentObject(store).environmentObject(picks) }
        .alert("Unlock \(pendingPick?.title ?? "")?",
            isPresented: Binding(get: { pendingPick != nil }, set: { if !$0 { pendingPick = nil } }),
            presenting: pendingPick) { game in
            Button("Use 1 pick — permanent") {
                picks.pick(game); pendingPick = nil
            }
            Button("Cancel", role: .cancel) { pendingPick = nil }
        } message: { game in
            Text(game.needsInternet
                 ? "This game needs an internet connection to play. This pick can't be undone."
                 : "This pick can't be undone. \(game.networkBadge) — it plays from the app, no download needed at play time.")
        }
    }
    private func filtered(_ games: [Catalog.Game]) -> [Catalog.Game] {
        searchText.isEmpty ? games
            : games.filter { $0.title.localizedCaseInsensitiveContains(searchText) }
    }
    private var remainingText: String {
        let r = store.picksRemaining(picks: picks); return r == Int.max ? "∞ (All Access)" : "\(r)"
    }
    @ViewBuilder private func playRow(_ game: Catalog.Game) -> some View {
        HStack { Text(game.title); Spacer(); Text(game.networkBadge).font(.caption).foregroundStyle(.secondary); playLink(game) }
    }
    private func playLink(_ game: Catalog.Game) -> some View {
        NavigationLink("Play") { GameScreen(game: game).environmentObject(updates) }
    }
}


/// Fullscreen game: no nav bar, no status bar, floating back button.
struct GameScreen: View {
    let game: Catalog.Game
    @Environment(\.dismiss) private var dismiss
    @State private var backVisible = true
    @State private var fadeTask: Task<Void, Never>?
    private func restartFade() {
        fadeTask?.cancel()
        fadeTask = Task {
            try? await Task.sleep(for: .seconds(3))
            if !Task.isCancelled { backVisible = false }
        }
    }
    var body: some View {
        WebGameView(game: game)
            .background(Color.black)
            .ignoresSafeArea()
            .toolbar(.hidden, for: .navigationBar)
            .statusBarHidden(true)
            .overlay(alignment: .topLeading) {
                Button { dismiss() } label: {
                    Image(systemName: "chevron.left")
                        .font(.headline)
                        .frame(width: 44, height: 44)
                        // Fade the colors, never the button's own opacity:
                        // animating .opacity on the button killed its hit
                        // testing after the fade (verified on device).
                        .background(.black.opacity(backVisible ? 0.35 : 0.10), in: Circle())
                        .foregroundStyle(.white.opacity(backVisible ? 1 : 0.35))
                        .contentShape(Circle())
                }
                .padding(.leading, 12)
                .padding(.top, 8)
                .animation(.easeInOut(duration: 0.4), value: backVisible)
                .zIndex(10)
            }
            .task { restartFade() }
    }
}


// MARK: - Shake to sync with fork
extension Notification.Name { static let deviceShaken = Notification.Name("deviceShaken") }
extension UIWindow {
    open override func motionEnded(_ motion: UIEvent.EventSubtype, with event: UIEvent?) {
        super.motionEnded(motion, with: event)
        if motion == .motionShake {
            NotificationCenter.default.post(name: .deviceShaken, object: nil)
        }
    }
}
