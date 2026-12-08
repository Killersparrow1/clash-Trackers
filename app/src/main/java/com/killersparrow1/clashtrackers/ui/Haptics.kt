package com.killersparrow1.clashtrackers.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.launch

/**
 * Haptic feedback for controls, each with the tick that fits it. All of it follows the phone's own touch feedback setting
 * (the platform skips it when that is off).
 *  - a finished tap on a button, chip or row: a crisp tick
 *  - a switch or tick box: the "on" or "off" tick (a plain tick before Android 14)
 *  - a slider: a light tick each time it moves to another stop
 */
internal object Haptics {
    private val modern get() = Build.VERSION.SDK_INT >= 34

    fun tap(view: View) = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

    fun toggle(view: View, on: Boolean) = view.performHapticFeedback(
        if (!modern) HapticFeedbackConstants.CLOCK_TICK
        else if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF,
    )

    /** The pull-down refresh was pulled far enough to start. */
    fun pullReady(view: View) = view.performHapticFeedback(
        if (modern) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CLOCK_TICK,
    )

    /** The refresh finished. */
    fun pullDone(view: View) = view.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CLOCK_TICK,
    )

    fun step(view: View) = view.performHapticFeedback(
        if (modern) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK,
    )
}

/** Switches and tick boxes tick for themselves (on and off), so the general tap tick is switched off inside them. */
internal val LocalTapHaptic = compositionLocalOf { true }

/**
 * Wraps the app's normal press indication (the ripple) and adds a tick when a press finishes as a tap. Because every
 * button, chip and clickable row draws its press through the indication, none of them needs its own code.
 */
private class HapticIndication(private val base: IndicationNodeFactory) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        HapticNode(interactionSource, base.create(interactionSource))

    override fun equals(other: Any?) = other is HapticIndication && other.base == base
    override fun hashCode() = base.hashCode()
}

private class HapticNode(
    private val source: InteractionSource,
    inner: DelegatableNode,
) : DelegatingNode(), CompositionLocalConsumerModifierNode {
    init { delegate(inner) }

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                // A Release is a finished tap; a Cancel (a scroll, a drag away) makes no sound.
                if (interaction is PressInteraction.Release && currentValueOf(LocalTapHaptic)) {
                    Haptics.tap(currentValueOf(LocalView))
                }
            }
        }
    }
}

/** Puts the tap tick under everything inside [content]. */
@Composable
internal fun WithTapHaptics(content: @Composable () -> Unit) {
    val base: Indication = LocalIndication.current
    val wrapped = remember(base) { if (base is IndicationNodeFactory) HapticIndication(base) else base }
    CompositionLocalProvider(LocalIndication provides wrapped, content = content)
}

/** A Material 3 slider that ticks each time its value moves to another stop. */
@Composable
internal fun HapticSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) {
    val view = LocalView.current
    Slider(
        value = value,
        onValueChange = { v ->
            // Only a slider with stops ticks; a smooth one would buzz all the time.
            if (steps > 0 && v != value) Haptics.step(view)
            onValueChange(v)
        },
        modifier = modifier,
        valueRange = valueRange,
        steps = steps,
    )
}
