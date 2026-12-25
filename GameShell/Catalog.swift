import Foundation

struct Catalog: Decodable {
    struct Game: Decodable, Identifiable, Hashable {
        let slug: String; let file: String; let title: String; let sourceTitle: String
        let sizeKB: Int; let remoteURL: String; let leaderboardId: String
        /// "offline" | "cosmetic-online" | "functional-online"
        let network: String; let ipRisk: Bool; let bundledInV1: Bool
        var id: String { slug }
        var needsInternet: Bool { network == "functional-online" }
        var networkBadge: String {
            switch network {
            case "offline": return "📴 Offline"
            case "cosmetic-online": return "🎨 Best online"
            default: return "🌐 Needs internet"
            }
        }
    }
    struct ProductDef: Decodable, Identifiable {
        let id: String; let productId: String; let name: String
        let picks: Int?; let priceUSD: Double; let type: String
    }
    struct AppInfo: Decodable { let displayName: String; let bundleId: String }
    let app: AppInfo; let manifestURL: String
    let freeGames: [Game]; let catalogGames: [Game]; let products: [ProductDef]

    static let current: Catalog = {
        let url = Bundle.main.url(forResource: "Catalog", withExtension: "json")!
        return try! JSONDecoder().decode(Catalog.self, from: try! Data(contentsOf: url))
    }()
    var allGames: [Game] { freeGames + catalogGames }
    func game(slug: String) -> Game? { allGames.first { $0.slug == slug } }
    func isFree(_ g: Game) -> Bool { freeGames.contains(g) }
}
