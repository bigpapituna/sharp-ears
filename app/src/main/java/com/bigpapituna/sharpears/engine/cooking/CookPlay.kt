package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.praise.PraiseStore

/*
 * cook-play (Roy: make the cook-along more interactive and fun): what the session does besides the steps, Android-free.
 *
 *  1. While we wait: in the dead time of a long timer the coach offers one wait moment from a bag (a quiz, a tease or a dare),
 *     answered by voice or by two buttons on a small card under the step ([CookPlay.waitDue] says when).
 *  2. Taste and rescue: "Help" opens "What's wrong?" with common problems and their fixes; a step that asks you to taste gets a
 *     small card, "Taste it. What does it need?" ([CookPlay.asksToTaste]).
 *  3. Voice: "yes chef" counts as Next and every other time earns a praise line; "what's next" says the following step's text
 *     without moving on; "help" opens the rescue sheet (CookCommand).
 *
 * The words live in assets/cooking/play/play.json (the plain text, shown and said by the normal voice), read strictly by
 * [CookPlay.parse]; the coach's tagged takes of the same lines are rows in src/afterdark/coach/coach_play.json, behind the
 * afterdark wall, recorded by Liam on the cooking road (CookLines.play, CookingVoiceTest.exportTheLines, scripts/cooking_gap.py).
 * docs/cook-play-content.md tells the content writer what to write.
 *
 *     {"wait": [ {"id", "kind": "quiz",  "say", "answers": [a, b], "answer": 0 | 1, "right", "wrong"},
 *                {"id", "kind": "tease", "say", "answers": [a, b], "react": [after a, after b]},
 *                {"id", "kind": "dare",  "say", "done"} ],
 *      "rescue": [ {"id", "problem", "fix": [line, line]} ],
 *      "taste": {"salt": [lines], "sharp": [lines], "heat": [lines], "nothing": [lines]},
 *      "yesChef": [lines]}
 *
 * heat-dial (docs/heat-content.md): the lines drawn from a bag carry an optional heat, 1 sweet, 2 (when absent) or 3 spicy,
 * which the build's extra draws by (Extras.dial; without it every line is drawn as before). A wait moment takes "heat"
 * beside its id; a line of "yesChef", of a tease's "react" and of "bags" is a string or {"say": line, "heat": 1 | 2 | 3}; a
 * tease's reaction to an answer may be a list of such lines (one is drawn); "bags" (optional) adds lines to the session's
 * pace and kitchen bags, {"<PaceBag key>": [lines]}. The rescue fixes and the taste lines are fixed lines, said in turn: no heat.
 *
 * cook-two (docs/cook-two-content.md; CookTwo.kt): "two" (optional) holds the lines of Cooking together, every one drawn from a
 * bag and every one carrying its heat: {"toYou": [lines], "toDate": [lines], "wait": [wait moments, each with "heat"],
 * "start": [lines], "finish": [lines]}, a line being {"say": line, "heat": 1 | 2 | 3}. The second cook is "your date": no line
 * for two says he, she or any other word that gives them a gender.
 */

/** A wait moment's kind: a cooking question with a right answer, a playful question, a small thing to do. */
enum class WaitKind { QUIZ, TEASE, DARE }

/**
 * One wait moment: [say] is the question (or the dare), [answers] the two buttons' labels (a dare's are Done and Skip), [react]
 * what is said after each answer (a quiz: the right or the wrong reaction; a dare's Skip: nothing, the card just leaves), [right]
 * a quiz's right answer (else -1).
 */
data class WaitMoment(val id: String, val kind: WaitKind, val say: String, val answers: List<String>, val react: List<String>, val right: Int = -1,
                      /** heat-dial: every reaction to each answer (a tease's may have several, one drawn); [react] holds the first. */
                      val reacts: List<List<String>> = react.map { listOf(it) })

/** One problem of the rescue sheet: its label ([problem], shown) and its fixes, said in turn. */
data class Rescue(val id: String, val problem: String, val fixes: List<String>)

