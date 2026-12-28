package com.wireddude.arcade.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wireddude.arcade.Game
import com.wireddude.arcade.R
import com.wireddude.arcade.billing.PurchaseOutcome
import com.wireddude.arcade.billing.StoreGateway
import com.wireddude.arcade.data.PicksStore
import com.wireddude.arcade.games.GameScreen
import com.wireddude.arcade.logic.LibraryModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val Bg = Color(0xFF08081A)
private val Pink = Color(0xFFFF3385)
private val Cyan = Color(0xFF19D9FF)
private val Orange = Color(0xFFFF8C26)

/**
 * Glam UI at parity with iOS (Dec 27): INSERT COIN loading screen,
 * Arcade tab = rendered cabinet with live CRT preview for playable
 * games, Catalog tab = neon grid of all 57. Same pick/store rules.
 */
@Composable
fun ArcadeApp(model: LibraryModel, store: StoreGateway, picksStore: PicksStore, updatesDir: File) {
    var loading by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf<Game?>(null) }
    var pendingPick by remember { mutableStateOf<Game?>(null) }
    var showStore by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    var refresh by remember { mutableStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { delay(2600); loading = false }
    LaunchedEffect(toast) { if (toast != null) { delay(2500); toast = null } }

    if (loading) { LoadingScreen(); return }
    if (playing != null) {
        // Fullscreen play is a plain Activity + bare WebView (GameActivity):
        // Compose AndroidView would not paint game canvases (proven by
        // PrototypeActivity, 2026-12-27). Back returns to this tab.
        val ctx = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.runtime.LaunchedEffect(playing) {
            val g = playing!!
            ctx.startActivity(android.content.Intent(ctx, com.wireddude.arcade.GameActivity::class.java).apply {
                putExtra("file", g.file)
                putExtra("remoteUrl", g.remoteURL)
            })
            playing = null
        }
    }

    val playable = model.freeGames() + model.myGames()
    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { showStore = true }) {
                    Text("🎟️ ${if (model.hasAllAccess) "∞" else model.picksRemaining}",
                        color = Color.White, fontSize = 18.sp)
                }
                Text("WiredDude Arcade", color = Color.White, fontWeight = FontWeight.Bold)
                val ctx2 = androidx.compose.ui.platform.LocalContext.current
                var source by remember {
                    mutableStateOf(ctx2.getSharedPreferences("arcade", android.content.Context.MODE_PRIVATE)
                        .getString("gameSource", "upstream") ?: "upstream")
                }
                TextButton(onClick = {
                    source = if (source == "upstream") "fork" else "upstream"
                    ctx2.getSharedPreferences("arcade", android.content.Context.MODE_PRIVATE)
                        .edit().putString("gameSource", source).apply()
                    toast = "Source: $source"
                }) { Text(if (source == "fork") "⑂ fork" else "⑂ upstream", color = Cyan, fontSize = 13.sp) }
            }
            Box(Modifier.weight(1f)) {
                if (tab == 0) {
                    CabinetCarousel(playable, model, updatesDir) { playing = it }
                } else {
                    CatalogGrid(model, refresh) { game ->
                        if (model.canPlay(game)) playing = game
                        else if (model.canPick(game)) pendingPick = game
                        else showStore = true
                    }
                }
            }
            NavigationBar(containerColor = Color(0xFF10102A)) {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                    icon = { Text("🕹️") }, label = { Text("Arcade") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                    icon = { Text("▦") }, label = { Text("Catalog") })
            }
        }
        toast?.let {
            Text(it, color = Color.White, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp)
                    .background(Color.Black.copy(alpha = 0.85f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 10.dp))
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
                if (model.pick(game)) { picksStore.save(model.pickedSlugs); toast = "Unlocked ${game.title}" }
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
                    Text("You have ${if (model.hasAllAccess) "∞ (All Access)" else "${model.picksRemaining} picks"}",
                        fontWeight = FontWeight.Bold)
                    val remaining = model.catalog.products.filter { it.productId !in model.ownedProductIds }
                    if (remaining.isEmpty()) Text("Everything owned. 🎉")
                    remaining.forEach { def ->
                        Button(onClick = { scope.launch {
                            when (val outcome = store.purchase(def)) {
                                is PurchaseOutcome.Success -> {
                                    model.restoreOwned(store.ownedProductIds())
                                    toast = "Purchased ${def.name} — ${if (model.hasAllAccess) "∞ picks" else "${model.picksRemaining} picks"}"
                                    refresh++
                                }
                                is PurchaseOutcome.Cancelled -> toast = "Purchase cancelled"
                                is PurchaseOutcome.Failed -> toast = "Purchase failed: ${outcome.message}"
                            }
                        } }, modifier = Modifier.fillMaxWidth()) {
                            Text("${def.name} — ${def.picks?.let { "any $it games" } ?: "everything"} · $${"%.2f".format(def.priceUSD)}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { scope.launch {
                model.restoreOwned(store.restore()); toast = "Purchases restored"; refresh++
            } }) { Text("Restore purchases") } },
            dismissButton = { TextButton(onClick = { showStore = false }) { Text("Done") } },
        )
    }
}

