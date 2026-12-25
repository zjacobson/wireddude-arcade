package com.wireddude.arcade

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PickRulesTest {
    private val free = Game("breakout", "breakout.html", "Breakout Classic")
    private val g1 = Game("neon-knights", "nk.html", "Neon Knights")
    private val g2 = Game("deep-space", "ds.html", "Deep Space")
    private val catalog = Catalog(
        freeGames = listOf(free),
        catalogGames = listOf(g1, g2),
        products = listOf(
            ProductDef("picks10", "com.wireddude.games.arcade.picks10", "Pick 10", picks = 10, priceUSD = 0.99),
            ProductDef("picks20", "com.wireddude.games.arcade.picks20", "Pick 20", picks = 20, priceUSD = 1.99),
            ProductDef("allaccess", PickRules.ALL_ACCESS_ID, "All Access", picks = null, priceUSD = 3.99),
        ),
    )
    private val p10 = setOf("com.wireddude.games.arcade.picks10")
    private val p20 = setOf("com.wireddude.games.arcade.picks20")

    @Test fun allowanceStacks() {
        assertEquals(10, PickRules.pickAllowance(catalog, p10))
        assertEquals(20, PickRules.pickAllowance(catalog, p20))
        assertEquals(30, PickRules.pickAllowance(catalog, p10 + p20))   // stacking, as decided
    }
    @Test fun allAccessIsUnlimited() {
        assertEquals(Int.MAX_VALUE, PickRules.picksRemaining(catalog, setOf(PickRules.ALL_ACCESS_ID), setOf(g1.slug)))
        assertTrue(PickRules.canPlay(catalog, g2, setOf(PickRules.ALL_ACCESS_ID), emptySet()))
    }
    @Test fun freeGamesNeverCostAPick() {
        assertTrue(PickRules.canPlay(catalog, free, emptySet(), emptySet()))
        assertFalse(PickRules.canPick(catalog, free, p10, emptySet()))
    }
    @Test fun picksAreSpentPermanently() {
        // No un-pick exists in the API; a spent pick reduces the remainder until allowance grows.
        assertEquals(9, PickRules.picksRemaining(catalog, p10, setOf(g1.slug)))
        assertTrue(PickRules.canPlay(catalog, g1, p10, setOf(g1.slug)))
        assertFalse(PickRules.canPick(catalog, g1, p10, setOf(g1.slug)))
    }
    @Test fun removedGameReCreditsThePick() {
        // g2 was picked, then WE removed it from the catalog (takedown):
        val smaller = catalog.copy(catalogGames = listOf(g1))
        assertEquals(10, PickRules.picksRemaining(smaller, p10, setOf(g2.slug)))
    }
    @Test fun discoveredGamesDefaultToNeedsInternet() {
        val found = ManifestMerge.discoveredGames(catalog, listOf(ManifestEntry("new_game.html", "New Game", 2048, 1.0)))
        assertEquals(1, found.size)
        assertEquals(NetworkTier.FUNCTIONAL_ONLINE, found[0].network)
        assertTrue(found[0].network.needsInternet)
    }
}
