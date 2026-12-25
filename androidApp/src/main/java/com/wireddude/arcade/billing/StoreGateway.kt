package com.wireddude.arcade.billing

import com.wireddude.arcade.ProductDef

/**
 * The store seam — Android counterpart of iOS StoreManager.
 * FakeStoreGateway makes the prototype fully testable (unit tests, CI,
 * emulator) with zero Play Console setup. PlayBillingGateway is the real
 * Google Play implementation; which one runs is a single line in MainActivity.
 * Product IDs are identical to iOS on purpose.
 */
interface StoreGateway {
    suspend fun ownedProductIds(): Set<String>
    suspend fun purchase(product: ProductDef): PurchaseOutcome
    suspend fun restore(): Set<String> = ownedProductIds()
}

sealed interface PurchaseOutcome {
    data object Success : PurchaseOutcome
    data object Cancelled : PurchaseOutcome
    data class Failed(val message: String) : PurchaseOutcome
}

/** Simulated store: purchases succeed instantly, ownership persists in memory. */
class FakeStoreGateway(initiallyOwned: Set<String> = emptySet()) : StoreGateway {
    private val owned = initiallyOwned.toMutableSet()
    override suspend fun ownedProductIds(): Set<String> = owned.toSet()
    override suspend fun purchase(product: ProductDef): PurchaseOutcome {
        owned += product.productId; return PurchaseOutcome.Success
    }
}
