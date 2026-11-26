package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.family.Audience
import com.bigpapituna.sharpears.engine.subject.Subject

/**
 * cook-hello: the card at the top of Tonight when a grown-up opens the kitchen (the build's extra draws it:
 * extras/Extras.KitchenHello; a build without it draws nothing). With the voice narrating the kitchen and the intro video on
 * the media host: the intro ([Card.INTRO], Play or Skip) until it is watched or skipped, then a small replay ([Card.REPLAY]).
 * A kid never gets a card: cooking is not one of their subjects (Subject.forProfile), and the card asks that rule again rather
 * than trusting the screen it sits on. The answer is kept in the profile's kitchen (Cookbook.extra, [INTRO_KEY]), so backup,
 * import and deleting the profile cover it.
 */
object KitchenHello {
    enum class Card { NONE, INTRO, REPLAY }

    /** Cookbook.extra key: how the intro was answered, [WATCHED] or [SKIPPED]; absent until then. */
    const val INTRO_KEY = "hello_intro"
    const val WATCHED = "watched"
    const val SKIPPED = "skipped"

    /** The intro was played to its end or skipped (a failed play is neither: it is offered again once it can play). */
    fun answered(stored: String?): Boolean = stored == WATCHED || stored == SKIPPED

    /** Cooking is one of [audience]'s subjects: a grown-up's, never a kid's or a big kid's. */
    fun cooks(audience: Audience): Boolean = Subject.COOKING in Subject.forProfile(audience)

    /**
     * The card for [audience] when the voice narrates the kitchen ([narrates]), the host has the intro ([introThere]: null while
     * that is not known yet, which shows nothing) and the profile answered it as [intro] (Cookbook.extra).
     */
    fun card(audience: Audience, narrates: Boolean, introThere: Boolean?, intro: String?): Card = when {
        !cooks(audience) -> Card.NONE
        !narrates || introThere != true -> Card.NONE
        !answered(intro) -> Card.INTRO
        else -> Card.REPLAY
    }

    /**
     * cook-hello 2, a decision for Roy (sharp-ears-audit/REPORT.md, "Decisions for you" 4): a grown-up who opens the kitchen for
     * the first time with the coach off is offered Liam, once, on one card. false (or dropping this commit) takes it out whole.
     */
    const val OFFER_VOICE = true

    /** Cookbook.extra key: the offer was answered Not now (or its notice or question closed without going on); absent until then. */
    const val OFFER_KEY = "hello_offer"
    const val NOT_NOW = "not_now"
    /**
     * 2.38 (Roy, 2026-11-26: Liam on by default): where [offers] holds, Liam is turned on by himself and the card says so,
     * "Liam is on", with Keep Liam and Turn him off: [ON_DEFAULT] while it waits for that answer, then [KEPT] or [NOT_NOW].
     */
    const val ON_DEFAULT = "on_default"
    const val KEPT = "kept"

    /** The "Liam is on" card shows: cooking is [audience]'s and the default-on is not answered yet ([stored], Cookbook.extra). */
    fun notice(audience: Audience, stored: String?): Boolean = cooks(audience) && stored == ON_DEFAULT

    /**
     * The offer of the coach shows for [audience]: cooking is theirs, no voice is chosen ([voiceChosen]), the Plain look is off,
     * it was never answered, and the kitchen is new to them ([cookedBefore]: no cook logged), or the offered voice's download
     * runs or failed ([pending]: the card shows how it goes until the voice is on). Only while [on] ([OFFER_VOICE]).
     */
    fun offers(audience: Audience, voiceChosen: Boolean, plain: Boolean, answered: Boolean, cookedBefore: Boolean, pending: Boolean,
               on: Boolean = OFFER_VOICE): Boolean = when {
        !on || !cooks(audience) || voiceChosen || plain || answered -> false
        else -> pending || !cookedBefore
    }
}
