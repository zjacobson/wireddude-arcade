package com.wireddude.arcade.games

import com.wireddude.arcade.Catalog
import com.wireddude.arcade.Game
import com.wireddude.arcade.ManifestEntry
import com.wireddude.arcade.ManifestMerge
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Android twin of iOS UpdateManager, built on the shared ManifestMerge:
 * fetch manifest.json -> re-download newer known games into filesDir ->
 * surface unknown games as discovered (Needs internet until audited).
 */
class UpdateChecker(private val catalog: Catalog, private val updatesDir: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun check(stamps: MutableMap<String, Double>): List<Game> {
        val text = httpGet(catalog.manifestURL) ?: return emptyList()
        val manifest = runCatching { json.decodeFromString<List<ManifestEntry>>(text) }.getOrNull() ?: return emptyList()
        for (entry in manifest) {
            if (catalog.allGames.any { it.file == entry.name } && ManifestMerge.needsRedownload(entry, stamps)) {
                val html = httpGet("https://wireddude.github.io/ai-games/${entry.name}") ?: continue
                updatesDir.mkdirs()
                File(updatesDir, entry.name).writeText(html)
                stamps[entry.name] = entry.modified
            }
        }
        return ManifestMerge.discoveredGames(catalog, manifest)
    }

    private fun httpGet(url: String): String? = runCatching {
        (URL(url).openConnection() as HttpURLConnection).run {
            connectTimeout = 10_000; readTimeout = 15_000
            if (responseCode == 200) inputStream.bufferedReader().readText() else null
        }
    }.getOrNull()
}
