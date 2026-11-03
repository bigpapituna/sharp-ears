package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import java.time.LocalDate
import java.time.temporal.IsoFields

/** 2.21: a dish cooked and saved from the finish screen: [photo] is the plate's file name in filesDir/cookbook, or null. */
data class CookbookEntry(val at: Long, val recipeId: String, val title: String, val category: String, val day: LocalDate,
                         val rating: Int, val notes: String, val photo: String?)

/** Where the kitchen keeps its strings: the profile's own preference file in the app (data/KitchenStore.kt), a map in a test. */
interface KitchenStorage {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

/**
 * 2.21: the kitchen's memory for one profile (CookbookTest): the Cookbook (newest first), the week's plan ("Plan my week",
 * up to [PLAN_MAX] dinners, kept for its ISO week) and the servings last chosen per recipe. A bad stored value reads as none.
 */
class Cookbook(private val store: KitchenStorage) {
    fun entries(): List<CookbookEntry> = runCatching { decode(store.get(BOOK)) }.getOrDefault(emptyList())

    /** [e] saved at the top. */
    fun add(e: CookbookEntry) = store.put(BOOK, encode(listOf(e) + entries().filter { it.at != e.at }))

    /** The dinners planned for [week] ([week] of a date); none when the plan kept is another week's. */
    fun plan(week: String): List<String> = store.get(PLAN)?.split('|')?.takeIf { it.size == 2 && it[0] == week }
        ?.get(1)?.split(',')?.filter { it.isNotEmpty() }.orEmpty()

    fun savePlan(week: String, ids: List<String>) = store.put(PLAN, if (ids.isEmpty()) null else "$week|${ids.take(PLAN_MAX).joinToString(",")}")

    /** The servings chosen on [recipeId]'s page last time, or null. */
    fun servings(recipeId: String): Int? = store.get(SERVES + recipeId)?.toIntOrNull()?.takeIf { it in 1..SERVES_MAX }
    fun saveServings(recipeId: String, n: Int) = store.put(SERVES + recipeId, n.coerceIn(1, SERVES_MAX).toString())

    companion object {
        const val PLAN_MAX = 5
        const val SERVES_MAX = 12
        private const val BOOK = "cookbook"
        private const val PLAN = "plan"
        private const val SERVES = "serves:"

        /** The ISO week of [day], "2026-W45": a plan holds for the week it was made in. */
        fun week(day: LocalDate): String = "%d-W%02d".format(day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

        fun encode(entries: List<CookbookEntry>): String = MiniJson.write(entries.map { e ->
            mapOf("at" to e.at, "recipe" to e.recipeId, "title" to e.title, "category" to e.category, "day" to e.day.toString(),
                "rating" to e.rating, "notes" to e.notes, "photo" to e.photo)
        })

        fun decode(text: String?): List<CookbookEntry> = if (text.isNullOrBlank()) emptyList() else (MiniJson.read(text) as List<*>).mapNotNull { v ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            runCatching {
                CookbookEntry((m["at"] as Number).toLong(), m["recipe"] as String, m["title"] as String, m["category"] as? String ?: "dinner",
                    LocalDate.parse(m["day"] as String), ((m["rating"] as? Number)?.toInt() ?: 0).coerceIn(0, 5), m["notes"] as? String ?: "",
                    m["photo"] as? String)
            }.getOrNull()
        }
    }
}
