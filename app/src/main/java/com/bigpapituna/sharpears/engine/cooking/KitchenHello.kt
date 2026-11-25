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
}
