package com.bigpapituna.sharpears.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified

/*
 * 2.24, the Candlelight look: a grown-up with the coach voice on sees no pup. Every pup (Pup, PupClip, PupBow) draws the
 * coach's glow in his place, the confetti stays off and the theme turns dark, amber and wine (Theme.kt candleColors). ONE
 * switch, [LocalCandle], provided by MainActivity from the build's extra (extras/Extras.candle: false without it). Words-free:
 * the coach's lines stay in src/afterdark.
 */

/** Provided by MainActivity (non-static: it flips live when the coach is turned on or off). Previews and tests get it off. */
val LocalCandle = compositionLocalOf { false }

/** Set by the build's extra while a coach line plays: the glow breathes faster and brighter. */
object CandleState {
    val speaking = mutableStateOf(false)
}

private val Flame = Color(0xFFFFE2B0)
private val Amber = Color(0xFFF2B266)
private val Ember = Color(0xFFE08A45)
private val Wine = Color(0xFF8E2C3A)

/**
 * The coach's glow where the pup would stand: a warm disc that breathes slowly, quicker and brighter while the coach talks
 * ([CandleState.speaking]). [flare]: it catches like a candle first (a finish, a celebration). Still with animations off.
 * Decorative. [size] Dp.Unspecified: the [modifier] sizes it.
 */
@Composable
fun CandleGlow(size: Dp, modifier: Modifier = Modifier, flare: Boolean = false) {
    val still = reducedMotion()
    val speaking = CandleState.speaking.value
    val breath = if (still) null else rememberInfiniteTransition(label = "candle").animateFloat(0f, 1f,
        infiniteRepeatable(tween(if (speaking) 1100 else 3400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val catch = remember { Animatable(if (flare && !still) 0f else 1f) }
    if (flare && !still) LaunchedEffect(Unit) { catch.animateTo(1f, tween(1400, easing = LinearEasing)) }
    Canvas((if (size.isSpecified) modifier.size(size) else modifier).clearAndSetSemantics { }) {
        val b = breath?.value ?: 0.5f
        val c = catch.value
        // The catch: from small and dim, past full (1.12) and back.
        val flareScale = if (c < 0.4f) 0.55f + c / 0.4f * 0.57f else 1.12f - (c - 0.4f) / 0.6f * 0.12f
        val scale = flareScale * (0.93f + b * (if (speaking) 0.14f else 0.1f))
        val alpha = (0.8f + b * 0.2f) * (0.4f + 0.6f * minOf(1f, c / 0.4f))
        val r = this.size.minDimension / 2 * scale
        drawCircle(Brush.radialGradient(0f to Flame, 0.16f to Amber, 0.32f to Ember, 0.56f to Wine.copy(alpha = 0.55f), 0.8f to Wine.copy(alpha = 0f),
            center = Offset(center.x, center.y * 0.96f), radius = r), radius = r, alpha = alpha)
    }
}
