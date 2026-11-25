package com.bigpapituna.sharpears.engine.cooking

/**
 * 2.26.1 / cook-step 3: the step screen's shape (ui/cooking/CookLayout.kt), Android-free (StepFitTest), in dp. Two panes (the
 * picture on the left at its own shape, up to 60% of the width) when that gives the picture clearly more area than a stack and
 * leaves the words a pane of [TEXT_PANE_MIN]; else a stack with the picture first. Stacked, the step's timer is the slim row.
 * cook-step 3 (audit ux 9, a phone propped on its side: the step area is about 170 dp tall and a timed step kept no words): in two
 * panes under [SHORT_PANE] the clock is the slim row too, and the picture takes at most [SHORT_SHARE] of the width, so the
 * words get the height the tall clock took and more width (fewer lines), set at 22 sp. [compact] is the window for which the lesson's header
 * and the session's own give back their rows.
 */
data class StepFit(val twoPane: Boolean, val pictureW: Float, val slimClock: Boolean, val smallWords: Boolean) {
    companion object {
        /** Under a stacked picture: about three lines of words, the slim clock row, the buttons, the gaps. */
        const val UNDER_PICTURE = 250f
        /** Two panes: the words' pane at its narrowest, and below this width the words are set smaller. */
        const val TEXT_PANE_MIN = 260f
        const val TEXT_PANE_SMALL = 360f
        const val GAP = 16f
        /** cook-step 3: a two-pane step this short has the slim clock and a narrower picture. */
        const val SHORT_PANE = 320f
        const val SHORT_SHARE = 0.45f
        /** cook-step 3: a window wider than tall and under this height is a phone on its side ([compact]). */
        const val COMPACT_H = 480

        /** The fit for a step box [w] by [h], a picture of [aspect] (width / height), [extra] the room the extras take. */
        fun of(w: Float, h: Float, aspect: Float, extra: Float = 0f): StepFit {
            val stackedH = maxOf(minOf(w / aspect, h - UNDER_PICTURE - extra), 0f)
            val short = h < SHORT_PANE
            val paneW = minOf((w - GAP) * (if (short) SHORT_SHARE else 0.6f), h * aspect)
            val twoPane = w - GAP - paneW >= TEXT_PANE_MIN && paneW * paneW / aspect > 1.15f * stackedH * stackedH * aspect
            return if (twoPane) StepFit(true, paneW, slimClock = short, smallWords = short || w - GAP - paneW < TEXT_PANE_SMALL)
            else StepFit(false, 0f, slimClock = true, smallWords = false)
        }

        /** cook-step 3: a phone on its side ([widthDp] x [heightDp], the window's): the headers give back their rows. */
        fun compact(widthDp: Int, heightDp: Int): Boolean = widthDp > heightDp && heightDp < COMPACT_H
    }
}