@Composable
private fun LoadingScreen() {
    var progress by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (progress < 1f) {
            progress = ((System.currentTimeMillis() - start) / 2200f).coerceAtMost(1f)
            delay(30)
        }
    }
    Box(Modifier.fillMaxSize().background(Bg)) {
        Image(painterResource(R.drawable.launch), null,
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("WIRED DUDE", color = Pink, fontSize = 40.sp, fontWeight = FontWeight.Black)
            Text("A R C A D E", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("INSERT COIN", color = Color.Yellow, fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold)
            Box(Modifier.width(240.dp).height(20.dp)
                .clip(RoundedCornerShape(6.dp)).background(Color.Transparent)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress)
                    .background(Brush.horizontalGradient(listOf(Pink, Cyan))))
            }
            Text("LOADING…", color = Color.White.copy(alpha = 0.7f),
                fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CabinetCarousel(games: List<Game>, model: LibraryModel, updatesDir: File, onPlay: (Game) -> Unit) {
    if (games.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No playable games yet", color = Color.White)
        }
        return
    }
    var index by remember { mutableStateOf(0) }
    val game = games[index.coerceIn(0, games.lastIndex)]
    fun step(d: Int) { index = (index + d + games.size) % games.size }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp)
            .pointerInput(games.size) {
                detectHorizontalDragGestures { _, drag ->
                    if (drag < -24) step(1) else if (drag > 24) step(-1)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Rendered cabinet art; live preview overlaid on the CRT region
        // (measured fractions of the 1408x1760 art, same as iOS).
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val w = maxWidth; val h = w * 1760f / 1408f
            Box(Modifier.width(w).height(h).align(Alignment.TopCenter)) {
                Image(painterResource(R.drawable.cabinet), null,
                    Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                val crtW = w * 0.49f; val crtH = h * 0.245f
                Box(
                    Modifier.width(crtW).height(crtH)
                        .offset(x = w * 0.255f, y = h * 0.245f)
                        .clip(RoundedCornerShape(8.dp)).background(Color.Black)
                ) {
                    // Render at desktop size, scale down into the CRT.
                    Box(Modifier.requiredSize(800.dp, (800f * crtH.value / crtW.value).dp)
                        .graphicsLayer {
                            val s = crtW.value / 800f
                            scaleX = s; scaleY = s
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        }) {
                        key(game.slug + "-preview") { GameScreen(game = game, model = model, updatesDir = updatesDir) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { step(-1) }) { Text("‹", color = Cyan, fontSize = 36.sp) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(game.title, color = Color.White, fontSize = 22.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.height(58.dp))
                Text(game.network.badge, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            }
            TextButton(onClick = { step(1) }) { Text("›", color = Cyan, fontSize = 36.sp) }
        }
        Button(
            onClick = { onPlay(game) },
            modifier = Modifier.width(240.dp).height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pink),
            shape = CircleShape,
        ) { Text("▶  PLAY", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White) }
        Text("${index + 1} / ${games.size}", color = Color.White.copy(alpha = 0.5f),
            fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun CatalogGrid(model: LibraryModel, refresh: Int, onTap: (Game) -> Unit) {
    val games = model.catalog.freeGames + model.catalog.catalogGames
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(games, key = { it.slug }) { game ->
            val playable = model.canPlay(game)
            Column(
                Modifier.clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .clickable { onTap(game) }.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(
                            listOf(Pink, Cyan, Orange).let {
                                val i = kotlin.math.abs(game.slug.hashCode()) % it.size
                                listOf(it[i], it[(i + 1) % it.size])
                            })),
                ) {
                    Text("🕹️", fontSize = 34.sp, modifier = Modifier.align(Alignment.Center))
                    Text(if (playable) "PLAY" else "PICK", color = Color.White,
                        fontSize = 11.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                            .background(Pink, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp))
                }
                Text(game.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(game.network.badge, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
            }
        }
    }
}
