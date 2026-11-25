package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import com.bigpapituna.sharpears.ui.reducedMotion
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.bigpapituna.sharpears.engine.cooking.StepFit
import com.bigpapituna.sharpears.engine.cooking.StepRoom

/*
 * 2.26.1 (Roy, 2026-11-12: the step's clip was about 40% of the unfolded Fold's width; layout E of the cook-video test, picked
 * from five): the cook session's step screen adapts to its box. Two panes (the picture on the left, at its own shape, up to 60%
 * of the width) when that gives the picture clearly more area than a stack and leaves the words a pane of [TEXT_PANE_MIN]; else
 * a stack with the picture first, full width at its own shape. Stacked, the step's timer is one slim row (5:57 Timer) instead of
 * the tall box, so a timed step keeps its words. In a narrow pane the words drop from 26 to 22 sp.
 * LessonScreen gives a cook session no pup's bubble and a column up to 1200 dp wide (720 elsewhere).
 * 2.32.0 walk fix (the words cut off mid-sentence under a timer bar, the turn chip and a card on the phone): the column shares
 * its height by engine/cooking/StepRoom.kt, the words first, then the card, the picture last (it shrinks, or goes under
 * [PICTURE_MIN]); words that still do not fit scroll, and a card's own words scroll inside it.
 */

/** The gap between the two panes (cook-step 3: the shape's numbers are engine/cooking/StepFit.kt's, JVM-tested). */
private val GAP = StepFit.GAP.dp
/**
 * A stacked picture smaller than this goes, so the words keep the room. cook-audit (walk 130: at font scale 1.3 with three
 * timers the clip went at about 90 dp and left a blank band): 64 dp, a small clip rather than none.
 */
private val PICTURE_MIN = 64.dp

/** cook-audit: the system's font scale at which the step screen saves rows (the timer chips in one row, the ear chip a word). */
internal const val LARGE_TEXT = 1.5f

@Composable
internal fun largeText(): Boolean = androidx.compose.ui.platform.LocalDensity.current.fontScale >= LARGE_TEXT

/**
 * cook-audit (walk 131: at font scale 2 the step showed "Stir in the garlic and thyme and", cut at a line's end, with nothing to
 * say more was there): while [scroll] has more below, the bottom [FADE] of the words fades out.
 */
internal fun Modifier.moreBelow(scroll: androidx.compose.foundation.ScrollState): Modifier =
    graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        if (scroll.value < scroll.maxValue) {
            val fade = FADE.toPx().coerceAtMost(size.height / 2)
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to androidx.compose.ui.graphics.Color.Black, 1f to androidx.compose.ui.graphics.Color.Transparent,
                startY = size.height - fade, endY = size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        }
    }
private val FADE = 28.dp

/**
 * The step screen's body under the header and the timer bar: [picture] (StepPicture, which fits its 16:9 or 4:3 shape into the
 * modifier's box), [text] (the step's words, scrolling in the modifier's box; small = set them smaller), [clock] (the timer or
 * "About ..."; slim = the one-row timer), [extras] (cook-two's turn chip, the shown lines' card, cook-play's card or peek, in
 * a Column bounded by StepRoom: unweighted ones are measured first, a weight(1f, fill = false) one gives way), [buttons] (the row). [aspect] is the picture's shape (width / height);
 * [extra] the room the extras take, for the choice between a stack and two panes only.
 */
@Composable
internal fun CookStepLayout(
    aspect: Float,
    modifier: Modifier,
    picture: @Composable (Modifier) -> Unit,
    text: @Composable (Modifier, Boolean) -> Unit,
    clock: @Composable (Boolean) -> Unit,
    extras: @Composable ColumnScope.() -> Unit,
    buttons: @Composable () -> Unit,
    extra: Dp = 0.dp,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Two panes or a stack, the clock tall or slim, the words smaller (StepFit). cook-step 3: a short pane (a phone on its
        // side) has the slim clock and a narrower clip, so a timed step keeps its words.
        val fit = StepFit.of(maxWidth.value, maxHeight.value, aspect, extra.value)
        if (fit.twoPane) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(GAP), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.width(fit.pictureW.dp).fillMaxHeight())
                StepColumn(Modifier.weight(0.4f).fillMaxHeight(), 0f, null, { text(it, fit.smallWords) }, { clock(fit.slimClock) }, extras, buttons)
            }
        } else {
            StepColumn(Modifier.fillMaxSize(), aspect, picture, { text(it, false) }, { clock(true) }, extras, buttons)
        }
    }
}

/**
 * One column: [picture] (null in two panes) over the words, then the extras, the clock and the buttons at the bottom, its height
 * shared by [StepRoom].
 * cook-motion: the picture's and the extras' shares ease to a new split over 220 ms (a card coming in, a timer row going) instead of
 * jumping on the frame; with reduced motion they jump as before.
 */
