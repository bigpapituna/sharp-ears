package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.AppClock
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookOpeners
import com.bigpapituna.sharpears.engine.cooking.CookPlay
import com.bigpapituna.sharpears.engine.cooking.Cooked
import com.bigpapituna.sharpears.engine.cooking.Opener
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.PlayContent
import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.praise.Praise
import com.bigpapituna.sharpears.extras.Extras

/**
 * heat-dial (CLAUDE.md "heat-dial"): the cook session's bags (the pace and kitchen lines, the wait moments and a tease's
 * reactions, the yes chef praise) drawn at the dial the build's extra keeps for the profile (Extras.dial). No dial (no extra,
 * or it does not narrate for this profile): the bag's next line, exactly as before. With one: only the lines it has a
 * recording of for this player ([voiced]; none recorded: all of them), each line's heat the play file's, else the extra's
 * (Extras.heat, by the line or its id, then by the words said), else Heat.DEFAULT; PraiseBags.heated draws. 2.31.0: no dial
 * never draws a spicy line while the bag has another (Heat.unspiced).
 */
internal object Heated {
    /** cook-play: the coach has a take of [line] for this player, or narrates nothing (the normal voice says every line). */
    fun voiced(line: String) = !Extras.narratesCooking() || Extras.narration(SpokenCatalog.key(line)) != null

    /** [bag]'s next of [pool]; [spoken] is what an item says (a wait moment's id: its question). */
    fun next(bag: String, pool: List<String>, spoken: (String) -> String = { it }, play: PlayContent = CookPlay.content): String {
        fun heat(it: String) = play.heat[it] ?: Extras.heat(it) ?: Extras.heat(spoken(it)) ?: Heat.DEFAULT
        val dial = Extras.dial() ?: return Praise.bags.next(bag, Heat.unspiced(pool, ::heat))
        val said = pool.filter { voiced(spoken(it)) }.ifEmpty { pool }
        return Praise.bags.heated(bag, said, dial, ::heat)
    }

    /** A pace or kitchen bag's next line: its own lines and the ones the play file adds to it. */
    fun next(bag: PaceBag): String = next(bag.key, bag.lines + CookPlay.content.bags[bag.key].orEmpty())

    /**
     * cook-variety: the opener for [r] at this moment ([generic]: DINNER_START on the page, CHAT_START at the first step), its
     * kind drawn by CookOpeners (the dish's own lines, first time or a repeat by [cooks], late, the weekend, quick or slow, or
     * the generic bag), then the kind's own bag. [page]: the recipe page, whose kind the first step then avoids (CookOpeners.echo).
     */
    fun opener(r: Recipe, generic: PaceBag, cooks: List<Cooked>, page: Boolean, random: java.util.Random = java.util.Random()): String {
        val nowMs = System.currentTimeMillis()
        val own = CookOpeners.of(r.id)
        val avoid = if (page) null else CookOpeners.echo.avoid(r.id, nowMs)
        val kinds = CookOpeners.kinds(r, cooks.any { it.recipeId == r.id }, AppClock.now(), own.isNotEmpty(), avoid)
        val kind = CookOpeners.pick(kinds, random)
        val line = when (kind) {
            Opener.GENERIC -> next(generic)
            Opener.RECIPE -> next(CookOpeners.bag(r.id), own)
            else -> next(kind.bag!!)
        }
        if (page) CookOpeners.echo.shown(r.id, kind, nowMs)
        Log.d(TAG, "cook: ${r.id} opener ${kind.name.lowercase()} of ${kinds.joinToString { it.name.lowercase() }}" +
            "${avoid?.let { ", not ${it.name.lowercase()} (the page's)" } ?: ""}: \"$line\"")
        return line
    }
}
