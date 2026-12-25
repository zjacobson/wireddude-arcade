package com.wireddude.arcade

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.wireddude.arcade.billing.FakeStoreGateway
import com.wireddude.arcade.billing.StoreGateway
import com.wireddude.arcade.data.CatalogLoader
import com.wireddude.arcade.data.SharedPrefsPicksStore
import com.wireddude.arcade.logic.LibraryModel
import com.wireddude.arcade.ui.ArcadeApp
import kotlinx.coroutines.runBlocking
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val catalog = CatalogLoader.fromAssets(this)
        val picksStore = SharedPrefsPicksStore(this)
        // Prototype: the fake store makes purchases testable with no Play Console.
        // Ship build: swap this one line for PlayBillingGateway(this).
        val store: StoreGateway = FakeStoreGateway()
        val owned = runBlocking { store.ownedProductIds() }
        val model = LibraryModel(catalog, ownedProductIds = owned, pickedSlugs = picksStore.load())
        val updatesDir = File(filesDir, "GameUpdates")
        setContent { MaterialTheme { ArcadeApp(model, store, picksStore, updatesDir) } }
    }
}