/** The taste card's four answers, in the card's order; [key] is the field in play.json. */
enum class Taste(val label: String, val key: String) { SALT("Salt", "salt"), SHARP("Sharp", "sharp"), HEAT("Heat", "heat"), NOTHING("Nothing", "nothing") }

/**
 * cook-two: the lines of Cooking together (play.json "two"): the handoffs as the turn changes ([toYou], [toDate]), the wait
 * moments for the pair ([waits]: a question for the two of them or a small dare), a line as the session opens ([start]) and one
 * in place of the dinner's finish line ([finish]). Every one is a bag line with its heat (PlayContent.heat).
 */
data class TwoContent(val toYou: List<String> = emptyList(), val toDate: List<String> = emptyList(), val waits: List<WaitMoment> = emptyList(),
                      val start: List<String> = emptyList(), val finish: List<String> = emptyList()) {
    /** Every line said from this section, in file order. */
    fun lines(): List<String> = buildList {
        addAll(toYou); addAll(toDate)
        for (w in waits) { add(w.say); w.reacts.forEach(::addAll) }
        addAll(start); addAll(finish)
    }.filter(String::isNotBlank)
}

/** The play file read. [NONE]: no file, or a bad one (the session then offers none of it). */
data class PlayContent(val waits: List<WaitMoment> = emptyList(), val rescue: List<Rescue> = emptyList(),
                       val taste: Map<Taste, List<String>> = emptyMap(), val yesChef: List<String> = emptyList(),
                       /** heat-dial: the heats the file writes down, by wait moment id and by line; any other is Heat.DEFAULT. */
                       val heat: Map<String, Int> = emptyMap(),
                       /** heat-dial: lines added to the session's pace and kitchen bags, by PaceBag key. */
                       val bags: Map<String, List<String>> = emptyMap(),
                       /** cook-two: the lines for two cooks; none when the file has no "two". */
                       val two: TwoContent = TwoContent()) {
    /** A wait moment by id, of either set (the solo ones or the two's). */
    fun wait(id: String): WaitMoment? = waits.firstOrNull { it.id == id } ?: two.waits.firstOrNull { it.id == id }

    /** Every line the session can say from this file (the labels are only shown), in file order. */
    fun lines(): List<String> = buildList {
        for (w in waits) { add(w.say); w.reacts.forEach(::addAll) }
        for (r in rescue) addAll(r.fixes)
        for (t in Taste.entries) addAll(taste[t].orEmpty())
        addAll(yesChef)
        bags.values.forEach(::addAll)
        addAll(two.lines())
    }.filter(String::isNotBlank).distinct()

    /**
     * heat-dial: the lines drawn from a bag (a wait moment's question and reactions, the yes chef praise, the bags' lines), as
     * against the fixed ones said in turn (a rescue fix, a taste line), which may have a sweet and a spicy take instead.
     */
    fun bagLines(): List<String> = buildList {
        for (w in waits) { add(w.say); w.reacts.forEach(::addAll) }
        addAll(yesChef)
        bags.values.forEach(::addAll)
        addAll(two.lines())
    }.filter(String::isNotBlank).distinct()

    companion object { val NONE = PlayContent() }
}

/** The card under the step: a wait moment's (by [id]) or the taste card's ([CardKind.TASTE]). Saved state (Serializable). */
enum class CardKind { QUIZ, TEASE, DARE, TASTE }

/**
 * A card on screen for step [step], offered at [since] (elapsedRealtime); [picked] the answer given (-1 none yet) and [reply] the
 * line said for it, shown in the card until it leaves.
 */
data class PlayCard(val kind: CardKind, val id: String, val step: Int, val since: Long, val picked: Int = -1, val reply: String = "") : java.io.Serializable

object CookPlay {
    /** The play file, under assets/cooking. */
    const val FILE = "play/play.json"

    /** The taste card's question, shown and said. */
    const val TASTE_ASK = "Taste it. What does it need?"
    /** "What's next" on the last step. */
    const val LAST_STEP = "This is the last step. Nearly there."

