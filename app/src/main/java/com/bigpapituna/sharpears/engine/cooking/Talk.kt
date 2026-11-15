package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.praise.PraiseStore
import java.util.concurrent.ConcurrentHashMap

/*
 * cook-talk (Roy: Liam should stop repeating the same words): a recipe's talk file holds more of what a step's chat and ask
 * say, so a CHATTY cook hears a different tip each time. It is a file of its own, never a field of the recipe: installed older
 * versions read a library recipe.json strictly (Recipes.parse fails on an unknown field), and they never ask for talk.json.
 *
 *     assets/cooking/talk/<id>.json          a bundled recipe's (Recipes.read, "talk/<id>.json")
 *     recipes/<id>/talk.json                 a library recipe's on the media host, named by the manifest entry's "talk"
 *                                            (scripts/stage_library.py; TrendingCache.talk keeps it in the mirror)
 *
 * The shape: {"steps": {"<step index>": {"chat": ["<tip>", ...], "ask": ["<yes / not yet question>", ...]}}}, both lists
 * optional. Read strictly like a recipe (an unknown key, a step index the recipe lacks or an empty line is an error naming the
 * file and the field), but a talk file that is missing or bad never breaks its recipe: [Talks.of] logs it and the steps say
 * their own chat and ask as before.
 */

/** One step's extra lines from a talk file: more tips ([chat]) and more readiness questions ([ask]). */
data class StepTalk(val chat: List<String> = emptyList(), val ask: List<String> = emptyList())

/** A recipe's talk file, by step index; [NONE] for a recipe without one (or with a bad one). */
data class RecipeTalk(val steps: Map<Int, StepTalk> = emptyMap()) {
    /** Step [i]'s tips in turn order: its own chat first, then the talk file's; blanks and repeats left out. */
    fun tips(r: Recipe, i: Int): List<String> = (listOf(r.steps[i].chat) + steps[i]?.chat.orEmpty()).filter(String::isNotBlank).distinct()

    /** Step [i]'s questions in turn order: its own ask first, then the talk file's; empty means the CHAT_ASK bag asks. */
    fun asks(r: Recipe, i: Int): List<String> = (listOf(r.steps[i].ask) + steps[i]?.ask.orEmpty()).filter(String::isNotBlank).distinct()

    companion object {
        val NONE = RecipeTalk()
    }
}

object Talks {
    /** A bundled recipe's talk file, as [Recipes.read] names it ("talk/<id>.json" under assets/cooking). */
    fun bundledFile(id: String) = "talk/$id.json"

    /** A remote recipe's talk read so far (ui/cooking/Media.kt puts each one here as its recipe arrives), by recipe id. */
    val remote = ConcurrentHashMap<String, RecipeTalk>()
    /** Reads a remote recipe's talk kept on disk from an earlier start (MediaHost binds the mirror), for a lesson restored first. */
    @Volatile var remoteRead: ((Recipe) -> RecipeTalk?)? = null

    private val TOP = setOf("steps")
    private val STEP = setOf("chat", "ask")

    /**
     * [r]'s talk: a bundled recipe's from assets/cooking/talk, a remote one's from the feed or the mirror. Never throws: a file
     * that is missing gives [RecipeTalk.NONE], one that does not parse is logged through [log] and gives [RecipeTalk.NONE] too.
     * A bundled file is read each time (a few kilobytes, once per session; nothing kept, so nothing stale).
     */
    fun of(r: Recipe, log: (String) -> Unit = {}): RecipeTalk = runCatching {
        if (r.id in Recipes.BUNDLED) readBundled(r, log)
        else remote[r.id] ?: remoteRead?.invoke(r)?.also { remote[r.id] = it } ?: RecipeTalk.NONE
    }.getOrElse { log("talk: ${r.id} not read (${it.message}), its own lines only"); RecipeTalk.NONE }

    private fun readBundled(r: Recipe, log: (String) -> Unit): RecipeTalk {
        val f = bundledFile(r.id)
        // Unbound only in a JVM test (MainActivity binds the app's assets at launch): the tests run in app/, beside the files.
        val read = Recipes.read ?: { name -> java.io.File("src/main/assets/cooking/$name").readText() }
        val text = try { read(f) } catch (e: java.io.FileNotFoundException) { log("talk: ${r.id} has no talk file, its own lines only"); return RecipeTalk.NONE }
        return runCatching { parse(f, text, r) }.getOrElse { log("talk: ${it.message}; ${r.id} says its own lines only"); RecipeTalk.NONE }
    }

