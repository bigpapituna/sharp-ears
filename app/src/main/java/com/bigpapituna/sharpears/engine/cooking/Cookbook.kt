package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import java.time.LocalDate
import java.time.temporal.IsoFields

/**
 * 2.21: a dish cooked and saved from the finish screen: [photo] is the plate's file name in filesDir/cookbook, or null.
 * cook-two: [together], cooked with Cooking together on (the Cookbook marks it); an entry saved before reads false.
 */
data class CookbookEntry(val at: Long, val recipeId: String, val title: String, val category: String, val day: LocalDate,
                         val rating: Int, val notes: String, val photo: String?, val together: Boolean = false)

/**
 * cook-notes: a cook that reached its finish screen (saved to the Cookbook or not), [at] the finish's own time (its id), with
 * what the dish was ([category], "skill" for a skill; Tonight's [shelves]) and, once its plate is saved, its [rating].
 */
data class Cooked(val at: Long, val recipeId: String, val day: LocalDate, val category: String, val shelves: List<String> = emptyList(),
                  val rating: Int = 0,
                  /** cook-two: cooked with Cooking together on; a cook logged before reads false. */
                  val together: Boolean = false)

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

    /**
     * cook-notes: every cook that reached its finish, newest first, [COOKS_MAX] at most. Before the first is logged, the
     * Cookbook's plates stand in (a profile that cooked before this log existed is not on its first cook).
     * `// ponytail: the plates have no shelves, so a date-night dish cooked before the log does not count as one.`
     */
    fun cooks(): List<Cooked> = store.get(COOKS)?.let { runCatching { decodeCooks(it) }.getOrDefault(emptyList()) }
        ?: entries().map { Cooked(it.at, it.recipeId, it.day, it.category, rating = it.rating, together = it.together) }

    /** [c] logged at the top; false when a cook with its time is logged already (the finish shown again after a recreate). */
    fun cooked(c: Cooked): Boolean {
        val all = cooks()
        if (all.any { it.at == c.at }) return false
        store.put(COOKS, encodeCooks((listOf(c) + all).take(COOKS_MAX)))
        return true
    }

    /** The plate of the cook finished at [at] was saved with [rating] stars. */
    fun rate(at: Long, rating: Int) {
        val all = cooks()
        if (all.any { it.at == at }) store.put(COOKS, encodeCooks(all.map { if (it.at == at) it.copy(rating = rating.coerceIn(0, 5)) else it }))
    }

    /** A string the build's extra keeps with this profile's kitchen (extras/Extras.kt), under its own [key]; null removes it. */
    fun extra(key: String): String? = store.get(EXTRA + key)
    fun setExtra(key: String, value: String?) = store.put(EXTRA + key, value)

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
        private const val COOKS = "cooks"
        private const val EXTRA = "extra:"
        const val COOKS_MAX = 500

        fun encodeCooks(cooks: List<Cooked>): String = MiniJson.write(cooks.map { c ->
            mapOf("at" to c.at, "recipe" to c.recipeId, "day" to c.day.toString(), "category" to c.category, "shelves" to c.shelves, "rating" to c.rating) +
                (if (c.together) mapOf("together" to true) else emptyMap())
        })

        fun decodeCooks(text: String): List<Cooked> = (MiniJson.read(text) as List<*>).mapNotNull { v ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            runCatching {
                Cooked((m["at"] as Number).toLong(), m["recipe"] as String, LocalDate.parse(m["day"] as String), m["category"] as? String ?: "dinner",
                    (m["shelves"] as? List<*>).orEmpty().filterIsInstance<String>(), ((m["rating"] as? Number)?.toInt() ?: 0).coerceIn(0, 5),
                    m["together"] == true)
            }.getOrNull()
        }

        /** The ISO week of [day], "2026-W45": a plan holds for the week it was made in. */
        fun week(day: LocalDate): String = "%d-W%02d".format(day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

        fun encode(entries: List<CookbookEntry>): String = MiniJson.write(entries.map { e ->
            mapOf("at" to e.at, "recipe" to e.recipeId, "title" to e.title, "category" to e.category, "day" to e.day.toString(),
                "rating" to e.rating, "notes" to e.notes, "photo" to e.photo) +
                // cook-two: written only when true, so an entry cooked alone is stored as it always was.
                (if (e.together) mapOf("together" to true) else emptyMap())
        })

        fun decode(text: String?): List<CookbookEntry> = if (text.isNullOrBlank()) emptyList() else (MiniJson.read(text) as List<*>).mapNotNull { v ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            runCatching {
                CookbookEntry((m["at"] as Number).toLong(), m["recipe"] as String, m["title"] as String, m["category"] as? String ?: "dinner",
                    LocalDate.parse(m["day"] as String), ((m["rating"] as? Number)?.toInt() ?: 0).coerceIn(0, 5), m["notes"] as? String ?: "",
                    m["photo"] as? String, m["together"] == true)
            }.getOrNull()
        }
    }
}
