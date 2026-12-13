package com.killersparrow1.clashtrackers.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Which swipe tips have been shown. Each one appears once. */
object SwipeTipStore {
    const val ACCOUNT = "account"
    const val VILLAGE = "village"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("swipe_tip", Context.MODE_PRIVATE)
    fun shouldShow(c: Context, key: String) = !prefs(c).getBoolean(key, false)
    fun seen(c: Context, key: String) = prefs(c).edit().putBoolean(key, true).apply()
}

/** A rounded speech bubble with a small tail on its top edge, [tailFromEnd] from the right edge, pointing up. */
private class BubbleShape(private val tailFromEnd: Dp, private val tailHeight: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val th = with(density) { tailHeight.toPx() }
        val tw = th * 1.6f
        val r = with(density) { corner.toPx() }
        // The first frame can be measured at zero width, where the range below would be empty (that crashed).
        val lo = r + tw / 2
        val hi = maxOf(lo, size.width - r - tw / 2)
        val cx = (size.width - with(density) { tailFromEnd.toPx() }).coerceIn(lo, hi)
        val path = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(0f, th, size.width, size.height), CornerRadius(r)))
            moveTo(cx - tw / 2, th + 1f)
            lineTo(cx, 0f)
            lineTo(cx + tw / 2, th + 1f)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * A one-time tip bubble that pops in below the header, pointing up at a control, and keeps nudging in the direction of the
 * swipe it explains ([vertical] up and down, otherwise sideways). It goes after a few seconds, or on a tap.
 */
@Composable
internal fun SwipeTipBubble(
    visible: Boolean,
    text: String,
    tailFromEnd: Dp,
    vertical: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(visible) {
        if (visible) { delay(8000); onDismiss() }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(200)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), initialScale = 0.6f, transformOrigin = TransformOrigin(1f, 0f)),
        exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.8f, transformOrigin = TransformOrigin(1f, 0f)),
    ) {
        val nudge by rememberInfiniteTransition(label = "tipNudge").animateFloat(
            initialValue = -1f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "tipNudgeValue",
        )
        val px = with(LocalDensity.current) { 5.dp.toPx() }
        Surface(
            shape = BubbleShape(tailFromEnd, 9.dp, 18.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .graphicsLayer { if (vertical) translationY = nudge * px else translationX = nudge * px }
                .widthIn(max = 260.dp)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() },
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 9.dp + 12.dp, bottom = 12.dp),
            )
        }
    }
}
