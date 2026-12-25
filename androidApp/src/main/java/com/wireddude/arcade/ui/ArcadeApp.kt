package com.wireddude.arcade.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wireddude.arcade.Game
import com.wireddude.arcade.billing.StoreGateway
import com.wireddude.arcade.data.PicksStore
import com.wireddude.arcade.games.GameScreen
import com.wireddude.arcade.logic.LibraryModel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Library screen — a deliberate mirror of the iOS ContentView: same sections,
 * same badges, same confirmation before a permanent pick is spent, same
 * "Get picks" store. If it behaves differently from iOS, that's a bug.
 */
@Composable
fun ArcadeApp(model: LibraryModel, store: StoreGateway, picksStore: PicksStore, updatesDir: File) {
    var playing by remember { mutableStateOf<Game?>(null) }
    var pendingPick by remember { mutableStateOf<Game?>(null) }
    var showStore by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    if (playing != null) {
        Column(Modifier.fillMaxSize()) {
            TextButton(onClick = { playing = null }) { Text("← Library") }
            GameScreen(game = playing!!, model = model, updatesDir = updatesDir)
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item(key = "picks-$refresh") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🎟️ Picks remaining: ${if (model.hasAllAccess) "∞" else model.picksRemaining}", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showStore = true }) { Text("Get picks") }
            }
            HorizontalDivider()
        }
        item { Text("Free — included", style = MaterialTheme.typography.titleSmall) }
        items(model.freeGames(), key = { it.slug }) { game -> PlayRow(game) { playing = game } }
        if (model.myGames().isNotEmpty()) {
            item { Text("My Games", style = MaterialTheme.typography.titleSmall) }
            items(model.myGames(), key = { it.slug }) { game -> PlayRow(game) { playing = game } }
        }
        item { Text("Catalog — pick your own", style = MaterialTheme.typography.titleSmall) }
        items(model.unpickedCatalog(), key = { it.slug }) { game ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(game.title)
                    Text(game.network.badge, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { if (model.canPick(game)) pendingPick = game else showStore = true }) { Text("Pick") }
            }
        }
    }

    pendingPick?.let { game ->
        AlertDialog(
            onDismissRequest = { pendingPick = null },
            title = { Text("Unlock ${game.title}?") },
            text = { Text(if (game.network.needsInternet)
                "This game needs an internet connection to play. This pick is permanent and can't be undone."
                else "This pick is permanent and can't be undone. ${game.network.badge}") },
            confirmButton = { TextButton(onClick = {
                if (model.pick(game)) picksStore.save(model.pickedSlugs)
                pendingPick = null; refresh++
            }) { Text("Use 1 pick — permanent") } },
            dismissButton = { TextButton(onClick = { pendingPick = null }) { Text("Cancel") } },
        )
    }

    if (showStore) {
        AlertDialog(
            onDismissRequest = { showStore = false },
            title = { Text("Get Picks") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Picks are permanent and stack. A pick is only spent when you unlock a game, and the app always asks first.")
                    model.catalog.products.filter { it.productId !in model.ownedProductIds }.forEach { def ->
                        Button(onClick = { scope.launch {
                            store.purchase(def); model.restoreOwned(store.ownedProductIds()); refresh++
                        } }, modifier = Modifier.fillMaxWidth()) {
                            Text("${def.name} — ${def.picks?.let { "any $it games" } ?: "everything"} · $${"%.2f".format(def.priceUSD)}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { scope.launch {
                model.restoreOwned(store.restore()); refresh++
            } }) { Text("Restore purchases") } },
            dismissButton = { TextButton(onClick = { showStore = false }) { Text("Done") } },
        )
    }
}

@Composable
private fun PlayRow(game: Game, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(game.title)
        Text("${game.network.badge}  ▶", style = MaterialTheme.typography.bodySmall)
    }
}
