package com.wireddude.arcade.logic

import com.wireddude.arcade.Catalog
import com.wireddude.arcade.Game
import com.wireddude.arcade.PickRules

/**
 * The whole library screen as a pure-Kotlin model — NO Android imports, so
 * every behaviour is unit-tested on the JVM (testDebugUnitTest / CI) and is
 * guaranteed identical to iOS, because both shells feed the same inputs
 * (Catalog.json + owned product IDs + picked slugs) through PickRules.
 */
class LibraryModel(
    val catalog: Catalog,
    ownedProductIds: Set<String> = emptySet(),
    pickedSlugs: Set<String> = emptySet(),
) {
    var ownedProductIds: Set<String> = ownedProductIds
        private set
    var pickedSlugs: Set<String> = pickedSlugs
        private set

    val picksRemaining: Int get() = PickRules.picksRemaining(catalog, ownedProductIds, pickedSlugs)
    val hasAllAccess: Boolean get() = PickRules.hasAllAccess(ownedProductIds)

    fun canPlay(game: Game): Boolean = PickRules.canPlay(catalog, game, ownedProductIds, pickedSlugs)
    fun canPick(game: Game): Boolean = PickRules.canPick(catalog, game, ownedProductIds, pickedSlugs)

    fun freeGames(): List<Game> = catalog.freeGames
    fun myGames(): List<Game> = catalog.catalogGames.filter { it.slug in pickedSlugs || hasAllAccess }
    fun unpickedCatalog(): List<Game> = catalog.catalogGames.filterNot { it.slug in pickedSlugs || hasAllAccess }

    /** Spend a pick. Permanent: there is deliberately no un-pick (decided Dec 5). */
    fun pick(game: Game): Boolean {
        if (!canPick(game)) return false
        pickedSlugs = pickedSlugs + game.slug
        return true
    }

    fun grantProduct(productId: String) { ownedProductIds = ownedProductIds + productId }
    fun restoreOwned(productIds: Set<String>) { ownedProductIds = productIds }

    /** Where a game should be loaded from — same decision tree as iOS WebGameView. */
    fun loadSource(game: Game, hasUpdatedCopy: Boolean, isBundled: Boolean): LoadSource = when {
        game.network.needsInternet -> LoadSource.Remote(game.remoteURL)
        hasUpdatedCopy -> LoadSource.UpdatedCopy(game.file)
        isBundled -> LoadSource.BundledAsset("games/${game.file}")
        else -> LoadSource.Remote(game.remoteURL)
    }

    enum class LoadSourceKind { REMOTE, UPDATED, BUNDLED }
    sealed interface LoadSource {
        data class Remote(val url: String) : LoadSource
        data class UpdatedCopy(val file: String) : LoadSource
        data class BundledAsset(val assetPath: String) : LoadSource
    }
}
