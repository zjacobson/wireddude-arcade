import SwiftUI

@main
struct GameShellApp: App {
    // Game Center auth is lazy (trophy button / first score), not at launch:
    // on a free personal team there are no leaderboards to talk to yet, and
    // launch-time auth just spams the console. Flip back to launch auth
    // when the paid program + App Store Connect leaderboards exist.
    var body: some Scene { WindowGroup { ContentView() } }
}
