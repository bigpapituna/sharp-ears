package com.bigpapituna.sharpears.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.edit
import com.bigpapituna.sharpears.engine.cooking.CookTalk
import com.bigpapituna.sharpears.engine.cooking.Cookbook
import com.bigpapituna.sharpears.engine.cooking.KitchenStorage
import com.bigpapituna.sharpears.engine.cooking.Shopping
import java.io.File

/**
 * 2.21 kitchen: one profile's Cookbook, week plan and chosen servings (engine/cooking/Cookbook.kt), in its own preference file
 * ("kitchen" for the owner, "kitchen.<id>" for everyone else; in [ProgressFiles.NAMES], so backup, import and deleting the
 * profile cover it). The plates' photos are files in filesDir/cookbook ([photos]), named after the profile.
 */
class KitchenStore(context: Context, val profileId: String) {
    private val p = context.getSharedPreferences(ProgressFiles.fileFor(FILE, profileId), Context.MODE_PRIVATE)
    /** Bumps on every write, so the Cookbook and Tonight's plan line recompose. */
    val version = mutableIntStateOf(0)
    private val storage = object : KitchenStorage {
        override fun get(key: String): String? = p.getString(key, null)
        override fun put(key: String, value: String?) { p.edit { if (value == null) remove(key) else putString(key, value) }; version.intValue++ }
    }
    val book = Cookbook(storage)
    /** cook-find: the shopping list and the staples the pantry remembers (engine/cooking/Shopping.kt), in this same file. */
    val shop = Shopping(storage)
    /** 2.22: how much the coach says while this profile cooks. */
    var talk: CookTalk
        get() = CookTalk.of(p.getString("talk", null))
        set(v) { p.edit { putString("talk", v.name.lowercase()) }; version.intValue++ }
    /**
     * cook-two: Cooking together (the recipe page's switch): the steps alternate between you and your date. Off by default.
     * A string like the rest of the file, so backup and import carry it as they carry "talk".
     */
    var together: Boolean
        get() = p.getString("together", null) == "on"
        set(v) { p.edit { if (v) putString("together", "on") else remove("together") }; version.intValue++ }
    /** cook-motion: the pantry's chips last picked on Tonight ("What have you got?"), so the shelf opens as it was left. */
    var pantry: Set<String>
        get() = p.getString("pantry", null)?.split('|')?.filter { it.isNotBlank() }?.toSet().orEmpty()
        set(v) { p.edit { if (v.isEmpty()) remove("pantry") else putString("pantry", v.sorted().joinToString("|")) }; version.intValue++ }
    /** cook-find: Tonight's filters (DishFilter.encode), kept per profile: a cook who leaves out nuts leaves them out next time too. */
    var filter: com.bigpapituna.sharpears.engine.cooking.DishFilter
        get() = com.bigpapituna.sharpears.engine.cooking.DishFilter.decode(p.getString("find", null))
        set(v) { p.edit { if (v.isEmpty) remove("find") else putString("find", v.encode()) } }
    /**
     * cook-find: downloads on mobile data (DataUse): never asked, Wi-Fi only (the answer when the question is dismissed) or
     * mobile data too. Shown and changed under the recipe page's download row.
     */
    var dataUse: com.bigpapituna.sharpears.engine.cooking.DataUse
        get() = com.bigpapituna.sharpears.engine.cooking.DataUse.of(p.getString("data_use", null))
        set(v) { p.edit { if (v == com.bigpapituna.sharpears.engine.cooking.DataUse.UNASKED) remove("data_use") else putString("data_use", v.name) }; version.intValue++ }
    /** cook-motion: "What should I eat?"'s answers the last time it reached its dishes (Picker.encode), for "Same as last time". */
    var lastPick: String?
        get() = p.getString("pick", null)
        set(v) { p.edit { if (v.isNullOrEmpty()) remove("pick") else putString("pick", v) } }
    /**
     * walk-238: Tonight's one-tap pick as shown today (TonightPick.hold, "<epoch day>:<id>"), so a feed that loads later, a tab
     * switch or a restart does not swap it; only "Something else" (or a filter that leaves it out) moves it. No version bump.
     */
    var tonightPick: String?
        get() = p.getString("tonight_pick", null)
        set(v) { p.edit { if (v.isNullOrEmpty()) remove("tonight_pick") else putString("tonight_pick", v) } }
    /** cook-audit: a cook session has asked this profile for the microphone once (after that only the "Mic off" chip asks). */
    var micAsked: Boolean
        get() = p.getString("mic_asked", null) == "yes"
        set(v) { p.edit { if (v) putString("mic_asked", "yes") else remove("mic_asked") } }
    /** cook-audit: the first timer this profile started asked for notifications (Android 13 on), once. */
    var notifyAsked: Boolean
        get() = p.getString("notify_asked", null) == "yes"
        set(v) { p.edit { if (v) putString("notify_asked", "yes") else remove("notify_asked") } }
    /** Where the plates' photos are kept (the camera writes there through the FileProvider, res/xml/file_paths.xml). */
    val photos: File = File(context.filesDir, "cookbook").apply { mkdirs() }

    /** A new file for a plate's photo: "<profile>-<time>.jpg". */
    fun newPhoto(): File = File(photos, "$profileId-${System.currentTimeMillis()}.jpg")

    companion object { const val FILE = "kitchen" }
}
