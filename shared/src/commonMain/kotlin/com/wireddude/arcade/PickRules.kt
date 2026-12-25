package com.wireddude.arcade

/**
 * The pick-your-own rules, exactly as decided Dec 5, 2026 — pure Kotlin,
 * unit-tested, shared verbatim by iOS (and Android later, unchanged).
 *
 *  - Products grant pick allowances and STACK: Pick 10 + Pick 20 = 30 picks.
 *  - All Access = unlimited.
 *  - Picks are PERMANENT for the user: there is deliberately no un-pick.
 *  - Removal exception: if WE remove a game from the catalog (takedown /
 *    unfixable), picks spent on it stop counting — automatic re-credit.
 *  - Free games never cost a pick.
 */
object PickRules {
    const val ALL_ACCESS_ID = "com.wireddude.games.arcade.allaccess"

    fun hasAllAccess(ownedProductIds: Set<String>): Boolean = ALL_ACCESS_ID in ownedProductIds

    fun pickAllowance(catalog: Catalog, ownedProductIds: Set<String>): Int {
        if (hasAllAccess(ownedProductIds)) return Int.MAX_VALUE
        return catalog.products
            .filter { it.productId in ownedProductIds }
            .sumOf { it.picks ?: 0 }
    }

    /** Picks spent on games that are still in the catalog. */
    fun activePicks(catalog: Catalog, pickedSlugs: Set<String>): Set<String> {
        val live = catalog.allGames.map { it.slug }.toSet()
        return pickedSlugs intersect live
    }

    fun picksRemaining(catalog: Catalog, ownedProductIds: Set<String>, pickedSlugs: Set<String>): Int {
        if (hasAllAccess(ownedProductIds)) return Int.MAX_VALUE
        return maxOf(0, pickAllowance(catalog, ownedProductIds) - activePicks(catalog, pickedSlugs).size)
    }

    fun canPlay(catalog: Catalog, game: Game, ownedProductIds: Set<String>, pickedSlugs: Set<String>): Boolean =
        catalog.isFree(game) || hasAllAccess(ownedProductIds) || game.slug in pickedSlugs

    fun canPick(catalog: Catalog, game: Game, ownedProductIds: Set<String>, pickedSlugs: Set<String>): Boolean =
        !canPlay(catalog, game, ownedProductIds, pickedSlugs) &&
            picksRemaining(catalog, ownedProductIds, pickedSlugs) > 0
}
