package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min

/**
 * cook-video test (Roy, 2026-11-12: the step's clip is too small on the unfolded Fold): the cook session's step screen in five
 * arrangements, one APK showing each. Only a debug route sets [debug] (`--es cooklayout a|b|c|d|e`, MainActivity, through the
 * DebugRoutes gate); every other launch, and every release build, shows [A], the 2.26.0 layout.
 *  A. the picture and the text split the height 50/50 (the picture fitted whole into its half).
 *  B. the picture first at its own shape across the full width, at most 60% of the height; the text scrolls under it.
 *  C. two panes when the window is wide (>= 600 dp and wider than tall): the picture on the left (60%), the rest on the right;
 *     otherwise A.
 *  D. adaptive: two panes (picture 60% on the left) when that gives the picture clearly more area than a stack and leaves the
 *     words a pane of 260 dp; else a stack with the picture first, full width at its own shape, as tall as it can be while
 *     about three lines of words, the clock and the buttons still fit under it (the rest of the words scroll); the step's
 *     timer is one slim row there (5:57 Timer) instead of the tall box, so a timed step keeps its words. In a narrow pane
 *     the words drop from 26 to 22 sp.
 *  E. D, and LessonScreen gives the session more room: no pup's "Cook along with me" bubble over it (the ear chip and the
 *     voice say it) and its column up to 1200 dp wide instead of 720 (a landscape tablet was mostly margin).
 * ponytail: debug-only switch for a layout test; ship one arrangement and delete the enum, [debug] and the route line.
 */
internal enum class CookLayout { A, B, C, D, E;
    companion object {
        /** The debug route's choice, or null (A). Set once per launch by MainActivity, never from a release build's intent. */
        @Volatile var debug: CookLayout? = null
        fun parse(s: String?): CookLayout? = entries.firstOrNull { it.name.equals(s?.trim(), ignoreCase = true) }
    }
}

/** Under a stacked picture: about three lines of 26 sp words (102 dp), the slim clock row, the buttons, the gaps. */
private val UNDER_PICTURE = 250.dp
/** Two panes: the words' pane at its narrowest, and below this width the words are set smaller. */
private val TEXT_PANE_MIN = 260.dp
private val TEXT_PANE_SMALL = 360.dp
private val GAP = 16.dp

/**
 * The step screen's body under the header and the timer bar: [picture] (StepPicture, which fits its 16:9 or 4:3 shape into the
 * modifier's box), [text] (the step's words, scrolling in the modifier's box; small = set them smaller), [clock] (the timer or
 * "About ..."; slim = the one-row timer), [buttons]. [aspect] is the picture's shape (width / height).
 */
@Composable
internal fun CookStepLayout(
    layout: CookLayout,
    aspect: Float,
    modifier: Modifier,
    picture: @Composable (Modifier) -> Unit,
    text: @Composable (Modifier, Boolean) -> Unit,
    clock: @Composable (Boolean) -> Unit,
    buttons: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val w = maxWidth
        val h = maxHeight
        // C's test is the window's (a landscape tablet or Fold), not this box's: the lesson's header makes every box wide.
        val window = LocalConfiguration.current
        val wide = window.screenWidthDp >= 600 && window.screenWidthDp >= window.screenHeightDp
        // D: the picture's height in a stack, and its width in two panes.
        val stackedH = max(min(w / aspect, h - UNDER_PICTURE), 0.dp)
        val paneW = min((w - GAP) * 0.6f, h * aspect)
        val twoPane = when (layout) {
            CookLayout.A, CookLayout.B -> false
            CookLayout.C -> wide
            // the two panes' picture area against the stack's, both at the picture's shape
            CookLayout.D, CookLayout.E -> w - GAP - paneW >= TEXT_PANE_MIN && paneW.value * paneW.value / aspect > 1.15f * stackedH.value * stackedH.value * aspect
        }
        when {
            twoPane -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                if (layout >= CookLayout.D) picture(Modifier.width(paneW).fillMaxHeight())
                else picture(Modifier.weight(0.6f).fillMaxHeight())
                Column(Modifier.weight(0.4f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    text(Modifier.weight(1f), layout >= CookLayout.D && w - GAP - paneW < TEXT_PANE_SMALL)
                    clock(false)
                    buttons()
                }
            }
            layout == CookLayout.B || layout >= CookLayout.D -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (layout == CookLayout.B) picture(Modifier.fillMaxWidth().heightIn(max = h * 0.6f))
                else picture(Modifier.fillMaxWidth().height(stackedH))
                text(Modifier.weight(1f), false)
                clock(layout >= CookLayout.D)
                buttons()
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                picture(Modifier.fillMaxWidth().weight(1f))
                text(Modifier.weight(1f), false)
                clock(false)
                buttons()
            }
        }
    }
}
