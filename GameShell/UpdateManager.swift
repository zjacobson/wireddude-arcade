import Foundation
import Combine

/// Live-catalog + game updates, no App Store release required.
/// On launch (when online): fetch manifest.json from the games site.
///  - A game in the catalog with a newer `modified` stamp is re-downloaded
///    into Application Support/GameUpdates/ and WebGameView prefers that copy
///    over the bundled one. Offline play is unaffected: bundled/last-downloaded
///    copy is always there.
///  - A game in the manifest that is NOT in the shipped catalog is surfaced
///    via `discoveredGames` and treated as "functional-online" (labelled
///    Needs internet) until a shipped catalog audit classifies it.
/// Content updates only — this must never change the app's purpose or
/// features in a way that would bypass App Review (Guideline 2.5.2 / 4.7).
@MainActor
final class UpdateManager: ObservableObject {
    @Published private(set) var discoveredGames: [Catalog.Game] = []
    private var manifestKey: String { "manifestModifiedByFile-\(GameSource.current.rawValue)" }
    var updatesDir: URL {
        let d = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("GameUpdates", isDirectory: true)
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        return d
    }
    func updatedCopy(for game: Catalog.Game) -> URL? {
        let u = updatesDir.appendingPathComponent(game.file)
        return FileManager.default.fileExists(atPath: u.path) ? u : nil
    }
    /// Drop downloaded copies + stamps so the next check re-downloads
    /// everything. Needed when switching source, and when the fork branch
    /// changes without its manifest stamps moving.
    func resetDownloads() {
        try? FileManager.default.removeItem(at: updatesDir)
        UserDefaults.standard.removeObject(forKey: manifestKey)
    }
    func checkForUpdates() async {
        guard let url = URL(string: GameSource.current.manifestURL),
              let data = await fetchOK(url),
              let manifest = try? JSONDecoder().decode([ManifestEntry].self, from: data) else { return }
        var stamps = UserDefaults.standard.dictionary(forKey: manifestKey) as? [String: Double] ?? [:]
        let knownFiles = Set(Catalog.current.allGames.map(\.file))
        var discovered: [Catalog.Game] = []
        for entry in manifest {
            if !knownFiles.contains(entry.name) {
                discovered.append(Catalog.Game(slug: entry.name.replacingOccurrences(of: ".html", with: "").replacingOccurrences(of: "_", with: "-"),
                    file: entry.name, title: entry.title, sourceTitle: entry.title, sizeKB: entry.size / 1024,
                    remoteURL: GameSource.current.baseURL + entry.name,
                    leaderboardId: "", network: "functional-online", ipRisk: true, bundledInV1: false))
                continue
            }
            // Known game: re-download if the site copy is newer than ours.
            if let prev = stamps[entry.name], prev >= entry.modified { continue }
            // Only replace the working copy with a real 200 HTML response, so
            // a 404/503 error page from the site can't overwrite a game.
            if let gameURL = URL(string: GameSource.current.baseURL + entry.name),
               let html = await fetchOK(gameURL),
               let text = String(data: html.prefix(4096), encoding: .utf8)?.lowercased(),
               text.contains("<html") || text.contains("<!doctype html") {
                try? html.write(to: updatesDir.appendingPathComponent(entry.name), options: .atomic)
                stamps[entry.name] = entry.modified
            }
        }
        UserDefaults.standard.set(stamps, forKey: manifestKey)
        discoveredGames = discovered
    }
    /// GET that returns the body only for HTTP 200 with a non-empty body.
    private func fetchOK(_ url: URL) async -> Data? {
        guard let (data, response) = try? await URLSession.shared.data(from: url),
              (response as? HTTPURLResponse)?.statusCode == 200,
              !data.isEmpty else { return nil }
        return data
    }
    private struct ManifestEntry: Decodable { let name: String; let title: String; let size: Int; let modified: Double }
}
