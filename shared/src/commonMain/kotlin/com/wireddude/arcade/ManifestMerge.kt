package com.wireddude.arcade

import kotlinx.serialization.Serializable

@Serializable
data class ManifestEntry(val name: String, val title: String, val size: Int = 0, val modified: Double = 0.0)

/**
 * Live-manifest merging (the UpdateManager logic, as pure functions):
 * known games with a newer stamp need re-download; unknown games are
 * "discovered" and default to FUNCTIONAL_ONLINE (labelled Needs internet)
 * until a shipped catalog audit classifies them.
 */
object ManifestMerge {
    fun needsRedownload(entry: ManifestEntry, knownStamps: Map<String, Double>): Boolean {
        val prev = knownStamps[entry.name] ?: return true
        return entry.modified > prev
    }

    fun discoveredGames(catalog: Catalog, manifest: List<ManifestEntry>): List<Game> {
        val known = catalog.allGames.map { it.file }.toSet()
        return manifest.filter { it.name !in known }.map { e ->
            Game(
                slug = e.name.removeSuffix(".html").replace('_', '-'),
                file = e.name,
                title = e.title,
                sourceTitle = e.title,
                sizeKB = e.size / 1024,
                remoteURL = "https://wireddude.github.io/ai-games/${e.name}",
                network = NetworkTier.FUNCTIONAL_ONLINE,
                ipRisk = true,               // unaudited = assume flagged until reviewed
                bundledInV1 = false,
            )
        }
    }
}
