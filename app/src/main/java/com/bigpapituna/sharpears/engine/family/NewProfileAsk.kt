package com.bigpapituna.sharpears.engine.family

import com.bigpapituna.sharpears.engine.subject.Subject

/**
 * cook-hello: what the new-profile screens still need before they go on, said out loud instead of a dim Go
 * (sharp-ears-audit/walk.md: "Go" on Someone new stayed dim, the piano question below the fold), and the first-run cards'
 * way for someone who came to cook (sharp-ears-audit/ux.md finding 10: every card assumed piano).
 */
object NewProfileAsk {
    /** The first answer Someone new still waits for, in the order the form asks them. */
    enum class Missing { NAME, WHO, AGE, READ, PIANO }

    /**
     * Someone new's first missing answer, or null when Go can go: a name ([named]), who it is for ([kind]), and for a kid the
     * age band, whether they read, and (a reader) how much piano ([levelAnswered]). A grown-up is asked nothing about piano here.
     */
    fun missing(named: Boolean, kind: ProfileKind?, band: AgeBand?, reader: Boolean?, levelAnswered: Boolean): Missing? = when {
        !named -> Missing.NAME
        kind == null -> Missing.WHO
        kind == ProfileKind.ADULT -> null
        band == null -> Missing.AGE
        reader == null -> Missing.READ
        !levelAnswered -> Missing.PIANO
        else -> null
    }

    /** The line over a dim Go: the question still to answer, in the form's own words, for [name] (cleaned). */
    fun hint(m: Missing, name: String): String = when (m) {
        Missing.NAME -> "Type a name to go on."
        Missing.WHO -> "One more answer: who is this for?"
        Missing.AGE -> "One more answer: " + AgeBand.question(name).replaceFirstChar { it.lowercase() }
        Missing.READ -> "One more answer: can ${name.ifBlank { "they" }} read yet?"
        Missing.PIANO -> "One more answer: " + Placement.kidQuestion(name).replaceFirstChar { it.lowercase() }
    }

    /** The first-run cards offer "I'm here to cook" to [audience]: cooking is one of their subjects (a grown-up's only). */
    fun offersCooking(audience: Audience): Boolean = Subject.COOKING in Subject.forProfile(audience)

    /**
     * The first-run cards' Continue is live: on any card but the experience one ([step] 1), which needs a piano level picked
     * ([experience], a Level's ordinal, -1 for none) or "I'm here to cook" ([cook]).
     */
    fun continues(step: Int, experience: Int, cook: Boolean): Boolean = step != 1 || experience >= 0 || cook

    /** The experience card's answer as `onboarding_step` sends it: the level's name, or COOK for "I'm here to cook". */
    fun levelAnswer(experience: Int, cook: Boolean): String? = if (cook) COOK else Level.entries.getOrNull(experience)?.name
    const val COOK = "COOK"
}
