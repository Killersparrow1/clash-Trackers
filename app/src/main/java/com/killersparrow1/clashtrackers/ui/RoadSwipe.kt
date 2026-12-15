package com.killersparrow1.clashtrackers.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

/**
 * On the Road to max page a sideways swipe first changes the village, and only a swipe past the last village changes the page.
 * Swiping towards the next page shows the Builder Base first; swiping back shows the Home Village first. A swipe that changes
 * the village is swallowed whole, so the pager does not move. [active] says whether this applies right now (the page is
 * Road to max, at rest, and the account has a Builder Base); [onSwitched] gives the haptic.
 */
class RoadSwipe(
    private val active: () -> Boolean,
    private val thresholdPx: Float,
    private val onSwitched: () -> Unit,
) : NestedScrollConnection {
    private var dragged = 0f
    private var handled = false

    /** True when a swipe in this direction (finger moving left is negative) has a village to go to. */
    private fun wanted(delta: Float): Boolean =
        active() && if (delta < 0f) !RoadVillage.builderBase else RoadVillage.builderBase

    private fun switchTo(towardsNext: Boolean) {
        RoadVillage.builderBase = towardsNext
        handled = true
        dragged = 0f
        onSwitched()
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dx = available.x
        if (source != NestedScrollSource.UserInput || dx == 0f) return Offset.Zero
        if (handled) return Offset(dx, 0f) // the rest of this swipe belongs to the village change
        if (!wanted(dx)) { dragged = 0f; return Offset.Zero }
        dragged += dx
        if (kotlin.math.abs(dragged) >= thresholdPx) switchTo(towardsNext = dragged < 0f)
        return Offset(dx, 0f)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val vx = available.x
        val take = handled || (kotlin.math.abs(vx) > 400f && wanted(vx).also { if (it) switchTo(towardsNext = vx < 0f) })
        dragged = 0f
        handled = false
        return if (take) Velocity(vx, 0f) else Velocity.Zero
    }
}