    /** A wait moment needs the step's own timer to have this much left. */
    const val WAIT_LEFT_MS = 120_000L
    /** Never in a timer's last 30 seconds: the card leaves then, and none is offered unless every timer outlasts the card by it. */
    const val LAST_MS = 30_000L
    /** An unanswered card leaves this long after the voice last talked. */
    const val CARD_MS = 25_000L
    /** An answered card shows its reply this long after the voice last talked. */
    const val REPLY_MS = 6_000L
    /**
     * 2.32.0 walk fix: a line the coach has not recorded is shown, not said (SpeakingPolicy.silent), so the session shows it on a
     * card this long: a reader's pace (a breath and [READ_MS_PER_WORD] a word), at least [SHOWN_MIN_MS], at most [SHOWN_MAX_MS].
     */
    fun readMs(line: String): Long = (1_500L + READ_MS_PER_WORD * line.split(' ').count { it.isNotBlank() }).coerceIn(SHOWN_MIN_MS, SHOWN_MAX_MS)
    const val READ_MS_PER_WORD = 400L
    const val SHOWN_MIN_MS = 5_000L
    const val SHOWN_MAX_MS = 15_000L
    /** "What's next"'s peek stays this long after the voice last talked (or until closed). */
    const val PEEK_MS = 12_000L
    /** The voice quiet this long before a wait moment is offered (the step's line and tip said, a breath after). */
    const val QUIET_MS = 4_000L
    /** Wait moments a cook. */
    const val PER_COOK = 3

    /** The app's copy, read once ([load]); a JVM test reads src/main/assets beside it. */
    val content: PlayContent by lazy { load() }

    /** Reads [FILE] through [Recipes.read]; never throws: a missing or bad file gives [PlayContent.NONE] and says why in [log]. */
    fun load(log: (String) -> Unit = {}): PlayContent = runCatching {
        val read = Recipes.read ?: { name -> java.io.File("src/main/assets/cooking/$name").readText() }
        parse(read(FILE))
    }.getOrElse { log("play: ${it.message}; no wait moments, rescue or taste card"); PlayContent.NONE }

    private val TOP = setOf("wait", "rescue", "taste", "yesChef", "bags", "two")
    private val TWO = setOf("toYou", "toDate", "wait", "start", "finish")
    /** cook-two: words that would give the second cook (or the cook) a gender; a line for two never has one. */
    private val GENDERED = Regex("\\b(he|she|him|her|his|hers|himself|herself|man|men|woman|women|guy|guys|lady|ladies|husband|wife|boyfriend|girlfriend|bride|groom|sir|madam|mister|missus)\\b", RegexOption.IGNORE_CASE)
    private val ID = Regex("[a-z0-9]+(-[a-z0-9]+)*")

