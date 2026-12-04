package com.killersparrow1.clashtrackers.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.runtime.withFrameNanos
import kotlin.random.Random

/** A request to play the confetti once (the debug button and the star's flag both end up here). */
object ConfettiBus {
    var request by mutableStateOf(0)
        private set
    private var consumed = 0
    fun play() { request++ }
    /** True once per [play]: a recreated activity does not replay an old request. */
    fun consume(): Boolean = if (request > consumed) { consumed = request; true } else false
}

private class Piece(val x: Float, val delay: Float, val speed: Float, val size: Float, val spin: Float, val drift: Float, val color: Color)

private val COLORS = listOf(Color(0xFFE53935), Color(0xFF2E9A58), Color(0xFFFFC83D), Color(0xFFFFFFFF), Color(0xFF42A5F5))

/** One-shot confetti over the app. It draws only, so touches go through; [onDone] is called after about 3.5 s. */
@Composable
fun ConfettiOverlay(onDone: () -> Unit) {
    val pieces = remember { List(110) { Piece(Random.nextFloat(), Random.nextFloat() * 0.8f, 0.55f + Random.nextFloat() * 0.6f, 6f + Random.nextFloat() * 8f, Random.nextFloat() * 720f - 360f, Random.nextFloat() * 0.2f - 0.1f, COLORS.random()) } }
    var t by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = (now - start) / 1_000_000
            if (t > 3_500) break
        }
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val sec = t / 1000f
        for (p in pieces) {
            val life = sec - p.delay
            if (life < 0f) continue
            val y = -20f + life * p.speed * size.height * 0.45f
            if (y > size.height + 20f) continue
            val x = p.x * size.width + p.drift * life * size.width
            val fade = if (sec > 2.8f) ((3.5f - sec) / 0.7f).coerceIn(0f, 1f) else 1f
            rotate(p.spin * life, Offset(x, y)) {
                drawRect(p.color.copy(alpha = fade), Offset(x - p.size / 2, y - p.size / 3), Size(p.size, p.size * 0.6f))
            }
        }
    }
}
