package com.wireddude.arcade.data

import android.content.Context

/** Where picked slugs live. iOS uses UserDefaults + iCloud KV; Android uses
 *  SharedPreferences now, DataStore/Play Games snapshots can replace it behind
 *  this interface without touching the model. */
interface PicksStore {
    fun load(): Set<String>
    fun save(picked: Set<String>)
}

class SharedPrefsPicksStore(context: Context) : PicksStore {
    private val prefs = context.getSharedPreferences("picks", Context.MODE_PRIVATE)
    override fun load(): Set<String> = prefs.getStringSet(KEY, emptySet())?.toSet() ?: emptySet()
    override fun save(picked: Set<String>) { prefs.edit().putStringSet(KEY, picked).apply() }
    private companion object { const val KEY = "pickedGameSlugs" }
}

class InMemoryPicksStore(initial: Set<String> = emptySet()) : PicksStore {
    private var stored = initial
    override fun load(): Set<String> = stored
    override fun save(picked: Set<String>) { stored = picked }
}
