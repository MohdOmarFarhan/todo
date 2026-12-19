package com.prismtechbd.leveluptodo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.random.Random

private class Piece(
    val vx: Float, val vy: Float, val spin: Float, val color: Color, val w: Float, val h: Float,
)

/** A burst of confetti from the upper middle of the screen. Changing [trigger] fires a new burst. */
@Composable
fun Confetti(trigger: Int, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    val progress = remember(trigger) { Animatable(0f) }
    val pieces = remember(trigger) {
        val r = Random(trigger * 7919)
        List(90) {
            Piece(
                vx = (r.nextFloat() - 0.5f) * 1.4f,
                vy = -(0.6f + r.nextFloat() * 0.9f),
                spin = (r.nextFloat() - 0.5f) * 1440f,
                color = ConfettiColors[r.nextInt(ConfettiColors.size)],
                w = 10f + r.nextFloat() * 10f,
                h = 6f + r.nextFloat() * 8f,
            )
        }
    }
    LaunchedEffect(trigger) { progress.animateTo(1f, tween(durationMillis = 2000, easing = LinearEasing)) }
    if (progress.value >= 1f) return

    Canvas(modifier.fillMaxSize()) {
        val t = progress.value
        val x0 = size.width / 2f
        val y0 = size.height * 0.32f
        val alpha = if (t < 0.7f) 1f else (1f - t) / 0.3f
        pieces.forEach { p ->
            val x = x0 + p.vx * size.width * t
            val y = y0 + (p.vy * t + 1.6f * t * t) * size.height * 0.6f
            rotate(degrees = p.spin * t, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x - p.w / 2f, y - p.h / 2f),
                    size = Size(p.w, p.h),
                )
            }
        }
    }
}
