package com.wireddude.arcade

import com.wireddude.arcade.logic.LibraryModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Behavioural parity tests: these are the ANDROID readings of the exact
 *  scenarios the iOS side must satisfy through the same PickRules. */
class LibraryModelTest {
    private val free = Game("breakout", "breakout.html", "Breakout Classic")
    private val offline = Game("neon-knights", "nk.html", "Neon Knights", network = NetworkTier.OFFLINE)
    private val online = Game("chess", "chess.html", "Chess", network = NetworkTier.FUNCTIONAL_ONLINE,
        remoteURL = "https://wireddude.github.io/ai-games/chess.html")
    private val catalog = Catalog(listOf(free), listOf(offline, online), listOf(
        ProductDef("picks10", "com.wireddude.games.arcade.picks10", "Pick 10", 10, 0.99),
        ProductDef("picks20", "com.wireddude.games.arcade.picks20", "Pick 20", 20, 1.99),
        ProductDef("allaccess", "com.wireddude.games.arcade.allaccess", "All Access", null, 3.99)))
    private val p10 = "com.wireddude.games.arcade.picks10"

    @Test fun sectionsSplitByOwnership() {
        val m = LibraryModel(catalog, ownedProductIds = setOf(p10))
        assertEquals(listOf(free), m.freeGames())
        assertEquals(2, m.unpickedCatalog().size)
        assertTrue(m.pick(offline))
        assertEquals(listOf(offline), m.myGames())
        assertEquals(listOf(online), m.unpickedCatalog())
    }
    @Test fun cannotPickWithoutAllowance() {
        val m = LibraryModel(catalog)
        assertFalse(m.pick(offline))
        assertEquals(0, m.picksRemaining)
    }
    @Test fun pickingIsPermanentAndDecrements() {
        val m = LibraryModel(catalog, ownedProductIds = setOf(p10))
        assertTrue(m.pick(online))
        assertEquals(9, m.picksRemaining)
        assertFalse(m.canPick(online))           // already owned — and there is no un-pick to call
        assertTrue(m.canPlay(online))
    }
    @Test fun loadSourcePrefersBundledOfflineAndRemoteForOnline() {
        val m = LibraryModel(catalog)
        assertTrue(m.loadSource(offline, hasUpdatedCopy = false, isBundled = true) is LibraryModel.LoadSource.BundledAsset)
        assertTrue(m.loadSource(offline, hasUpdatedCopy = true, isBundled = true) is LibraryModel.LoadSource.UpdatedCopy)
        val remote = m.loadSource(online, hasUpdatedCopy = true, isBundled = true)
        assertTrue(remote is LibraryModel.LoadSource.Remote)   // online games stream even if an old copy exists
    }
    @Test fun badgesMatchTheShippedWording() {
        assertEquals("📴 Offline", NetworkTier.OFFLINE.badge)
        assertEquals("🌐 Needs internet", NetworkTier.FUNCTIONAL_ONLINE.badge)
    }
}
