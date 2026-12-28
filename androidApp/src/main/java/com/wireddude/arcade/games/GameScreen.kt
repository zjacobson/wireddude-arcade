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
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            @Suppress("DEPRECATION")
            settings.allowFileAccessFromFileURLs = true
            @Suppress("DEPRECATION")
            settings.allowUniversalAccessFromFileURLs = true
            settings.loadsImagesAutomatically = true
            // NOT wide viewport: it forces a 980px layout width and the
            // games render tiny/off-center. Device-width like iOS.
            settings.useWideViewPort = false
            settings.loadWithOverviewMode = false
            setInitialScale(100)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageStarted(view: android.webkit.WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    // Same viewport injection as iOS: without it, games
                    // lay out at physical pixels (inner=1080) instead of
                    // CSS pixels (inner=412) and render tiny/blank.
                    view?.evaluateJavascript(
                        "if(!document.querySelector('meta[name=viewport]')){" +
                        "var m=document.createElement('meta');m.name='viewport';" +
                        "m.content='width=device-width, initial-scale=1.0, viewport-fit=cover';" +
                        "document.head.appendChild(m);}", null)
                }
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
            when (val src = model.loadSource(game, hasUpdatedCopy = updated.exists(), isBundled = bundled)) {
                is LibraryModel.LoadSource.Remote -> loadUrl(src.url)
                is LibraryModel.LoadSource.UpdatedCopy -> loadUrl("file://${updated.absolutePath}")
                is LibraryModel.LoadSource.BundledAsset -> loadUrl("file:///android_asset/${src.assetPath}")
            }
            // Inject the bridge as early as WebView allows; games also work without it.
            evaluateJavascript(bridgeJs, null)
        }
    })
}
