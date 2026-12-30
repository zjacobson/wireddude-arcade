package com.wireddude.arcade.billing

import android.app.Activity
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.wireddude.arcade.ProductDef
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Real Google Play Billing (Billing Library 7) for the same product IDs as
 * iOS. Non-consumables: a purchase is owned until refunded, queryPurchases is
 * the restore path — the exact analogue of StoreKit currentEntitlements.
 * Requires the products to exist in Play Console before it can sell; until
 * then FakeStoreGateway runs the prototype.
 */
class PlayBillingGateway(
    private val activity: Activity,
    /** Catalog product IDs (iOS-style, e.g. com.wireddude.games.arcade.picks10).
     *  Play returns its own short IDs; we map them back so PickRules, which
     *  checks catalog IDs, actually sees what the user owns. */
    private val catalogProductIds: List<String>,
) : StoreGateway {
    private val client: BillingClient = BillingClient.newBuilder(activity)
        .setListener { _, purchases -> purchases?.forEach { handle(it) } }
        .enablePendingPurchases()
        .build()

    private suspend fun connect(): Boolean = suspendCancellableCoroutine { cont ->
        if (client.isReady) { cont.resume(true); return@suspendCancellableCoroutine }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
            }
            override fun onBillingServiceDisconnected() {}
        })
    }

    override suspend fun ownedProductIds(): Set<String> {
        if (!connect()) return emptySet()
        val result = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP).build())
        return result.purchasesList
            .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            .flatMap { it.products }
            .mapNotNull { playId -> catalogIdForPlay(playId) }
            .toSet()
    }

    override suspend fun purchase(product: ProductDef): PurchaseOutcome {
        if (!connect()) return PurchaseOutcome.Failed("Play Billing unavailable")
        val details: ProductDetails = client.queryProductDetails(QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productIdForPlay(product.productId))
                .setProductType(BillingClient.ProductType.INAPP).build())).build())
            .productDetailsList?.firstOrNull()
            ?: return PurchaseOutcome.Failed("Product not found in Play Console: ${product.productId}")
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details).build())).build()
        val result = client.launchBillingFlow(activity, flow)
        // Completion arrives via the PurchasesUpdatedListener -> ownedProductIds()
        // is re-queried by the UI layer; treat a clean launch as in-progress success path.
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) PurchaseOutcome.Success
               else PurchaseOutcome.Failed("Billing flow failed: ${result.responseCode}")
    }

    private fun handle(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !purchase.isAcknowledged) {
            val params = com.android.billingclient.api.AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken).build()
            client.acknowledgePurchase(params) { }
        }
    }

    /** Play product IDs cannot reuse the iOS bundle-style IDs verbatim in
     *  Play Console naming rules everywhere, so we keep one mapping table. */
    private fun productIdForPlay(iosStyleId: String): String = iosStyleId.substringAfterLast('.')

    /** Reverse of productIdForPlay. Unknown Play IDs are dropped. */
    private fun catalogIdForPlay(playId: String): String? =
        catalogProductIds.firstOrNull { productIdForPlay(it) == playId }
}