    /**
     * Reads play.json strictly: an unknown field, a missing one, a wrong type, an empty line, a repeated id or a line that
     * breaks the spoken rules ([lineProblem]) is an error naming "cooking/play/play.json: <field>: <why>".
     */
    fun parse(json: String): PlayContent {
        fun fail(field: String, why: String): Nothing = throw IllegalArgumentException("cooking/$FILE: $field: $why")
        val root = runCatching { MiniJson.read(json) }.getOrElse { fail("(file)", "not JSON (${it.message})") } as? Map<*, *> ?: fail("(file)", "expected an object")
        (root.keys - TOP).firstOrNull()?.let { fail("$it", "unknown field (fields: ${TOP.joinToString()})") }
        fun obj(v: Any?, f: String): Map<*, *> = v as? Map<*, *> ?: fail(f, "expected an object")
        fun list(v: Any?, f: String): List<*> = v as? List<*> ?: fail(f, if (v == null) "missing" else "expected a list")
        fun only(m: Map<*, *>, f: String, keys: Set<String>) = (m.keys - keys).firstOrNull()?.let { fail("$f.$it", "unknown field (fields: ${keys.joinToString()})") }
        fun text(v: Any?, f: String, label: Boolean = false): String {
            val s = (v as? String)?.trim()?.ifEmpty { null } ?: fail(f, if (v == null) "missing" else "expected text")
            (if (label) labelProblem(s) else lineProblem(s))?.let { fail(f, "\"$s\": $it") }
            return s
        }
        fun lines(v: Any?, f: String, size: Int? = null): List<String> = list(v, f).mapIndexed { i, l -> text(l, "$f[$i]") }.also {
            if (it.isEmpty()) fail(f, "empty")
            if (size != null && it.size != size) fail(f, "expected $size, has ${it.size}")
        }
        val ids = HashSet<String>()
        fun id(m: Map<*, *>, f: String): String = (m["id"] as? String ?: fail("$f.id", "missing")).also {
            if (!ID.matches(it)) fail("$f.id", "\"$it\": lowercase words joined by -")
            if (!ids.add(it)) fail("$f.id", "\"$it\" is used twice")
        }
        // heat-dial: the heats written down, by wait moment id and by line.
        val heat = LinkedHashMap<String, Int>()
        fun heatOf(m: Map<*, *>, f: String, of: String) = Heat.field(m["heat"]) { fail("$f.heat", it) }?.let { heat[of] = it }
        /** A bag's line: a string, or {"say": line, "heat": 1 | 2 | 3}; cook-two ([two]): always the object, with its heat. */
        fun entry(v: Any?, f: String, two: Boolean = false): String {
            if (v !is Map<*, *>) return if (two) fail(f, "a line for two is {\"say\": line, \"heat\": 1, 2 or 3}") else text(v, f)
            only(v, f, setOf("say", "heat"))
            if (two && v["heat"] == null) fail("$f.heat", "missing (a line for two carries its heat)")
            return text(v["say"], "$f.say").also { heatOf(v, f, it) }
        }
        fun entries(v: Any?, f: String, two: Boolean = false): List<String> = list(v, f).mapIndexed { i, l -> entry(l, "$f[$i]", two) }.also { if (it.isEmpty()) fail(f, "empty") }

        fun waitList(v: Any?, at: String, two: Boolean = false): List<WaitMoment> = list(v, at).mapIndexed { i, e ->
            val f = "$at[$i]"
            val m = obj(e, f)
            val kind = when (m["kind"]) { "quiz" -> WaitKind.QUIZ; "tease" -> WaitKind.TEASE; "dare" -> WaitKind.DARE
                else -> fail("$f.kind", "expected quiz, tease or dare") }
            val wid = id(m, f)
            if (two && m["heat"] == null) fail("$f.heat", "missing (a wait moment for two carries its heat)")
            heatOf(m, f, wid)
            val say = text(m["say"], "$f.say")
            when (kind) {
                WaitKind.QUIZ -> {
                    only(m, f, setOf("id", "kind", "say", "answers", "answer", "right", "wrong", "heat"))
                    val answers = list(m["answers"], "$f.answers").mapIndexed { n, a -> text(a, "$f.answers[$n]", label = true) }
                    if (answers.size != 2) fail("$f.answers", "expected 2, has ${answers.size}")
                    val right = (m["answer"] as? Number)?.toInt()?.takeIf { it == 0 || it == 1 } ?: fail("$f.answer", "expected 0 or 1 (the right answer's place)")
                    val yes = text(m["right"], "$f.right"); val no = text(m["wrong"], "$f.wrong")
                    WaitMoment(wid, kind, say, answers, if (right == 0) listOf(yes, no) else listOf(no, yes), right)
                }
                WaitKind.TEASE -> {
                    only(m, f, setOf("id", "kind", "say", "answers", "react", "heat"))
                    val answers = list(m["answers"], "$f.answers").mapIndexed { n, a -> text(a, "$f.answers[$n]", label = true) }
                    if (answers.size != 2) fail("$f.answers", "expected 2, has ${answers.size}")
                    val react = list(m["react"], "$f.react").mapIndexed { n, r -> if (r is List<*>) entries(r, "$f.react[$n]") else listOf(entry(r, "$f.react[$n]")) }
                    if (react.size != 2) fail("$f.react", "expected 2, has ${react.size}")
                    WaitMoment(wid, kind, say, answers, react.map { it.first() }, reacts = react)
                }
                WaitKind.DARE -> {
                    only(m, f, setOf("id", "kind", "say", "done", "heat"))
                    WaitMoment(wid, kind, say, DARE_ANSWERS, listOf(text(m["done"], "$f.done"), ""))
                }
            }
        }
        val waits = waitList(root["wait"], "wait")
        val rescue = list(root["rescue"], "rescue").mapIndexed { i, e ->
            val f = "rescue[$i]"
            val m = obj(e, f)
            only(m, f, setOf("id", "problem", "fix"))
            Rescue(id(m, f), text(m["problem"], "$f.problem", label = true), lines(m["fix"], "$f.fix", 2))
        }
        val tasteMap = obj(root["taste"] ?: fail("taste", "missing"), "taste")
        only(tasteMap, "taste", Taste.entries.map { it.key }.toSet())
        val taste = Taste.entries.associateWith { t -> lines(tasteMap[t.key], "taste.${t.key}") }
        val chef = entries(root["yesChef"], "yesChef")
        // heat-dial: lines added to the pace and kitchen bags, never one the bag has already.
        val bags = (root["bags"]?.let { obj(it, "bags") } ?: emptyMap<String, Any?>()).entries.associate { (k, v) ->
            val bag = PaceBag.entries.firstOrNull { it.key == k } ?: fail("bags.$k", "not a bag (bags: ${PaceBag.entries.joinToString { it.key }})")
            bag.key to entries(v, "bags.$k").onEach { l -> if (l in bag.lines) fail("bags.$k", "\"$l\" is in the bag already") }
        }
        // cook-two: the lines for two, each with its heat, none giving the second cook a gender.
        val two = root["two"]?.let { v ->
            val m = obj(v, "two")
            only(m, "two", TWO)
            TwoContent(entries(m["toYou"], "two.toYou", true), entries(m["toDate"], "two.toDate", true), waitList(m["wait"], "two.wait", true),
                entries(m["start"], "two.start", true), entries(m["finish"], "two.finish", true)).also { t ->
                if (t.waits.isEmpty()) fail("two.wait", "empty")
                t.lines().firstOrNull { GENDERED.containsMatchIn(it) }?.let { fail("two", "\"$it\": your date has no gender here (no he, she, him, her...)") }
            }
        } ?: TwoContent()
        val all = waits.flatMap { listOf(it.say) + it.reacts.flatten() } + rescue.flatMap { it.fixes } + taste.values.flatten() + chef + bags.values.flatten() + two.lines()
        all.filter(String::isNotBlank).groupBy { it }.entries.firstOrNull { it.value.size > 1 }?.let { fail("(file)", "\"${it.key}\" is written twice") }
        return PlayContent(waits, rescue, taste, chef, heat, bags, two)
    }

