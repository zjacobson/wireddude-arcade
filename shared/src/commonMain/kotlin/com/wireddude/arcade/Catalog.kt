package com.wireddude.arcade

import kotlinx.serialization.Serializable

/** Mirror of config/catalog.json — the single source of truth, now in Kotlin. */
@Serializable(with = NetworkTierSerializer::class)
enum class NetworkTier {
    OFFLINE, COSMETIC_ONLINE, FUNCTIONAL_ONLINE;

    val badge: String get() = when (this) {
        OFFLINE -> "📴 Offline"
        COSMETIC_ONLINE -> "🎨 Best online"
        FUNCTIONAL_ONLINE -> "🌐 Needs internet"
    }
    val needsInternet: Boolean get() = this == FUNCTIONAL_ONLINE
}

// Catalog.json writes tiers as "offline" / "cosmetic-online" / "functional-online".
object NetworkTierSerializer : kotlinx.serialization.KSerializer<NetworkTier> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "NetworkTier", kotlinx.serialization.descriptors.PrimitiveKind.STRING)
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: NetworkTier) =
        encoder.encodeString(when (value) {
            NetworkTier.OFFLINE -> "offline"
            NetworkTier.COSMETIC_ONLINE -> "cosmetic-online"
            NetworkTier.FUNCTIONAL_ONLINE -> "functional-online" })
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): NetworkTier =
        when (decoder.decodeString()) {
            "cosmetic-online" -> NetworkTier.COSMETIC_ONLINE
            "functional-online" -> NetworkTier.FUNCTIONAL_ONLINE
            else -> NetworkTier.OFFLINE
        }
}

@Serializable
data class Game(
    val slug: String,
    val file: String,
    val title: String,
    val sourceTitle: String = title,
    val sizeKB: Int = 0,
    val remoteURL: String = "",
    val leaderboardId: String = "",
    val network: NetworkTier = NetworkTier.OFFLINE,
    val ipRisk: Boolean = false,
    val bundledInV1: Boolean = false,
)

@Serializable
data class ProductDef(
    val id: String,
    val productId: String,
    val name: String,
    val picks: Int? = null,          // null = All Access (unlimited)
    val priceUSD: Double,
    val type: String = "non-consumable",
)

@Serializable
data class Catalog(
    val freeGames: List<Game>,
    val catalogGames: List<Game>,
    val products: List<ProductDef>,
    val manifestURL: String = "https://wireddude.github.io/ai-games/manifest.json",
) {
    val allGames: List<Game> get() = freeGames + catalogGames
    fun game(slug: String): Game? = allGames.firstOrNull { it.slug == slug }
    fun isFree(game: Game): Boolean = freeGames.any { it.slug == game.slug }
}
