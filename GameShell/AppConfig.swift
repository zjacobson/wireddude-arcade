// AppConfig.swift — the ONLY file that differs per white-label variant.
// It is generated at build time from config/apps.json + a per-app Config.json
// by scripts/generate_apps.py. Never hand-edit a generated copy.
import Foundation

struct AppConfig: Decodable {
    let mode: String              // "single" | "collection"
    let displayName: String
    let bundleSlug: String
    let gameFiles: [String]       // e.g. ["breakout.html"] or 10 / 50 files
    let gameTitles: [String]
    let leaderboardIDs: [String]  // parallel to gameFiles
    let showAds: Bool             // MUST be false for paid ($0.99 / $1.99) apps
    let accentHex: String

    static let current: AppConfig = {
        let url = Bundle.main.url(forResource: "Config", withExtension: "json")!
        let data = try! Data(contentsOf: url)
        return try! JSONDecoder().decode(AppConfig.self, from: data)
    }()
}
