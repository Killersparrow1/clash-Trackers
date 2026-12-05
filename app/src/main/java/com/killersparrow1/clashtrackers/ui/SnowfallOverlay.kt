package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.killersparrow1.clashtrackers.widget.WinterVillageGate
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

/** True during the Winter Village period (re-checked every minute, so the effects switch off by themselves). */
@Composable
fun rememberWinterActive(): Boolean {
    val c = LocalContext.current
    var active by remember { mutableStateOf(WinterVillageGate.active(c)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            active = WinterVillageGate.active(c)
        }
    }
    return active
}

internal fun motionReduced(c: Context): Boolean {
    val scale = runCatching { Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
    val saver = runCatching { (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode }.getOrDefault(false)
    return scale == 0f || saver
}

private const val FLAKES = 34

/**
 * Gentle falling snow over the whole app during Winter Village. It only draws: it takes no touches, so scrolling and
 * taps go straight through. About 30 frames a second, 34 small circles, running only while the app is on screen, and
 * not at all when animations are off or battery saver is on.
 */
@Composable
fun SnowfallOverlay() {
    if (!rememberWinterActive()) return
    val c = LocalContext.current
    if (motionReduced(c)) return
    val owner = LocalLifecycleOwner.current
    // x and phase in 0..1, y in 0..1 of the screen height; fall = screens per second; size in dp.
    val x = remember { FloatArray(FLAKES) { it * 0.6180339f % 1f } }
    val y = remember { FloatArray(FLAKES) { (it * 0.37f) % 1f } }
    val phase = remember { FloatArray(FLAKES) { (it * 0.211f) % 1f } }
    val fall = remember { FloatArray(FLAKES) { 0.05f + (it % 7) * 0.012f } }
    val size = remember { FloatArray(FLAKES) { 1.6f + (it % 5) * 0.7f } }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                if (last == 0L) { last = now; continue }
                val dt = (now - last) / 1_000_000_000f
                if (dt < 0.032f) continue // about 30 fps is plenty for snow
                last = now
                val step = dt.coerceAtMost(0.1f)
                for (i in 0 until FLAKES) {
                    y[i] += fall[i] * step
                    phase[i] = (phase[i] + step * 0.12f) % 1f
                    if (y[i] > 1.04f) { y[i] = -0.04f; x[i] = (x[i] + 0.37f) % 1f }
                }
                tick = now
            }
        }
    }

    Canvas(Modifier.fillMaxSize()) {
        tick // reading it redraws the canvas every step
        val w = this.size.width
        val h = this.size.height
        val d = density
        for (i in 0 until FLAKES) {
            val sway = sin(phase[i] * 2f * PI.toFloat()) * 14f * d
            val r = size[i] * d
            val a = 0.35f + (i % 4) * 0.12f
            drawCircle(Color.White.copy(alpha = a), r, Offset(x[i] * w + sway, y[i] * h))
        }
    }
}

/**
 * A little snow along the top edge of a rounded bar (the tab bar): a white drift with a few soft mounds, drawn over the
 * bar and slightly above it. Only while Winter Village is on.
 */
fun Modifier.snowCap(active: Boolean): Modifier = if (!active) this else drawWithContent {
    drawContent()
    drawSnowCap()
}

private fun DrawScope.drawSnowCap() {
    val d = density
    val w = size.width
    val inset = size.height / 2f // the bar's ends are half circles: keep the snow on the flat top
    val left = inset * 0.55f
    val right = w - inset * 0.55f
    if (right <= left) return
    val shade = Color(0x33708CA8)
    val snow = Color(0xF2FFFFFF)
    // A soft shadow line under the drift, then the drift itself.
    drawRoundRect(shade, Offset(left, 1.5f * d), androidx.compose.ui.geometry.Size(right - left, 3.5f * d), androidx.compose.ui.geometry.CornerRadius(2f * d))
    drawRoundRect(snow, Offset(left, -1.5f * d), androidx.compose.ui.geometry.Size(right - left, 4f * d), androidx.compose.ui.geometry.CornerRadius(2f * d))
    // Mounds at fixed, uneven spots so the pile looks natural and does not change between frames.
    val spots = floatArrayOf(0.06f, 0.17f, 0.31f, 0.44f, 0.58f, 0.69f, 0.83f, 0.94f)
    val radii = floatArrayOf(4.5f, 6.5f, 4f, 7f, 5f, 6f, 4.5f, 5.5f)
    for (i in spots.indices) {
        val cx = left + (right - left) * spots[i]
        val r = radii[i] * d
        drawCircle(snow, r, Offset(cx, -0.5f * d))
    }
}
