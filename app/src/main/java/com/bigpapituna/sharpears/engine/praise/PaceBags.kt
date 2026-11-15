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
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Exactly the pace I hoped for.", "You're moving at a lovely steady speed.",
        "That's about the time it needed.", "Neither rushed nor dragging. Just right.",
        "Your timing is easy to cook alongside.", "A comfortable pace. Keep going.",
        "Steady hands, steady clock. Well judged.", "Right where we should be.",
        "You've got a good feel for this.",
    )),
    /** Next in under half the step's time. */
    PACE_EARLY("pace.early", listOf(
        "That was quick. Make sure it's ready before moving on.", "Ahead of time. Give it a look if you're not sure.",
        "Fast work. No harm in a second look.", "Quicker than planned. Trust your eyes over the clock.",
        "You're ahead. Check it's ready, then carry on.", "Speedy. If it needs longer, give it longer.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Quick hands. Have a look to be sure it's ready.", "That went fast. Take a moment to see it's ready.",
        "Ahead of the clock. Let your eyes decide.", "Brisk work. A quick check never hurts.",
        "You've got a head start. Make sure it's properly ready.", "Fast is fine, if the food agrees.",
        "Before the clock said so. Give it a good look.", "Efficient. Just confirm it looks right before we carry on.",
        "Early is nice. Ready is better, so have a look.",
    )),
    /** Next after more than twice the step's time. */
    PACE_LATE("pace.late", listOf(
        "Took a little longer. That's fine, the food waits for you.", "No rush. Good food takes its time.",
        "Slower than planned, and that's alright.", "There you are. Let's keep going.",
        "That one ran long. You're still on track.", "Took its time. So do the best dinners.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Plenty of time. Nobody's timing you but the food.", "That step was fussy. You handled it well.",
        "A slower stretch, and it's no problem at all.", "Careful cooking takes the time it takes.",
        "Good cooks linger over the tricky parts.", "We're fine. The rest of the dinner can wait.",
        "Running behind is part of cooking. You're doing well.", "No harm at all. Care matters more than speed.",
        "Take as long as you like. I'm in no hurry.",
    )),
    /** The step's checkIn seconds went by with nothing said or tapped (once a step). */
    CHECK_IN("pace.check_in", listOf(
        "Still with me? Take your time.", "Everything alright over there?", "Just checking in. I'm here when you're ready.",
        "How's it looking? Carry on when you're set.", "I'm still here. No hurry.", "All good at the stove?",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Just a gentle nudge. Need anything from me?", "Quiet over there. All going well?",
        "I'm around if you want a hand.", "No pressure. Just making sure you're comfortable.",
        "Tell me if you'd like a little more time.", "How are we getting on?",
        "Everything under control at your end?", "Whenever you're ready, I'm listening.",
        "Just a friendly hello from across the counter.",
    )),
    /** 2.21, the coach as a dinner companion: the recipe page, before you start. */
    DINNER_START("dinner.start", listOf(
        "Good choice. This one rewards a little patience.", "Pour yourself something and let's get going.",
        "Clear a bit of counter. We'll take it one step at a time.", "Put some music on. This is the fun part.",
        "I'll keep the timers. You keep the knife.", "Tonight's dinner, made by you. Let's start.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Let's turn these ingredients into something worth sitting down for.", "Wash your hands and roll up your sleeves. Here we go.",
        "A cup of tea or a cold drink, if you like. Then we begin.", "Taste as you go. That's the best advice I have.",
        "No hurry tonight. Good dinners aren't rushed.", "Have everything within reach and we'll be fine.",
        "I like this recipe. You're going to enjoy it.", "Settle in. We've got a good evening ahead.",
        "Lights on, board out, and let's see what we make.",
    )),
    /** 2.21: the finish screen, the dish on the table. */
    DINNER_DONE("dinner.done", listOf(
        "That smells like a proper dinner. Sit down and enjoy it.", "Look at that. You made it from scratch.",
        "Plates out. You've earned this one.", "That's dinner sorted, and it looks good.",
        "Take a picture before it disappears.", "Well cooked. The washing up can wait.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "There it is. Every bit of that was your doing.", "Dinner is served, and you should be proud.",
        "That looks wonderful. Take a seat and enjoy it.", "Lovely work tonight. Eat while it's hot.",
        "Not bad for an evening's work. Not bad at all.", "Light a candle if you like. This deserves a proper table.",
        "You cooked, I just talked. Enjoy every bite.", "That's a dinner worth sharing.",
        "Good food, made with care. Go and enjoy it.",
    )),
    // 2.22, CookTalk.CHATTY (docs/COOK-CHAT-BAGS.json; Liam's takes in coach_chat.json).
    /** The first step opens. */
    CHAT_START("chat.start", listOf(
        "Here we go. Take a breath, and let's enjoy this.", "Right, we're off. I'll be right here with you.",
        "Apron on, music low. Let's begin.", "Everything's ready, so let's cook.",
        "Alright, here we go. Trust your hands.", "Let's make something lovely together.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Let's get going. I'll guide you gently.", "First things first. Nice and calm, no rush.",
        "Ready when you are. We'll take it slowly.", "Good, you're set. Let's see where this goes.",
        "Deep breath. This is going to be a good one.", "Hands washed, board clear. Perfect, let's begin.",
        "I'm glad to be cooking with you tonight.", "Here's where it starts. Take your time with it.",
        "Off we go, one small thing at a time.",
    )),
    /** A readiness question for a step with no ask of its own (answered yes / not yet). */
    CHAT_ASK("chat.ask", listOf(
        "How's it looking over there? Ready to move on?", "Tell me how it's going. Is this step ready?",
        "Has it got to where it needs to be?", "Take a look for me. Are we good to move on?",
        "Is it ready, or does it want a little longer?", "Check on it for me. Is it looking right?",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Is it looking the way you'd like?", "Does it seem ready to you?",
        "Happy with how it's coming along?", "Is it at the stage the recipe describes?",
        "Would you say this part is ready?", "Have a look and tell me. Is it there?",
        "Is everything where it should be?", "Are you happy with how it looks?",
        "Does it look and smell right to you?",
    )),
    /** The answer was yes: said before the following step. */
    CHAT_YES("chat.yes", listOf(
        "Lovely. On to the good part.", "Perfect. Let's keep the momentum going.",
        "Good. You're doing this properly.", "Wonderful. Your eyes are a better judge than any timer.",
        "Mm, that's it. Here's what comes after that.", "Beautiful. Let's carry on.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "Good to hear. You clearly know what you're doing.", "Great. I trust your judgment on that.",
        "Excellent. That's exactly what I hoped you'd say.", "Lovely stuff. Moving along nicely.",
        "Right then, you're in good shape.", "Wonderful. Hold on to that confidence.",
        "Glad it's going well. Here's what comes after.", "Good. That's one more thing sorted.",
        "Well judged. Let's keep rolling.",
    )),
    /** The answer was not yet. */
    CHAT_NOT_YET("chat.not_yet", listOf(
        "Give it another minute. I'll check back.", "That's fine. Good things take a little patience.",
        "Take your time. I'll check in with you shortly.", "Not a problem. Let it have a bit longer.",
        "Stay with it. A little more time won't hurt.", "Leave it be for a moment. I'll ask once more soon.",
        // cook-talk: nine more (talk-work/bags-more.json), 15 in all.
        "No problem. Give it a few more minutes.", "That's alright. I'd rather you wait than rush it.",
        "Let it carry on. I'll be here when you're ready.", "Understood. There's no deadline here.",
        "Okay, patience then. Tell me when it looks right.", "Sensible. Better to wait than hurry it along.",
        "Take the time it needs. I'm not going anywhere.", "Fair enough. Have a sip of something and let it be.",
        "That's fine. Give it a few moments, then have a good look.",
    ));

    /** The next line of this bag, from the app's bags ([Praise.bags], bound to the open profile) unless a test hands its own. */
    fun next(bags: PraiseBags = Praise.bags): String = bags.next(key, lines)
}
