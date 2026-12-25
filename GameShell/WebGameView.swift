import SwiftUI
import WebKit

/// Load strategy (per game, in order):
///  1. functional-online games -> the live URL (needs internet; UI badges it first)
///  2. a background-downloaded update in Application Support/GameUpdates/
///  3. the bundled copy (plays fully offline)
///  4. games discovered from the live manifest but not yet bundled -> live URL
/// JS bridge: GameShell.postScore(n) / gameOver(n) / unlockAchievement(id) / showLeaderboard()
struct WebGameView: UIViewRepresentable {
    let game: Catalog.Game
    @EnvironmentObject var updates: UpdateManager

    func makeCoordinator() -> Coordinator { Coordinator(leaderboardID: game.leaderboardId) }
    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.allowsInlineMediaPlayback = true
        cfg.mediaTypesRequiringUserActionForPlayback = []
        let bridge = WKUserScript(source: """
          window.GameShell = {
            postScore: s => window.webkit.messageHandlers.gameShell.postMessage({type:'score', value: Number(s)||0}),
            unlockAchievement: id => window.webkit.messageHandlers.gameShell.postMessage({type:'achievement', value: String(id)}),
            showLeaderboard: () => window.webkit.messageHandlers.gameShell.postMessage({type:'leaderboard'}),
            gameOver: s => window.webkit.messageHandlers.gameShell.postMessage({type:'gameOver', value: Number(s)||0})
          };
        """, injectionTime: .atDocumentStart, forMainFrameOnly: true)
        cfg.userContentController.addUserScript(bridge)
        cfg.userContentController.add(context.coordinator, name: "gameShell")
        let web = WKWebView(frame: .zero, configuration: cfg)
        web.scrollView.bounces = false; web.isOpaque = false

        if game.needsInternet, let remote = URL(string: game.remoteURL) {
            web.load(URLRequest(url: remote))
        } else if let updated = updates.updatedCopy(for: game) {
            web.loadFileURL(updated, allowingReadAccessTo: updated.deletingLastPathComponent())
        } else if let bundled = Bundle.main.url(forResource: game.file.replacingOccurrences(of: ".html", with: ""),
                                                 withExtension: "html", subdirectory: "Games") {
            web.loadFileURL(bundled, allowingReadAccessTo: bundled.deletingLastPathComponent())
        } else if let remote = URL(string: game.remoteURL) {
            web.load(URLRequest(url: remote))
        }
        return web
    }
    func updateUIView(_ uiView: WKWebView, context: Context) {}
    final class Coordinator: NSObject, WKScriptMessageHandler {
        let leaderboardID: String
        init(leaderboardID: String) { self.leaderboardID = leaderboardID }
        func userContentController(_ ucc: WKUserContentController, didReceive msg: WKScriptMessage) {
            guard let body = msg.body as? [String: Any], let type = body["type"] as? String else { return }
            switch type {
            case "score", "gameOver":
                if !leaderboardID.isEmpty, let v = body["value"] as? NSNumber {
                    GameCenterManager.shared.submit(score: v.intValue, leaderboardID: leaderboardID)
                }
            case "achievement":
                if let id = body["value"] as? String { GameCenterManager.shared.unlock(achievementID: id) }
            case "leaderboard": GameCenterManager.shared.showLeaderboard()
            default: break
            }
        }
    }
}
