package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.graphics.ImageDecoder
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.ui.theme.LilitaOne
import kotlinx.coroutines.launch

/** The little cat at the bottom of the Support page, peeking in from the corner with a thank-you line. Tap it to fidget: it hops and tilts, one way then the other. Needs Android 9 for the animation; older phones simply do not show it. */
@Composable
internal fun SupportCat() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    var taps by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val sounds = remember { CatSounds(context.applicationContext, scope) }
    DisposableEffect(Unit) { onDispose { sounds.release() } }
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AndroidView(
            modifier = Modifier.size(132.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    taps++
                    sounds.tap()
                    val side = if (taps % 2 == 0) 1f else -1f
                    scope.launch {
                        hop.snapTo(0f)
                        hop.animateTo(14f, tween(90))
                        hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 500f))
                    }
                    scope.launch {
                        tilt.snapTo(9f * side)
                        tilt.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 300f))
                    }
                }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.3f, 1f)
                    rotationZ = tilt.value
                    translationY = -hop.value * density
                },
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_END
                    contentDescription = null
                    runCatching {
                        val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.resources, R.raw.support_cat))
                        setImageDrawable(d)
                        if (d is AnimatedImageDrawable) {
                            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            d.start()
                        }
                    }
                }
            },
        )
        Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
                Text(
                    buildAnnotatedString {
                        append(stringResource(R.string.support_cat_thanks_lead))
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append(stringResource(R.string.support_cat_thanks_name))
                        }
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = LilitaOne),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Heart(Modifier.padding(bottom = 3.dp).size(15.dp))
            }
        }
    }
}

/** A small red heart, drawn here (no picture or emoji needed). */
@Composable
private fun Heart(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0.5f * w, 0.92f * h)
            cubicTo(0.0f * w, 0.55f * h, 0.0f * w, 0.12f * h, 0.25f * w, 0.12f * h)
            cubicTo(0.4f * w, 0.12f * h, 0.5f * w, 0.25f * h, 0.5f * w, 0.32f * h)
            cubicTo(0.5f * w, 0.25f * h, 0.6f * w, 0.12f * h, 0.75f * w, 0.12f * h)
            cubicTo(1.0f * w, 0.12f * h, 1.0f * w, 0.55f * h, 0.5f * w, 0.92f * h)
            close()
        }
        drawPath(path, Color(0xFFE53935))
    }
}


/**
 * What the cat says when it is touched: now and then a short call, otherwise a purr that fades in and keeps going a few
 * seconds after the last touch (so petting it keeps it purring). Quiet if a sound cannot play; plays on the media volume.
 */
private class CatSounds(private val context: Context, private val scope: kotlinx.coroutines.CoroutineScope) {
    private var purr: MediaPlayer? = null
    private var purrJob: Job? = null
    private var until = 0L
    private val calls = mutableListOf<MediaPlayer>()
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun tap() {
        if (kotlin.random.Random.nextFloat() < 0.35f) call() else purr()
    }

    private fun call() {
        runCatching {
            val id = context.resources.getIdentifier("support_cat_a", "raw", context.packageName)
            if (id == 0) return
            val mp = MediaPlayer.create(context, id) ?: return
            mp.setAudioAttributes(attrs)
            mp.setVolume(0.9f, 0.9f)
            mp.setOnCompletionListener { m -> runCatching { m.release() }; calls.remove(m) }
            calls.add(mp)
            mp.start()
        }
    }

    private fun purr() {
        until = System.currentTimeMillis() + kotlin.random.Random.nextLong(2200, 3800)
        if (purrJob?.isActive == true) return
        val id = context.resources.getIdentifier("support_cat_b", "raw", context.packageName)
        if (id == 0) return
        val mp = purr ?: runCatching { MediaPlayer.create(context, id)?.apply { setAudioAttributes(attrs) } }.getOrNull()?.also { purr = it } ?: return
        purrJob = scope.launch {
            runCatching {
                // A random place in the recording each time, so it does not sound the same twice.
                mp.seekTo(kotlin.random.Random.nextInt(0, (mp.duration - 6000).coerceAtLeast(1)))
                mp.setVolume(0f, 0f)
                mp.start()
                var v = 0f
                while (System.currentTimeMillis() < until) {
                    v = (v + 0.08f).coerceAtMost(0.75f)
                    mp.setVolume(v, v)
                    delay(40)
                    if (mp.currentPosition >= mp.duration - 400) mp.seekTo(0)
                }
                while (v > 0f) {
                    v = (v - 0.06f).coerceAtLeast(0f)
                    mp.setVolume(v, v)
                    delay(40)
                }
                mp.pause()
            }
        }
    }

    fun release() {
        purrJob?.cancel()
        runCatching { purr?.release() }
        purr = null
        calls.toList().forEach { runCatching { it.release() } }
        calls.clear()
    }
}
