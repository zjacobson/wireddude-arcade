import Foundation

/// Where game files + manifest come from. Upstream is production;
/// Fork serves the phone-fixes branch of zjacobson/ai-games via raw
/// GitHub content so upstream fixes can be tested before PRs merge.
enum GameSource: String, CaseIterable {
    case upstream = "Upstream site"
    case fork = "Fork (phone-fixes)"

    var baseURL: String {
        switch self {
        case .upstream: return "https://wireddude.github.io/ai-games/"
        case .fork: return "https://raw.githubusercontent.com/zjacobson/ai-games/phone-fixes/"
        }
    }
    var manifestURL: String { baseURL + "manifest.json" }

    static var current: GameSource {
        get { GameSource(rawValue: UserDefaults.standard.string(forKey: "gameSource") ?? "") ?? .upstream }
        set { UserDefaults.standard.set(newValue.rawValue, forKey: "gameSource") }
    }
    /// Catalog remoteURLs are upstream-shaped; rewrite onto the active source.
    func rewrite(_ urlString: String) -> String {
        let upstreamPrefix = "https://wireddude.github.io/ai-games/"
        guard urlString.hasPrefix(upstreamPrefix) else { return urlString }
        return baseURL + String(urlString.dropFirst(upstreamPrefix.count))
    }
}