    /** A dare's two buttons. */
    val DARE_ANSWERS = listOf("Done", "Skip")

    /** Words a line in plain text never holds (shown on screen to anyone, said by the normal voice); the coach's take may differ. */
    /** cook-two: "swap" gives the step to the other cook, so no spoken line says it, however long. */
    private val SWAP_WORD = Regex("\\bswap\\b", RegexOption.IGNORE_CASE)
    private val PLAIN_NEVER = Regex("\\b(girl|boy|babe|baby|darling|sweetheart|gorgeous|handsome|sexy)\\b", RegexOption.IGNORE_CASE)

    /**
     * Why [line] cannot be said ([CookCommand]'s words, the app's writing rules), or null. A spoken line: one or more sentences
     * ending in . or ?, no exclamation marks, dashes, slashes, brackets or symbol glyphs, no word the recogniser takes for a
     * command (it waits while the voice talks; this is the belt), nothing for a woman or a man only.
     */
    fun lineProblem(line: String): String? = when {
        line.last() !in ".?" -> "end it with . or ?"
        '!' in line -> "no exclamation marks"
        Regex("[\\u2013\\u2014\\u00b7/\\[\\]{}<>*#&@%+=_~|]").containsMatchIn(line) || " - " in line -> "no dashes, slashes, brackets or symbols"
        CookCommand.of(line).let { it != null && it != CookCommand.YES && it != CookCommand.NOT_YET } -> "holds a spoken command (${CookCommand.of(line)})"
        SWAP_WORD.containsMatchIn(line) -> "holds a spoken command (SWAP)"
        PLAIN_NEVER.containsMatchIn(line) -> "the plain line is for anyone (a woman's or a man's take goes in the coach's row)"
        else -> null
    }

