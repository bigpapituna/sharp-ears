package com.bigpapituna.sharpears.engine.cooking

/**
 * 2.32.0 walk fix: how a cook step's column shares its height (ui/cooking/CookLayout.kt), Android-free (StepRoomTest). Before,
 * the picture took a fixed share and the words got what was left, so a timer bar, the turn chip and a card together cut the
 * step's instruction off mid-sentence. Top to bottom: the picture, the words, the extras (the turn chip and a card), the
 * clock, the buttons (walk-238: the last three sit on the buttons, [places], so the clock never moves while a card comes or goes). The words come first: the extras may take what the words do not need, never so much that the words keep less
 * than their whole height or [WORDS_SHARE] of the column (the card's own words scroll inside it); the picture gets only what
 * is left after the words at their whole height, and goes when that is under its minimum; words that still do not fit scroll.
 * The clock and the buttons always keep theirs. One unit throughout (pixels or dp); a gap between two parts that show.
 */
data class StepRoom(val picture: Int, val words: Int, val extras: Int) {
    companion object {
        /** The share of the column the words keep against a card when they are longer than that: the rest of them scroll. */
        const val WORDS_SHARE = 0.4f

        /**
         * [height] of the column; [pictureFull] the picture's height at its own shape across the width (0: none); [wordsNeed]
         * the words' whole height; [clock] (0: none); [extrasNeed] the turn chip and the card at their natural height (0: none);
         * [buttons] the buttons' row; [pictureMin] the smallest picture worth showing.
         */
        fun of(height: Int, pictureFull: Int, wordsNeed: Int, clock: Int, extrasNeed: Int, buttons: Int, gap: Int, pictureMin: Int): StepRoom {
            fun part(h: Int) = if (h > 0) h + gap else 0
            val fixed = part(clock) + buttons + gap                     // the clock, the buttons, and the gap under the words
            val wordsFloor = minOf(wordsNeed, (height * WORDS_SHARE).toInt())
            val extras = minOf(extrasNeed, maxOf(height - fixed - wordsFloor - gap, 0))
            val rest = maxOf(height - fixed - part(extras), 0)          // the picture and the words
            val room = rest - wordsNeed - gap
            val picture = if (pictureFull <= 0 || room < pictureMin) 0 else minOf(pictureFull, room)
            // cook-audit (walk 130): a picture that goes leaves no blank band under the words: they keep what they need, the
            // clock and the extras follow them, and the room left is over the buttons. Two panes (no picture) fill as before.
            val words = rest - part(picture)
            return StepRoom(picture, if (pictureFull > 0 && picture == 0) minOf(words, wordsNeed) else words, extras)
        }

        /**
         * walk-238 (a question card left, the picture came back and the timer's controls dropped 440 px under the finger): where
         * each part's top is. The picture and the words hang from the top; the clock sits on the buttons and the extras on the
         * clock, so the clock's place depends on the column's [height] and the buttons alone, never on a card or the picture. Room
         * the words do not use stays between them and the extras. [picture], [clock], [extras]: the heights shown now (0: none).
         */
        fun places(height: Int, picture: Int, clock: Int, extras: Int, buttons: Int, gap: Int): Places {
            val buttonsY = height - buttons
            val clockY = if (clock > 0) buttonsY - gap - clock else buttonsY
            return Places(words = if (picture > 0) picture + gap else 0, extras = clockY - gap - extras, clock = clockY, buttons = buttonsY)
        }
    }

    /** The tops of the parts in the column (the picture's is 0). */
    data class Places(val words: Int, val extras: Int, val clock: Int, val buttons: Int)
}
