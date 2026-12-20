package com.killersparrow1.clashtrackers.companion

import android.accessibilityservice.AccessibilityService
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.killersparrow1.clashtrackers.ClashApp
import com.killersparrow1.clashtrackers.widget.WidgetGlass
import kotlin.math.abs

/**
 * Finds where this app's glass widgets sit on the home screen, so the glass can show the wallpaper behind them without the
 * person placing anything by hand.
 *
 * It only looks at the launcher's window, and only at the on-screen box of each widget container (class AppWidgetHostView):
 * no text, no descriptions of other content, nothing inside a widget. A box is taken as ours only when its size matches
 * one glass widget and no other glass widget of ours has the same size (and its label, when it has one, is ours); an
 * unclear match is left alone and the manual picker stays available.
 */
internal object GlassLocator {
    private const val HOST = "android.appwidget.AppWidgetHostView"
    private const val MAX_NODES = 600

    fun homePackages(c: Context): Set<String> = runCatching {
        c.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }.toSet()
    }.getOrDefault(emptySet())

    private class Box(val rect: Rect, val label: String)

    /** True when something moved and the widgets were asked to redraw. */
    fun scan(s: AccessibilityService): Boolean {
        val ids = WidgetGlass.activeIds(s)
        if (ids.isEmpty() || !WidgetGlass.hasAccess(s) || WidgetGlass.isLive(s)) return false
        val root = runCatching { s.rootInActiveWindow }.getOrNull() ?: return false
        if (root.packageName?.toString() !in homePackages(s)) return false

        val boxes = ArrayList<Box>()
        var seen = 0
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || seen++ > MAX_NODES) return
            if (n.className?.toString() == HOST) {
                if (n.isVisibleToUser) {
                    val r = Rect(); n.getBoundsInScreen(r)
                    if (r.width() > 0 && r.height() > 0) boxes += Box(r, n.contentDescription?.toString().orEmpty())
                }
                return // never look inside a widget
            }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(root)
        if (boxes.isEmpty()) return false

        val density = s.resources.displayMetrics.density
        val sW = s.resources.displayMetrics.widthPixels.toFloat()
        val sH = s.resources.displayMetrics.heightPixels.toFloat()
        val labels = runCatching {
            AppWidgetManager.getInstance(s).getInstalledProvidersForPackage(s.packageName, null).map { it.loadLabel(s.packageManager).lowercase() }
        }.getOrDefault(emptyList())

        // Candidate boxes per widget: same size within the launcher's padding, and a label that is ours or empty.
        val wanted = ids.associateWith { id ->
            val (wDp, hDp) = WidgetGlass.sizeDp(s, id)
            val w = wDp * density; val h = hDp * density
            val tolW = maxOf(w * 0.2f, 24 * density); val tolH = maxOf(h * 0.2f, 24 * density)
            boxes.filter { b ->
                abs(b.rect.width() - w) <= tolW && abs(b.rect.height() - h) <= tolH &&
                    (b.label.isEmpty() || labels.any { b.label.lowercase().contains(it) })
            }
        }
        var moved = false
        wanted.forEach { (id, cands) ->
            val box = cands.singleOrNull() ?: return@forEach
            // Another glass widget of ours that could also be this box makes it a guess: skip.
            if (wanted.any { (other, list) -> other != id && box in list }) return@forEach
            if (WidgetGlass.setAutoPlace(s, id, box.rect.left / sW, box.rect.top / sH)) moved = true
        }
        if (moved) (s.applicationContext as? ClashApp)?.redrawWidgets("glass-place")
        return moved
    }
}
