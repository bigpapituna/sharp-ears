package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min

/*
 * 2.26.1 (Roy, 2026-11-12: the step's clip was about 40% of the unfolded Fold's width; layout E of the cook-video test, picked
 * from five): the cook session's step screen adapts to its box. Two panes (the picture on the left, at its own shape, up to 60%
 * of the width) when that gives the picture clearly more area than a stack and leaves the words a pane of [TEXT_PANE_MIN]; else
 * a stack with the picture first, full width at its own shape, as tall as it can be while about three lines of words, the clock
 * and the buttons still fit under it ([UNDER_PICTURE]; the rest of the words scroll). Stacked, the step's timer is one slim row
 * (5:57 Timer) instead of the tall box, so a timed step keeps its words. In a narrow pane the words drop from 26 to 22 sp.
 * LessonScreen gives a cook session no pup's bubble and a column up to 1200 dp wide (720 elsewhere).
 */

/** Under a stacked picture: about three lines of 26 sp words (102 dp), the slim clock row, the buttons, the gaps. */
private val UNDER_PICTURE = 250.dp
/** Two panes: the words' pane at its narrowest, and below this width the words are set smaller. */
private val TEXT_PANE_MIN = 260.dp
private val TEXT_PANE_SMALL = 360.dp
private val GAP = 16.dp

/**
 * The step screen's body under the header and the timer bar: [picture] (StepPicture, which fits its 16:9 or 4:3 shape into the
 * modifier's box), [text] (the step's words, scrolling in the modifier's box; small = set them smaller), [clock] (the timer or
 * "About ..."; slim = the one-row timer), [buttons]. [aspect] is the picture's shape (width / height). cook-play: [extra] is the
 * room a card under the step takes in [buttons] (playCardRoom while one shows), so a stacked picture gives it up.
 */
@Composable
internal fun CookStepLayout(
    aspect: Float,
    modifier: Modifier,
    picture: @Composable (Modifier) -> Unit,
    text: @Composable (Modifier, Boolean) -> Unit,
    clock: @Composable (Boolean) -> Unit,
    buttons: @Composable () -> Unit,
    extra: Dp = 0.dp,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val w = maxWidth
        val h = maxHeight
        // The picture's height in a stack, and its width in two panes.
        val stackedH = max(min(w / aspect, h - UNDER_PICTURE - extra), 0.dp)
        val paneW = min((w - GAP) * 0.6f, h * aspect)
        // the two panes' picture area against the stack's, both at the picture's shape
        val twoPane = w - GAP - paneW >= TEXT_PANE_MIN && paneW.value * paneW.value / aspect > 1.15f * stackedH.value * stackedH.value * aspect
        if (twoPane) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.width(paneW).fillMaxHeight())
                Column(Modifier.weight(0.4f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    text(Modifier.weight(1f), w - GAP - paneW < TEXT_PANE_SMALL)
                    clock(false)
                    buttons()
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                picture(Modifier.fillMaxWidth().height(stackedH))
                text(Modifier.weight(1f), false)
                clock(true)
                buttons()
            }
        }
    }
}
