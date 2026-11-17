package com.bigpapituna.sharpears.ui.cooking

import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookPlay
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
}
