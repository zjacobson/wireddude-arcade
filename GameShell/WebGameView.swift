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
    /// Cabinet CRT preview: scale the page down to fit the small screen
    /// and hide touch controls (attract mode, not playable here).
    var preview: Bool = false
    @EnvironmentObject var updates: UpdateManager

    func makeCoordinator() -> Coordinator { Coordinator(leaderboardID: game.leaderboardId) }
    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.allowsInlineMediaPlayback = true
        cfg.mediaTypesRequiringUserActionForPlayback = []
        let bridge = WKUserScript(source: """
          if (!document.querySelector('meta[name="viewport"]')) {
            var m = document.createElement('meta');
            m.name = 'viewport';
            m.content = 'width=device-width, initial-scale=1.0, viewport-fit=cover';
            document.head.appendChild(m);
          }
          window.GameShell = {
            postScore: s => window.webkit.messageHandlers.gameShell.postMessage({type:'score', value: Number(s)||0}),
            unlockAchievement: id => window.webkit.messageHandlers.gameShell.postMessage({type:'achievement', value: String(id)}),
            showLeaderboard: () => window.webkit.messageHandlers.gameShell.postMessage({type:'leaderboard'}),
            gameOver: s => window.webkit.messageHandlers.gameShell.postMessage({type:'gameOver', value: Number(s)||0})
          };
        """, injectionTime: .atDocumentStart, forMainFrameOnly: true)
        cfg.userContentController.addUserScript(bridge)
        if let patch = GamePatches.patch(for: game.slug) {
            cfg.userContentController.addUserScript(
                WKUserScript(source: patch, injectionTime: .atDocumentEnd, forMainFrameOnly: true))
        }
        if preview {
            // Force an 800px layout viewport: the CRT is ~190pt wide, so
            // the page renders at desktop width and scales down to fit.
            let previewScript = WKUserScript(source: """
              (function(){
                var m = document.querySelector('meta[name="viewport"]');
                if (!m) { m = document.createElement('meta'); m.name = 'viewport'; document.head.appendChild(m); }
                m.content = 'width=800, initial-scale=1.0';
                var s = document.createElement('style');
                s.textContent = '#touch,.touch-controls{display:none!important}';
                document.head.appendChild(s);
              })();
            """, injectionTime: .atDocumentStart, forMainFrameOnly: true)
            cfg.userContentController.addUserScript(previewScript)
        }
        cfg.userContentController.add(context.coordinator, name: "gameShell")
        let web = WKWebView(frame: .zero, configuration: cfg)
        web.scrollView.bounces = false
        web.isOpaque = true
        web.backgroundColor = .black
        web.scrollView.backgroundColor = .black

        if game.needsInternet, let remote = URL(string: GameSource.current.rewrite(game.remoteURL)) {
            loadRemote(web, url: remote)
        } else if let updated = updates.updatedCopy(for: game) {
            loadLocal(web, fileURL: updated)
        } else if let bundled = Bundle.main.url(forResource: game.file.replacingOccurrences(of: ".html", with: ""),
                                                 withExtension: "html", subdirectory: "Games") {
            loadLocal(web, fileURL: bundled)
        } else if let remote = URL(string: GameSource.current.rewrite(game.remoteURL)) {
            loadRemote(web, url: remote)
        }
        return web
    }
    func updateUIView(_ uiView: WKWebView, context: Context) {}
    /// Load a local game forcing UTF-8 (some games omit <meta charset>, which
    /// otherwise renders arrows/emoji as mojibake). Base URL keeps relative
    /// asset paths working.
    /// Remote load. raw.githubusercontent.com serves .html as text/plain,
    /// which WKWebView renders as source code — so for the fork source,
    /// fetch the bytes and load them as HTML explicitly.
    private func loadRemote(_ web: WKWebView, url: URL) {
        guard url.host == "raw.githubusercontent.com" else {
            web.load(URLRequest(url: url)); return
        }
        Task { @MainActor in
            if let (data, _) = try? await URLSession.shared.data(from: url) {
                web.load(data, mimeType: "text/html", characterEncodingName: "utf-8",
                         baseURL: URL(string: GameSource.current.baseURL) ?? url)
            } else {
                web.load(URLRequest(url: url))
            }
        }
    }
    private func loadLocal(_ web: WKWebView, fileURL: URL) {
        if let data = try? Data(contentsOf: fileURL) {
            web.load(data, mimeType: "text/html", characterEncodingName: "utf-8",
                     baseURL: fileURL.deletingLastPathComponent())
        } else {
            web.loadFileURL(fileURL, allowingReadAccessTo: fileURL.deletingLastPathComponent())
        }
    }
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


/// Per-game CSS/JS overrides from Patches.json, injected at load.
/// Survives website game updates; see Patches.json for policy.
enum GamePatches {
    struct Patch: Decodable { let css: String?; let js: String?; let skipGeneric: Bool? }
    /// Hot-swappable: fetched from the public fork branch so patch tweaks
    /// don't need an app rebuild. Bundled copy is the offline fallback;
    /// last fetched copy is cached in UserDefaults.
    private static let remoteURL = URL(string:
        "https://raw.githubusercontent.com/zjacobson/ai-games/arcade-patches/arcade-patches.json")!
    private(set) static var all: [String: Patch] = {
        if let cached = UserDefaults.standard.data(forKey: "patchesCache"),
           let decoded = try? JSONDecoder().decode([String: Patch].self, from: cached) {
            return decoded
        }
        guard let url = Bundle.main.url(forResource: "Patches", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let decoded = try? JSONDecoder().decode([String: Patch].self, from: data)
        else { return [:] }
        return decoded
    }()
    /// Short content hash of the active patch set, shown in the shake
    /// toast so stale-cache vs new-publish is visible at a glance.
    private(set) static var version: String = "bundled"
    @MainActor static func refresh() async {
        // Cache-bust: raw.githubusercontent CDN caches for minutes otherwise.
        let bust = URL(string: remoteURL.absoluteString + "?t=\(Int(Date().timeIntervalSince1970))")!
        var req = URLRequest(url: bust)
        req.cachePolicy = .reloadIgnoringLocalCacheData
        let previous = version
        guard let (data, _) = try? await URLSession.shared.data(for: req),
              let decoded = try? JSONDecoder().decode([String: Patch].self, from: data),
              !decoded.isEmpty
        else { print("[patches] refresh failed, keeping \(previous)"); return }
        // FNV-1a hash of the raw bytes: stable, short, changes on any edit.
        var hash: UInt64 = 0xcbf29ce484222325
        for byte in data { hash = (hash ^ UInt64(byte)) &* 0x100000001b3 }
        version = String(format: "%06x", hash & 0xffffff)
        print("[patches] \(previous) -> \(version) (\(decoded.count) patches)")
        all = decoded
        UserDefaults.standard.set(data, forKey: "patchesCache")
    }
    static func patch(for slug: String) -> String? {
        let p = all[slug]
        var script = ""
        if p?.skipGeneric != true, let generic = all["_all"]?.js { script += generic }
        guard let p else { return script.isEmpty ? nil : script }
        if let css = p.css {
            let escaped = css.replacingOccurrences(of: "\\", with: "\\\\")
                             .replacingOccurrences(of: "`", with: "\\`")
            script += "const s=document.createElement('style');s.textContent=`\(escaped)`;document.head.appendChild(s);"
        }
        if let js = p.js { script += js }
        return script.isEmpty ? nil : script
    }
}
