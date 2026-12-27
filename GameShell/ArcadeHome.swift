import SwiftUI

/// Neon palette shared by the glam UI (Concept A cabinet + Concept B grid).
enum Neon {
    static let bg = Color(red: 0.03, green: 0.03, blue: 0.10)
    static let pink = Color(red: 1.0, green: 0.20, blue: 0.60)
    static let cyan = Color(red: 0.10, green: 0.85, blue: 1.0)
    static let orange = Color(red: 1.0, green: 0.55, blue: 0.15)
    static let tileColors: [[Color]] = [
        [pink, Color.purple], [cyan, Color.blue], [orange, pink],
        [Color.green, cyan], [Color.purple, pink], [Color.yellow, orange],
    ]
    static func tileGradient(for slug: String) -> LinearGradient {
        let idx = abs(slug.hashValue) % tileColors.count
        return LinearGradient(colors: tileColors[idx], startPoint: .topLeading, endPoint: .bottomTrailing)
    }
}

/// Launch loading screen: cabinet silhouette, INSERT COIN, pixel progress.
struct LoadingView: View {
    @State private var progress: CGFloat = 0
    var body: some View {
        ZStack {
            Neon.bg.ignoresSafeArea()
            VStack(spacing: 18) {
                Text("WIRED DUDE")
                    .font(.system(size: 40, weight: .black, design: .rounded))
                    .foregroundStyle(Neon.pink)
                    .shadow(color: Neon.pink, radius: 12)
                Text("A R C A D E")
                    .font(.system(size: 22, weight: .bold, design: .rounded))
                    .foregroundStyle(Neon.cyan)
                    .shadow(color: Neon.cyan, radius: 10)
                Image(systemName: "gamecontroller.fill")
                    .font(.system(size: 64))
                    .foregroundStyle(.white)
                    .shadow(color: Neon.cyan, radius: 16)
                    .padding(.vertical, 12)
                Text("INSERT COIN")
                    .font(.system(.headline, design: .monospaced).weight(.bold))
                    .foregroundStyle(.yellow)
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        RoundedRectangle(cornerRadius: 6).stroke(Neon.cyan, lineWidth: 2)
                        RoundedRectangle(cornerRadius: 4)
                            .fill(LinearGradient(colors: [Neon.pink, Neon.cyan],
                                                 startPoint: .leading, endPoint: .trailing))
                            .frame(width: max(0, geo.size.width * progress - 6))
                            .padding(3)
                    }
                }
                .frame(width: 240, height: 22)
                Text("LOADING…")
                    .font(.system(.caption, design: .monospaced))
                    .foregroundStyle(.white.opacity(0.7))
            }
        }
        .task {
            withAnimation(.easeInOut(duration: 1.4)) { progress = 1 }
        }
    }
}

/// Concept A: one cabinet, live mini-browser preview in the CRT,
/// swipe/arrows through playable games (free + picked + all-access).
struct CabinetView: View {
    let games: [Catalog.Game]
    @State private var index = 0
    private var game: Catalog.Game? { games.indices.contains(index) ? games[index] : games.first }

    var body: some View {
        ZStack {
            Neon.bg.ignoresSafeArea()
            if let game {
                VStack(spacing: 14) {
                    cabinet(game)
                    HStack {
                        Button { step(-1) } label: { Image(systemName: "chevron.left.circle.fill").font(.title) }
                        VStack(spacing: 2) {
                            Text(game.title).font(.title2.weight(.bold)).foregroundStyle(.white)
                            Text(game.networkBadge).font(.caption).foregroundStyle(.white.opacity(0.7))
                        }
                        .frame(maxWidth: .infinity)
                        Button { step(1) } label: { Image(systemName: "chevron.right.circle.fill").font(.title) }
                    }
                    .foregroundStyle(Neon.cyan)
                    .padding(.horizontal)
                    NavigationLink {
                        GameScreen(game: game)
                    } label: {
                        Label("PLAY", systemImage: "play.fill")
                            .font(.title3.weight(.black))
                            .frame(width: 220, height: 54)
                            .background(LinearGradient(colors: [Neon.pink, Neon.orange],
                                                       startPoint: .leading, endPoint: .trailing),
                                        in: Capsule())
                            .foregroundStyle(.white)
                            .shadow(color: Neon.pink.opacity(0.7), radius: 12)
                    }
                    Text("\(index + 1) / \(games.count)")
                        .font(.caption.monospaced()).foregroundStyle(.white.opacity(0.5))
                }
                .padding(.vertical)
                .gesture(DragGesture(minimumDistance: 40).onEnded { v in
                    step(v.translation.width < 0 ? 1 : -1)
                })
            } else {
                Text("No playable games yet").foregroundStyle(.white)
            }
        }
    }

