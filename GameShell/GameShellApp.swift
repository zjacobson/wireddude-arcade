import SwiftUI

@main
struct GameShellApp: App {
    init() { GameCenterManager.shared.authenticate() }
    var body: some Scene { WindowGroup { ContentView() } }
}
