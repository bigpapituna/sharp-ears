package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.praise.PaceBag
import java.time.DayOfWeek
import java.time.LocalDateTime

/*
 * cook-variety (Roy: "I don't want it to be repetitive each time they start a recipe; I want something different every
 * time"): what the coach opens a recipe with, on its page (a dinner's, shown: DINNER_START's place) and as its first step opens
 * (Chatty, said: CHAT_START's place). The generic bag still plays, but often a line that fits the moment comes instead: the
 * dish's own (assets/cooking/openers/openers.json), first time or a repeat (Cookbook.cooks, every cook that reached its finish),
 * a late start, the weekend, a quick recipe or a slow one. Each kind is its own shuffle bag (PaceBag.OPEN_*, the recipe's
 * "open.recipe.<id>"), so every line of a kind comes before any repeats, per profile.
 *
 * The per-recipe lines are an app asset keyed by recipe id, the library's ids too, never a field of recipe.json or talk.json:
 * installed older versions read both strictly (Recipes.parse, Talks.parse fail on an unknown field), so a new field there
 * would drop the recipe or its talk on their phones. A library recipe staged after this build has none until the asset lists
 * it (the generic and moment bags still play).
 */

/** A kind of opener, with its weight when it applies (the priority: a first time most often, then the dish's own...). */
enum class Opener(val bag: PaceBag?, val weight: Int) {
    FIRST(PaceBag.OPEN_FIRST, 5),
    RECIPE(null, 4),
    LATE(PaceBag.OPEN_LATE, 3),
    REPEAT(PaceBag.OPEN_REPEAT, 2),
    WEEKEND(PaceBag.OPEN_WEEKEND, 2),
    QUICK(PaceBag.OPEN_QUICK, 2),
    SLOW(PaceBag.OPEN_SLOW, 2),
    /** The moment's own generic bag (DINNER_START on the page, CHAT_START at the first step): always in the draw. */
    GENERIC(null, 4),
}

object CookOpeners {
    /** A quick recipe: this many minutes in all, or fewer. */
    const val QUICK_MAX = 25
    /** A slow recipe: this many minutes in all, or more. */
    const val SLOW_MIN = 75
    /** Late: from this hour of the evening... */
    const val LATE_FROM = 21
    /** ...until this hour of the morning (not included). */
    const val LATE_UNTIL = 4
    /** The page's opener kind is not drawn again at the first step if the page showed it this recently (no echo). */
    const val ECHO_MS = 30 * 60_000L

    const val FILE = "openers/openers.json"

    /** The shuffle bag of [recipeId]'s own lines (kept per profile with the other bags). */
    fun bag(recipeId: String) = "open.recipe.$recipeId"

    /**
     * The kinds that apply to [r] now: GENERIC always; the dish's own when it has some ([own]); FIRST or REPEAT (whether this
     * profile has [cooked] it before); LATE; WEEKEND; QUICK or SLOW by its minutes. [avoid] (the kind the page just showed,
     * [Echo]) is left out unless it is GENERIC.
     */
    fun kinds(r: Recipe, cooked: Boolean, at: LocalDateTime, own: Boolean, avoid: Opener? = null): List<Opener> = buildList {
        if (own) add(Opener.RECIPE)
        add(if (cooked) Opener.REPEAT else Opener.FIRST)
        if (at.hour >= LATE_FROM || at.hour < LATE_UNTIL) add(Opener.LATE)
        if (at.dayOfWeek == DayOfWeek.SATURDAY || at.dayOfWeek == DayOfWeek.SUNDAY) add(Opener.WEEKEND)
        if (r.minutes in 1..QUICK_MAX) add(Opener.QUICK) else if (r.minutes >= SLOW_MIN) add(Opener.SLOW)
        add(Opener.GENERIC)
    }.filter { it != avoid || it == Opener.GENERIC }.sortedBy { it.ordinal }

    /** One of [kinds], each as often as its weight (GENERIC's share is at least a fifth of the draw: 4 of 20 at most). */
    fun pick(kinds: List<Opener>, random: java.util.Random): Opener {
        require(kinds.isNotEmpty())
        var n = random.nextInt(kinds.sumOf { it.weight })
        return kinds.first { n -= it.weight; n < 0 }
    }

    /** [recipeId]'s own openers ([lines], the asset), none when it has none or the file cannot be read. */
    fun of(recipeId: String): List<String> = lines()[recipeId].orEmpty()

    @Volatile private var cache: Map<String, List<String>>? = null

    /** Every recipe's openers, read once from the asset; a missing or bad file is logged through [log] and reads as none (not kept, asked again). */
    fun lines(log: (String) -> Unit = {}): Map<String, List<String>> = cache ?: runCatching {
        // Unbound only in a JVM test (MainActivity binds the app's assets at launch): the tests run in app/, beside the files.
        val read = Recipes.read ?: { name -> java.io.File("src/main/assets/cooking/$name").readText() }
        parse(read(FILE))
    }.onFailure { log("openers: not read (${it.message}), the bags only") }.getOrNull()?.also { cache = it }.orEmpty()

    /**
     * The asset: {"openers": {"<recipe id>": ["<line>", ...]}}. Strict like the recipes (an unknown key, an empty list or line,
     * a value of the wrong type is an error naming "cooking/openers/openers.json: <field>").
     */
    fun parse(json: String): Map<String, List<String>> {
        fun fail(field: String, why: String): Nothing = throw IllegalArgumentException("cooking/$FILE: $field: $why")
        val root = runCatching { MiniJson.read(json) }.getOrElse { fail("(file)", "not JSON (${it.message})") } as? Map<*, *>
            ?: fail("(file)", "expected an object")
        (root.keys - "openers").firstOrNull()?.let { fail("$it", "unknown field (fields: openers)") }
        val all = root["openers"] as? Map<*, *> ?: fail("openers", "expected an object")
        return all.entries.associate { (k, v) ->
            val id = k as String
            val list = v as? List<*> ?: fail("openers.$id", "expected a list")
            if (list.isEmpty()) fail("openers.$id", "empty")
            id to list.mapIndexed { i, l -> (l as? String)?.trim()?.ifEmpty { null } ?: fail("openers.$id[$i]", "expected text") }
        }
    }

    /**
     * The recipe page's opener, remembered so the first step's does not echo it: shown on the page, then Start cooking, would
     * otherwise be two lines of one kind within a minute ("First time with this one" twice).
     * `// ponytail: one in memory, not saved: after a process death the first step may share the page's kind; harmless.`
     */
    class Echo {
        private var last: Triple<String, Opener, Long>? = null
        @Synchronized fun shown(recipeId: String, kind: Opener, atMs: Long) { last = Triple(recipeId, kind, atMs) }
        @Synchronized fun avoid(recipeId: String, atMs: Long): Opener? =
            last?.takeIf { it.first == recipeId && atMs - it.third in 0..ECHO_MS }?.second
    }

    /** The app's one echo (the page and the session). */
    val echo = Echo()
}
