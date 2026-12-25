import GameKit
import UIKit

final class GameCenterManager: NSObject, GKGameCenterControllerDelegate {
    static let shared = GameCenterManager()
    private(set) var isAuthenticated = false

    func authenticate() {
        GKLocalPlayer.local.authenticateHandler = { [weak self] vc, error in
            if let vc = vc { Self.topVC()?.present(vc, animated: true) }
            self?.isAuthenticated = GKLocalPlayer.local.isAuthenticated
            if let error { print("[GameCenter] \(error.localizedDescription)") }
        }
    }
    func submit(score: Int, leaderboardID: String) {
        guard isAuthenticated else { return }
        Task { try? await GKLeaderboard.submitScore(score, context: 0,
                player: GKLocalPlayer.local, leaderboardIDs: [leaderboardID]) }
    }
    func unlock(achievementID: String) {
        guard isAuthenticated else { return }
        let a = GKAchievement(identifier: achievementID); a.percentComplete = 100; a.showsCompletionBanner = true
        GKAchievement.report([a]) { _ in }
    }
    func showLeaderboard() {
        guard isAuthenticated else { authenticate(); return }
        let vc = GKGameCenterViewController(state: .leaderboards)
        vc.gameCenterDelegate = self
        Self.topVC()?.present(vc, animated: true)
    }
    func gameCenterViewControllerDidFinish(_ c: GKGameCenterViewController) { c.dismiss(animated: true) }
    private static func topVC() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene
        var vc = scene?.windows.first(where: \.isKeyWindow)?.rootViewController
        while let p = vc?.presentedViewController { vc = p }
        return vc
    }
}
