package com.wireddude.arcade

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Stripped-down prototype: ONE plain Activity, ONE WebView, no Compose,
 * no shell logic. Loads a bundled game (default Breakout; override with
 * --es game pac-man.html). Isolates whether canvas painting works at all
 * in a bare WebView on this emulator.
 *
 * Launch: adb shell am start -n com.wireddude.games.arcade/com.wireddude.arcade.PrototypeActivity
 */
class PrototypeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = intent.getStringExtra("game") ?: "breakout.html"
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = false
        web.webViewClient = WebViewClient()
        setContentView(web)
        val html = assets.open("games/$file").bufferedReader().readText()
        val withMeta = if (html.contains("name=\"viewport\"")) html
            else html.replaceFirst("<head>",
                "<head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        web.loadDataWithBaseURL("file:///android_asset/games/", withMeta, "text/html", "utf-8", null)
    }
}