    private func step(_ d: Int) {
        guard !games.isEmpty else { return }
        index = (index + d + games.count) % games.count
    }

    @ViewBuilder private func cabinet(_ game: Catalog.Game) -> some View {
        VStack(spacing: 0) {
            // Marquee
            Text("WIRED DUDE ARCADE")
                .font(.system(size: 20, weight: .black, design: .rounded))
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(LinearGradient(colors: [Neon.pink, Color.purple, Neon.cyan],
                                           startPoint: .leading, endPoint: .trailing))
            // CRT with live preview (attract mode, not interactive)
            ZStack {
                Color.black
                WebGameView(game: game)
                    .allowsHitTesting(false)
                // Scanlines
                Canvas { ctx, size in
                    var y: CGFloat = 0
                    while y < size.height {
                        ctx.fill(Path(CGRect(x: 0, y: y, width: size.width, height: 1)),
                                 with: .color(.black.opacity(0.25)))
                        y += 3
                    }
                }
                .allowsHitTesting(false)
            }
            .aspectRatio(4 / 3, contentMode: .fit)
            .clipShape(RoundedRectangle(cornerRadius: 18))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Neon.cyan.opacity(0.6), lineWidth: 2))
            .padding(14)
            .background(Color(red: 0.08, green: 0.08, blue: 0.18))
            // Control deck
            HStack(spacing: 36) {
                VStack(spacing: 0) {
                    Circle().fill(Color.red).frame(width: 34, height: 34)
                        .shadow(color: .red, radius: 6)
                    Rectangle().fill(.gray).frame(width: 6, height: 22)
                    Ellipse().fill(.black).frame(width: 52, height: 14)
                }
                Circle().fill(Color.yellow).frame(width: 44, height: 44)
                    .shadow(color: .yellow, radius: 8)
                Circle().fill(Neon.pink).frame(width: 44, height: 44)
                    .shadow(color: Neon.pink, radius: 8)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .background(Color(red: 0.05, green: 0.05, blue: 0.14))
        }
        .clipShape(RoundedRectangle(cornerRadius: 22))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(Neon.pink.opacity(0.5), lineWidth: 2))
        .shadow(color: Neon.pink.opacity(0.45), radius: 24)
        .padding(.horizontal, 18)
        .id(game.slug)
    }
}

/// Concept B: neon grid for the full catalog.
struct CatalogGridView: View {
    let games: [Catalog.Game]
    let isPlayable: (Catalog.Game) -> Bool
    let onPick: (Catalog.Game) -> Void
    @State private var searchText = ""
    private var shown: [Catalog.Game] {
        searchText.isEmpty ? games : games.filter { $0.title.localizedCaseInsensitiveContains(searchText) }
    }
    var body: some View {
        ZStack {
            Neon.bg.ignoresSafeArea()
            ScrollView {
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 14),
                                    GridItem(.flexible(), spacing: 14)], spacing: 14) {
                    ForEach(shown) { game in tile(game) }
                }
                .padding()
            }
        }
        .searchable(text: $searchText, prompt: "Search \(games.count) games")
    }

    @ViewBuilder private func tile(_ game: Catalog.Game) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            ZStack(alignment: .topLeading) {
                RoundedRectangle(cornerRadius: 14)
                    .fill(Neon.tileGradient(for: game.slug))
                    .frame(height: 92)
                    .overlay(
                        Image(systemName: "gamecontroller.fill")
                            .font(.largeTitle).foregroundStyle(.white.opacity(0.85))
                    )
                Text(isPlayable(game) ? "PLAY" : "PICK")
                    .font(.caption2.weight(.black))
                    .padding(.horizontal, 8).padding(.vertical, 3)
                    .background(Neon.pink, in: Capsule())
                    .foregroundStyle(.white)
                    .padding(8)
            }
            Text(game.title).font(.subheadline.weight(.bold)).foregroundStyle(.white).lineLimit(1)
            Text(game.networkBadge).font(.caption2).foregroundStyle(.white.opacity(0.65))
        }
        .padding(10)
        .background(Color.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(Neon.cyan.opacity(0.25)))
        .contentShape(RoundedRectangle(cornerRadius: 18))
        .onTapGesture { if !isPlayable(game) { onPick(game) } }
        .background(
            Group {
                if isPlayable(game) {
                    NavigationLink("") { GameScreen(game: game) }.opacity(0)
                }
            }
        )
    }
}
