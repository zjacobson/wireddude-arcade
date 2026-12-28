package com.wireddude.arcade.games

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.wireddude.arcade.Game
import com.wireddude.arcade.logic.LibraryModel
import java.io.File

/** Callbacks into the platform game-services layer (Play Games on Android,
 *  GameKit on iOS) — same four calls the HTML games can make on both. */
interface GameBridgeHost {
    fun postScore(leaderboardId: String, score: Int)
    fun unlockAchievement(achievementId: String)
    fun showLeaderboard()
    fun gameOver(leaderboardId: String, score: Int)
}

/** No-op host for the prototype (Play Games Services plugs in here later,
 *  exactly where GameCenterManager sits on iOS). */
object NoOpGameBridgeHost : GameBridgeHost {
    override fun postScore(leaderboardId: String, score: Int) {}
    override fun unlockAchievement(achievementId: String) {}
    override fun showLeaderboard() {}
    override fun gameOver(leaderboardId: String, score: Int) {}
}

class GameShellJsInterface(private val game: Game, private val host: GameBridgeHost) {
    @JavascriptInterface fun postScore(score: Int) = host.postScore(game.leaderboardId, score)
    @JavascriptInterface fun gameOver(score: Int) = host.gameOver(game.leaderboardId, score)
    @JavascriptInterface fun unlockAchievement(id: String) = host.unlockAchievement(id)
    @JavascriptInterface fun showLeaderboard() = host.showLeaderboard()
}

/**
 * The game view — Android WebView, mirroring iOS WebGameView decision-for-decision:
 * the SAME injected window.GameShell bridge, the SAME load-source tree
 * (LibraryModel.loadSource, unit-tested), bundled assets play fully offline.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GameScreen(game: Game, model: LibraryModel, updatesDir: File, host: GameBridgeHost = NoOpGameBridgeHost) {
    AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
        WebView(context).apply {
            // SOFTWARE layer: Compose AndroidView + hardware layer would not
            // paint game canvases on the emulator (fullscreen moved to
            // GameActivity for the same reason). Preview-only now.
            setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            @Suppress("DEPRECATION")
            settings.allowFileAccessFromFileURLs = true
            @Suppress("DEPRECATION")
            settings.allowUniversalAccessFromFileURLs = true
            settings.loadsImagesAutomatically = true
            // Wide viewport ON enables <meta viewport> support; the meta
            // itself (injected into the HTML below) sets device-width.
            // Without the meta, layout is 980px; without wide viewport,
            // layout is physical pixels (1080). Both wrong — need both.
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = false
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webViewClient = object : android.webkit.WebViewClient() {
                override fun onReceivedError(view: android.webkit.WebView?, request: android.webkit.WebResourceRequest?, error: android.webkit.WebResourceError?) {
                    android.util.Log.e("GameScreen", "load error ${error?.errorCode} ${error?.description} ${request?.url}")
                }
                override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                    android.util.Log.i("GameScreen", "loaded $url title=${view?.title}")
                    // Games size their canvas from window dimensions at
                    // load; if the WebView was still 0-height then, the
                    // canvas stays blank. Nudge a resize once laid out.
                    view?.postDelayed({
                        view.evaluateJavascript(
                            "window.dispatchEvent(new Event('resize'));" +
                            "'inner='+window.innerWidth+'x'+window.innerHeight+" +
                            "' canvas='+Array.from(document.querySelectorAll('canvas'))" +
                            ".map(c=>c.width+'x'+c.height).join(',')",
                        ) { result -> android.util.Log.i("GameScreen", "viewport $result") }
                    }, 350)
                }
            }
            addJavascriptInterface(GameShellJsInterface(game, host), "GameShellAndroid")
            val bridgeJs = """
                window.GameShell = {
                  postScore: s => window.GameShellAndroid.postScore(Number(s)||0),
                  unlockAchievement: id => window.GameShellAndroid.unlockAchievement(String(id)),
                  showLeaderboard: () => window.GameShellAndroid.showLeaderboard(),
                  gameOver: s => window.GameShellAndroid.gameOver(Number(s)||0)
                };
            """.trimIndent()
            val updated = File(updatesDir, game.file)
            val bundled = try { context.assets.open("games/${game.file}").close(); true } catch (e: Exception) { false }
            fun withViewport(html: String): String =
                if (html.contains("name=\"viewport\"") || html.contains("name='viewport'")) html
                else html.replaceFirst("<head>",
                    "<head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, viewport-fit=cover\">")
            when (val src = model.loadSource(game, hasUpdatedCopy = updated.exists(), isBundled = bundled)) {
                is LibraryModel.LoadSource.Remote -> loadUrl(src.url)
                is LibraryModel.LoadSource.UpdatedCopy -> loadDataWithBaseURL(
                    "file://${updated.parent}/", withViewport(updated.readText()),
                    "text/html", "utf-8", null)
                is LibraryModel.LoadSource.BundledAsset -> loadDataWithBaseURL(
                    "file:///android_asset/games/",
                    withViewport(context.assets.open(src.assetPath).bufferedReader().readText()),
                    "text/html", "utf-8", null)
            }
            // Inject the bridge as early as WebView allows; games also work without it.
            evaluateJavascript(bridgeJs, null)
        }
    })
}