    /** Why [label] cannot be a button or a sheet row (short, plain, no ending stop), or null. */
    fun labelProblem(label: String): String? = when {
        label.length > 24 -> "24 characters at most"
        label.last() in ".?!" -> "a label has no ending punctuation"
        Regex("[\\u2013\\u2014\\u00b7/\\[\\]{}<>*#&@%+=_~|!]").containsMatchIn(label) -> "no dashes, slashes, brackets or symbols"
        else -> null
    }

    /**
     * A wait moment is due now: the talk level is CHATTY; the step being cooked ([index], [step], on screen: [onScreen]) is timed
     * and its own timer runs with [WAIT_LEFT_MS] or more left; every running timer outlasts a card by [LAST_MS] (so none is up
     * in a timer's last 30 seconds); the voice has been quiet [QUIET_MS] ([quietMs]); nothing else is on ([busy]: a question
     * waits, a card, the peek or the rescue sheet is up); fewer than [PER_COOK] this cook ([offered]); none yet on this step's
     * timer ([offeredOn]).
     */
    fun waitDue(talk: CookTalk, step: CookStep, index: Int, onScreen: Boolean, timers: List<KitchenTimer>, now: Long, quietMs: Long,
                busy: Boolean, offered: Int, offeredOn: Collection<Int>): Boolean {
        if (talk != CookTalk.CHATTY || !step.timer || !onScreen || busy || offered >= PER_COOK || index in offeredOn || quietMs < QUIET_MS) return false
        val own = timers.firstOrNull { it.step == index } ?: return false
        if (CookTimers.leftMs(own, now) < WAIT_LEFT_MS) return false
        return timers.filter { now < it.endsAt }.all { CookTimers.leftMs(it, now) >= LAST_MS + CARD_MS }
    }

    /** A wait card leaves now: some timer is running in its last [LAST_MS]. */
    fun timerClosing(timers: List<KitchenTimer>, now: Long): Boolean = timers.any { now < it.endsAt && it.endsAt - now <= LAST_MS }

    /** The card's time is up: unanswered [CARD_MS], answered [REPLY_MS] or its reply's [readMs], after the later of its offer and the voice's last word ([voiceAt]). */
    fun cardOver(card: PlayCard, now: Long, voiceAt: Long): Boolean =
        now - maxOf(card.since, voiceAt) >= if (card.picked < 0) CARD_MS else maxOf(REPLY_MS, readMs(card.reply))     // 2.32.0: long enough to read

    private val TASTE = Regex("\\btast(e|ing)\\b", RegexOption.IGNORE_CASE)
    private val SEASON = Regex("\\bseason(ing)?\\b", RegexOption.IGNORE_CASE)
    private val RAW = Regex("\\b(pat|both sides)\\b", RegexOption.IGNORE_CASE)
    /** 2.30.0: tasting one piece to see whether it is cooked ("Taste a grain", "Taste a strand"), not to season it. */
    private val DONENESS = Regex("\\btaste an? (strand|grain|noodle|bean|lentil|piece)\\b", RegexOption.IGNORE_CASE)

