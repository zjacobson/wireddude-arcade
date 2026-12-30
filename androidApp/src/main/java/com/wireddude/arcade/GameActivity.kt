package com.wireddude.arcade

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File

/**
 * Fullscreen game player: plain Activity + bare WebView, proven by
 * PrototypeActivity (2026-12-27) after Compose AndroidView failed to
 * paint game canvases on the emulator. System back returns to the
 * launching tab naturally via the activity stack.
 * Extras: file (bundled asset name), remoteUrl (for streamed games).
 */
class GameActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = intent.getStringExtra("file") ?: ""
        val remoteUrl = intent.getStringExtra("remoteUrl")
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = true
        @Suppress("DEPRECATION") web.settings.allowFileAccessFromFileURLs = true
        @Suppress("DEPRECATION") web.settings.allowUniversalAccessFromFileURLs = true
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = false
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        web.webViewClient = WebViewClient()
        web.setBackgroundColor(android.graphics.Color.BLACK)
        setContentView(web)
        val source = getSharedPreferences("arcade", MODE_PRIVATE)
            .getString("gameSource", "upstream") ?: "upstream"
        if (source == "fork" && file.isNotEmpty()) {
            // Dev tool parity with iOS: load the fork's phone-fixes copy.
            Thread {
                try {
                    val html = java.net.URL(
                        "https://raw.githubusercontent.com/zjacobson/ai-games/phone-fixes/$file")
                        .readText()
                    runOnUiThread {
                        web.loadDataWithBaseURL(
                            "https://raw.githubusercontent.com/zjacobson/ai-games/phone-fixes/",
                            withViewport(html), "text/html", "utf-8", null)
                    }
                } catch (e: Exception) {
                    runOnUiThread { if (remoteUrl != null) web.loadUrl(remoteUrl) }
                }
            }.start()
            return
        }
        // Same folder MainActivity/UpdateChecker write to.
        val updated = File(File(filesDir, "GameUpdates"), file)
        when {
            updated.exists() -> web.loadDataWithBaseURL(
                "file://${updated.parent}/", withViewport(updated.readText()),
                "text/html", "utf-8", null)
            file.isNotEmpty() && assetExists("games/$file") -> web.loadDataWithBaseURL(
                "file:///android_asset/games/",
                withViewport(assets.open("games/$file").bufferedReader().readText()),
                "text/html", "utf-8", null)
            remoteUrl != null -> web.loadUrl(remoteUrl)
        }
    }
    private fun assetExists(path: String) =
        try { assets.open(path).close(); true } catch (e: Exception) { false }
    private fun withViewport(html: String): String =
        if (html.contains("name=\"viewport\"") || html.contains("name='viewport'")) html
        else html.replaceFirst("<head>",
            "<head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, viewport-fit=cover\">")
}
