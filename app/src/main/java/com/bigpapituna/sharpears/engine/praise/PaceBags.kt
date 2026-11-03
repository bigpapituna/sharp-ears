package com.bigpapituna.sharpears.engine.praise

/**
 * Packs (cooking): the session's reactions to your pace, one shuffle bag each (the [PraiseBags] rule: every line before any
 * repeats, never the same twice in a row, kept per profile across sessions). Grown-up wording, warm and plain: no
 * exclamation marks, nothing childish. No line holds a spoken command ("next", "done", "repeat", "how long") so the
 * recogniser can never take the app's own voice for one (PaceBagsTest). The coach says them in his own voice once they are
 * recorded: rows in src/afterdark/coach/coach_pace.json, keyed by SpokenCatalog.key like the course lines.
 */
enum class PaceBag(val key: String, val lines: List<String>) {
    /** Next within half to twice the step's time. */
    PACE_ON_TIME("pace.on_time", listOf(
        "Right on time.", "Good timing. On we go.", "Nicely paced.", "That's the rhythm of it.",
        "Spot on. Keep it moving.", "Just as planned.",
    )),
    /** Next in under half the step's time. */
    PACE_EARLY("pace.early", listOf(
        "That was quick. Make sure it's ready before moving on.", "Ahead of time. Give it a look if you're not sure.",
        "Fast work. No harm in a second look.", "Quicker than planned. Trust your eyes over the clock.",
        "You're ahead. Check it's ready, then carry on.", "Speedy. If it needs longer, give it longer.",
    )),
    /** Next after more than twice the step's time. */
    PACE_LATE("pace.late", listOf(
        "Took a little longer. That's fine, the food waits for you.", "No rush. Good food takes its time.",
        "Slower than planned, and that's alright.", "There you are. Let's keep going.",
        "That one ran long. You're still on track.", "Took its time. So do the best dinners.",
    )),
    /** The step's checkIn seconds went by with nothing said or tapped (once a step). */
    CHECK_IN("pace.check_in", listOf(
        "Still with me? Take your time.", "Everything alright over there?", "Just checking in. I'm here when you're ready.",
        "How's it looking? Carry on when you're set.", "I'm still here. No hurry.", "All good at the stove?",
    )),
    /** 2.21, the coach as a dinner companion: the recipe page, before you start. */
    DINNER_START("dinner.start", listOf(
        "Good choice. This one rewards a little patience.", "Pour yourself something and let's get going.",
        "Clear a bit of counter. We'll take it one step at a time.", "Put some music on. This is the fun part.",
        "I'll keep the timers. You keep the knife.", "Tonight's dinner, made by you. Let's start.",
    )),
    /** 2.21: the finish screen, the dish on the table. */
    DINNER_DONE("dinner.done", listOf(
        "That smells like a proper dinner. Sit down and enjoy it.", "Look at that. You made it from scratch.",
        "Plates out. You've earned this one.", "That's dinner sorted, and it looks good.",
        "Take a picture before it disappears.", "Well cooked. The washing up can wait.",
    )),
    // 2.22, CookTalk.CHATTY (docs/COOK-CHAT-BAGS.json; Liam's takes in coach_chat.json).
    /** The first step opens. */
    CHAT_START("chat.start", listOf(
        "Here we go. Take a breath, and let's enjoy this.", "Right, we're off. I'll be right here with you.",
        "Apron on, music low. Let's begin.", "Everything's ready, so let's cook.",
        "Alright, here we go. Trust your hands.", "Let's make something lovely together.",
    )),
    /** A readiness question for a step with no ask of its own (answered yes / not yet). */
    CHAT_ASK("chat.ask", listOf(
        "How's it looking over there? Ready to move on?", "Tell me how it's going. Is this step ready?",
        "Has it got to where it needs to be?", "Take a look for me. Are we good to move on?",
        "Is it ready, or does it want a little longer?", "Check on it for me. Is it looking right?",
    )),
    /** The answer was yes: said before the following step. */
    CHAT_YES("chat.yes", listOf(
        "Lovely. On to the good part.", "Perfect. Let's keep the momentum going.",
        "Good. You're doing this properly.", "Wonderful. Your eyes are a better judge than any timer.",
        "Mm, that's it. Here's what comes after that.", "Beautiful. Let's carry on.",
    )),
    /** The answer was not yet. */
    CHAT_NOT_YET("chat.not_yet", listOf(
        "Give it another minute. I'll check back.", "That's fine. Good things take a little patience.",
        "Take your time. I'll check in with you shortly.", "Not a problem. Let it have a bit longer.",
        "Stay with it. A little more time won't hurt.", "Leave it be for a moment. I'll ask once more soon.",
    ));

    /** The next line of this bag, from the app's bags ([Praise.bags], bound to the open profile) unless a test hands its own. */
    fun next(bags: PraiseBags = Praise.bags): String = bags.next(key, lines)
}