    /**
     * The step's text asks the cook to taste or season the dish: a taste word, or "season" except on raw food ("Pat the fish
     * dry and season it", "Season both sides", nothing to taste yet), and not a doneness check ("Taste a grain. It should be
     * tender").
     * ponytail: a word test on the text; a bundled step whose wording misleads it says so itself ([CookStep.taste]).
     */
    fun asksToTaste(text: String): Boolean = !DONENESS.containsMatchIn(text) &&
        (TASTE.containsMatchIn(text) || (SEASON.containsMatchIn(text) && !RAW.containsMatchIn(text)))

    /**
     * 2.30.0: [step] gets the taste card: its own "taste" when the recipe says (the seasoning lesson tells you what to add on
     * most of its tasting steps, and a tomato sauce that tastes sharp wants sugar, not the card's lemon), else its words.
     */
    fun asksToTaste(step: CookStep): Boolean = step.taste ?: asksToTaste(step.text)

    private val ORDINALS = listOf("first", "second", "third", "fourth")
    private val STOP = setOf("the", "a", "an", "it", "of", "and", "or", "to", "in", "on", "is", "my", "i", "im", "m", "s", "its", "for", "with")
    private fun words(s: String) = s.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() && it !in STOP }.toSet()

    /** What a taste answer can be called out loud, by the card's order. */
    private val TASTE_EARS = listOf(
        setOf("salt", "salty", "saltier"),
        setOf("sharp", "sharper", "acid", "lemon", "vinegar", "sour", "tang", "tangy"),
        setOf("heat", "hot", "spice", "spicy", "chilli", "chili", "pepper", "kick"),
        setOf("nothing", "perfect", "fine", "good", "nope"))
    private val DARE_EARS = listOf(setOf("done", "did", "finished", "yes"), setOf("skip", "pass", "no", "nah"))

    /**
     * The words that pick each answer of [card] by voice (CookCommand.of's picks), by the card's order, once it waits for one:
     * "first" / "second" and each answer's own words (a word both share left out: "True" / "False", "Yes" / "No", "Music" /
     * "Quiet"); a dare's done / skip; the taste card's salt / sharp / heat / nothing and their kin. Answered: none.
     */
    fun ears(card: PlayCard?, play: PlayContent): List<Set<String>> {
        if (card == null || card.picked >= 0) return emptyList()
        return when (card.kind) {
            CardKind.TASTE -> TASTE_EARS.mapIndexed { i, s -> s + ORDINALS[i] }
            CardKind.DARE -> DARE_EARS.mapIndexed { i, s -> s + ORDINALS[i] }
            else -> play.wait(card.id)?.answers?.let { a ->
                val own = a.map(::words)
                own.mapIndexed { i, s -> s - own.filterIndexed { j, _ -> j != i }.flatten().toSet() + ORDINALS[i] }
            }.orEmpty()
        }
    }

    /** The mic chip's words while [card] waits for an answer. */
    fun earsHint(card: PlayCard): String = when (card.kind) {
        CardKind.TASTE -> "Say salt, sharp, heat or nothing"
        CardKind.DARE -> "Say done or skip"
        else -> "Say first or second"
    }

    /** "yes chef" number [count] (1 the first) earns a praise line: every other time, the first included. */
    fun chefPraises(count: Int): Boolean = count % 2 == 1

    /**
     * The next of [lines] in turn for [key], kept per profile in [store] (Prefs.praiseStore, "play.<key>" = the next place; a
     * test gives none and the place is kept in memory): from the place, the first line [ok] takes (the gendered praise lines a
     * voice has no take of for this player are passed over), else the line at the place.
     */
    fun turn(store: PraiseStore?, key: String, lines: List<String>, ok: (String) -> Boolean = { true }): String {
        require(lines.isNotEmpty()) { "no lines for $key" }
        val k = "play.$key"
        val from = ((store?.read(k) ?: memory[k])?.toIntOrNull() ?: 0).mod(lines.size)
        val at = lines.indices.map { (from + it) % lines.size }.firstOrNull { ok(lines[it]) } ?: from
        ((at + 1) % lines.size).toString().let { store?.write(k, it) ?: memory.put(k, it) }
        return lines[at]
    }
    private val memory = java.util.concurrent.ConcurrentHashMap<String, String>()
}