@Composable
private fun StepColumn(modifier: Modifier, aspect: Float, picture: (@Composable (Modifier) -> Unit)?, text: @Composable (Modifier) -> Unit,
                       clock: @Composable () -> Unit, extras: @Composable ColumnScope.() -> Unit, buttons: @Composable () -> Unit) {
    val still = reducedMotion()
    val scope = rememberCoroutineScope()
    val pictureH = remember { Eased() }
    val extrasH = remember { Eased() }
    Layout(contents = listOf(
        { picture?.invoke(Modifier.fillMaxSize()) },
        { text(Modifier) },
        { clock() },
        { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = extras) },
        { buttons() },
    ), modifier) { (pics, texts, clocks, extraSlot, rows), c ->
        val w = c.maxWidth
        val h = if (c.hasBoundedHeight) c.maxHeight else 0
        val gap = 12.dp.roundToPx()
        val loose = Constraints(maxWidth = w)
        val clockP = clocks.map { it.measure(loose) }
        val rowP = rows.map { it.measure(loose) }
        val room = StepRoom.of(h, if (picture == null || aspect <= 0f) 0 else (w / aspect).toInt(),
            texts.sumOf { it.maxIntrinsicHeight(w) }, clockP.sumOf { it.height }, extraSlot.sumOf { it.maxIntrinsicHeight(w) },
            rowP.sumOf { it.height }, gap, PICTURE_MIN.roundToPx())
        val extH = extrasH.at(room.extras, still, scope)
        // Never more than the split leaves: words that grew at once take their room from the picture at once.
        val picH = pictureH.at(room.picture, still, scope).coerceAtMost(room.picture + room.extras - extH).coerceAtLeast(0)
        // The picture is measured even when it goes (a slot's content is measured once a pass), at no height.
        val picP = pics.map { it.measure(Constraints.fixed(w, picH)) }
        val textP = texts.map { it.measure(Constraints(minWidth = w, maxWidth = w, maxHeight = room.words)) }
        val extraP = extraSlot.map { it.measure(Constraints(maxWidth = w, maxHeight = extH)) }
        // walk-238: the picture and the words from the top; the extras on the clock on the buttons (StepRoom.places), so the
        // timer's controls stay put while a card or a caption comes and goes and the picture eases back.
        val at = StepRoom.places(h, picH, clockP.sumOf { it.height }, if (extH > 0) extraP.sumOf { it.height } else 0, rowP.sumOf { it.height }, gap)
        layout(w, h) {
            if (picH > 0) picP.forEach { it.placeRelative(0, 0) }
            textP.forEach { it.placeRelative(0, at.words) }
            if (extH > 0) extraP.forEach { it.placeRelative(0, at.extras) }
            clockP.forEach { it.placeRelative(0, at.clock) }
            rowP.forEach { it.placeRelative(0, h - it.height) }
        }
    }
}

/**
 * cook-step 3: a phone on its side (Pixel 7, 915 x 412 dp, less the bars and the compact headers): the clip beside the words, the
 * slim clock, the buttons. A look in Android Studio; how it sits on a real phone needs a device.
 */
@androidx.compose.ui.tooling.preview.Preview(name = "Cook step, phone on its side", widthDp = 883, heightDp = 240, showBackground = true)
@Composable
private fun CookStepSidewaysPreview() {
    androidx.compose.material3.MaterialTheme {
        CookStepLayout(16f / 9f, Modifier.fillMaxSize(),
            picture = { androidx.compose.foundation.layout.Box(it.background(androidx.compose.ui.graphics.Color(0xFF8D6E63))) },
            text = { m, small -> androidx.compose.material3.Text("Lay the chicken in the hot pan, skin side down, and leave it alone for six minutes, until the skin lets go of the pan by itself.",
                m, fontSize = if (small) 22.sp else 26.sp, lineHeight = if (small) 29.sp else 34.sp) },
            clock = { slim -> androidx.compose.material3.Text(if (slim) "5:57  Timer  [pause] [again] [+1 min]" else "5:57\nTimer", Modifier.height(56.dp)) },
            extras = {},
            buttons = { Row(Modifier.fillMaxWidth().height(56.dp).background(androidx.compose.ui.graphics.Color(0xFFE0E0E0))) {} })
    }
}

/**
 * cook-motion: a height the layout eases to (read in measure, so the column lays out again each frame of it): the first one is
 * taken as it is, a new one is reached over 220 ms, FastOutSlowIn. [at] returns the height for this pass.
 */
private class Eased {
    private var anim: Animatable<Float, AnimationVector1D>? = null
    private var aim = -1

    fun at(target: Int, still: Boolean, scope: CoroutineScope): Int {
        val a = anim
        if (still) return target
        if (a == null) { anim = Animatable(target.toFloat()); aim = target; return target }
        if (target != aim) {
            aim = target
            scope.launch { a.animateTo(target.toFloat(), tween(220, easing = FastOutSlowInEasing)) }
        }
        return a.value.roundToInt()
    }
}