    /**
     * Reads one talk file ([file] names it in the messages, "talk/eggs.json" or "recipes/eggs/talk.json") against its recipe [r].
     * Strict: an unknown key, a step index [r] does not have, a list that is not one, an empty line are errors naming
     * "cooking/<file>: <field>".
     */
    fun parse(file: String, json: String, r: Recipe): RecipeTalk {
        fun fail(field: String, why: String): Nothing = throw IllegalArgumentException("cooking/$file: $field: $why")
        val root = runCatching { MiniJson.read(json) }.getOrElse { fail("(file)", "not JSON (${it.message})") } as? Map<*, *>
            ?: fail("(file)", "expected an object")
        (root.keys - TOP).firstOrNull()?.let { fail("$it", "unknown field (fields: ${TOP.joinToString()})") }
        val steps = (root["steps"] ?: fail("steps", "missing")) as? Map<*, *> ?: fail("steps", "expected an object")
        return RecipeTalk(steps.entries.associate { (k, v) ->
            val i = (k as String).toIntOrNull()?.takeIf { it in r.steps.indices } ?: fail("steps.$k", "not a step of ${r.id} (0 to ${r.steps.lastIndex})")
            val m = v as? Map<*, *> ?: fail("steps.$k", "expected an object")
            (m.keys - STEP).firstOrNull()?.let { fail("steps.$k.$it", "unknown field (fields: ${STEP.joinToString()})") }
            fun lines(f: String): List<String> = (m[f] ?: emptyList<Any>()).let { it as? List<*> ?: fail("steps.$k.$f", "expected a list") }
                .mapIndexed { n, l -> (l as? String)?.trim()?.ifEmpty { null } ?: fail("steps.$k.$f[$n]", "expected text") }
            i to StepTalk(lines("chat"), lines("ask"))
        })
    }
}

/**
 * Whose turn it is among a step's tips and questions ([RecipeTalk.tips], [RecipeTalk.asks]): each time the step opens it says
 * the next one, and the place is kept per profile in [store] (Prefs.praiseStore, beside the praise bags; one "talk.<recipe id>"
 * value per recipe, "<step>c=<n>,<step>a=<n>"), so the next cook of the dish starts where the last left off. [heard] is what
 * this cook session has said already: a tip heard is passed over (back on a step, a different one), and once every tip of the
 * step has been heard there is none. A question is passed over the same way, but there is always one when the step has any
 * (yes / not yet needs a question). Android-free; a test gives no store and the places are kept in memory.
 */
class TalkTurns(private val store: PraiseStore? = null) {
    private val memory = HashMap<String, String>()

    /** The tip step [i] of [r] says now, or null (none written, or every one heard this session). */
    fun tip(r: Recipe, i: Int, talk: RecipeTalk, heard: Collection<String>): String? = turn(r.id, "${i}c", talk.tips(r, i), heard, always = false)

    /** The question step [i] of [r] asks now, or null when it has none of its own (the CHAT_ASK bag asks then). */
    fun ask(r: Recipe, i: Int, talk: RecipeTalk, heard: Collection<String>): String? = turn(r.id, "${i}a", talk.asks(r, i), heard, always = true)

    @Synchronized private fun turn(id: String, slot: String, lines: List<String>, heard: Collection<String>, always: Boolean): String? {
        if (lines.isEmpty()) return null
        val key = "talk.$id"
        val places = (store?.read(key) ?: memory[key]).orEmpty().split(',').mapNotNull { p ->
            p.split('=').takeIf { it.size == 2 }?.let { (s, n) -> n.toIntOrNull()?.let { s to it } }
        }.toMap(LinkedHashMap())
        val from = places[slot] ?: 0
        val k = lines.indices.firstOrNull { lines[(from + it) % lines.size] !in heard } ?: if (always) 0 else return null
        val at = (from + k) % lines.size
        // The place is kept unwrapped (at most the list's size): a tip added later by a talk file comes up next, not the first again.
        places[slot] = at + 1
        val value = places.entries.joinToString(",") { "${it.key}=${it.value}" }
        store?.write(key, value) ?: memory.put(key, value)
        return lines[at]
    }
}
