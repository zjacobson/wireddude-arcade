package com.wireddude.arcade.data

import android.content.Context
import com.wireddude.arcade.Catalog
import kotlinx.serialization.json.Json

/** Loads the SAME Catalog.json the iOS app ships. One file, two platforms. */
object CatalogLoader {
    private val json = Json { ignoreUnknownKeys = true }
    fun fromAssets(context: Context): Catalog =
        json.decodeFromString(context.assets.open("Catalog.json").bufferedReader().readText())
    fun parse(text: String): Catalog = json.decodeFromString(text)
}
