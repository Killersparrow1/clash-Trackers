package com.killersparrow1.clashtrackers.widget

import android.Manifest
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Environment
import android.util.LruCache
import android.util.TypedValue
import android.widget.RemoteViews
import com.killersparrow1.clashtrackers.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Glue between the two glass widget themes, the wallpaper and the widget layouts.
 *
 * A glass layout has an `ImageView` (`glass_bg`) behind the panel. [panel] fills it with a picture made by
 * [WidgetGlassBitmapRenderer] from the wallpaper (when the person allowed wallpaper access) or from the wallpaper's
 * colours (when not). The XML glass layers stay on the panel as the fallback and sit on top of the colour tint.
 * The picture is made once per widget size, place, theme, wallpaper and light/dark mode and then reused from memory, so
 * the timer updates only re-attach it.
 */
object WidgetGlass {
    private const val PREFS = "widget_glass"
    private const val BUDGET_PX = 150_000 // about 600 KB, well under the Binder limit

    private val cache = object : LruCache<String, Bitmap>(6) {}
    @Volatile private var wallpaper: Pair<Int, Bitmap>? = null

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun styleOf(panelRes: Int): String? = when (panelRes) {
        R.drawable.widget_panel_frost -> GLASS_FROST
        R.drawable.widget_panel_liquid -> GLASS_LIQUID
        else -> null
    }

    // ---- permission ----

    /** Wallpaper access: "All files access" on Android 13+, "Photos and media" on Android 10 to 12. */
    fun hasAccess(c: Context): Boolean = when {
        Build.VERSION.SDK_INT >= 33 -> runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        Build.VERSION.SDK_INT >= 29 ->
            c.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        else -> false
    }

    fun skipped(c: Context) = prefs(c).getBoolean("skipped", false)
    fun setSkipped(c: Context, v: Boolean) = prefs(c).edit().putBoolean("skipped", v).apply()

    /** True while at least one widget shows a glass theme. The permission pop-up only asks when this is so. */
    fun inUse(c: Context) = prefs(c).getStringSet("active", emptySet()).orEmpty().isNotEmpty()

    private fun mark(c: Context, id: Int, on: Boolean) {
        val p = prefs(c)
        val set = p.getStringSet("active", emptySet()).orEmpty().toMutableSet()
        if (if (on) set.add(id.toString()) else set.remove(id.toString())) p.edit().putStringSet("active", set).apply()
    }

    fun forget(c: Context, id: Int) {
        mark(c, id, false)
        prefs(c).edit().remove("x_$id").remove("y_$id").remove("pg_$id").remove("manual_$id").apply()
    }

    // ---- wallpaper ----

    fun isLive(c: Context): Boolean = runCatching { WallpaperManager.getInstance(c).wallpaperInfo != null }.getOrDefault(false)

    private fun revision(c: Context): Int = runCatching {
        WallpaperManager.getInstance(c).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    }.getOrDefault(0)

    /** The home-screen wallpaper at a reduced size, or null for a live wallpaper, no access or a read error. */
    @Synchronized
    fun wallpaper(c: Context): Bitmap? {
        if (!hasAccess(c) || isLive(c)) return null
        val rev = revision(c)
        wallpaper?.let { if (it.first == rev && !it.second.isRecycled) return it.second }
        val wm = WallpaperManager.getInstance(c)
        val decoded = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
            wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use {
                BitmapFactory.decodeFileDescriptor(it.fileDescriptor, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }.getOrNull() ?: runCatching {
            (wm.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        }.getOrNull()
        if (decoded != null) wallpaper = rev to decoded
        return decoded
    }

    fun dropWallpaper() {
        wallpaper = null
        cache.evictAll()
    }

    // ---- place on the screen ----

    /** Where the person said the widget's top left sits, as fractions of the screen; null means "centred". */
    fun place(c: Context, id: Int): Pair<Float, Float>? {
        val p = prefs(c)
        return if (p.contains("x_$id")) p.getFloat("x_$id", 0f) to p.getFloat("y_$id", 0f) else null
    }

    /** A place the person dragged in by hand: it wins over the automatic one. */
    fun setPlace(c: Context, id: Int, x: Float, y: Float) {
        prefs(c).edit().putFloat("x_$id", x.coerceIn(0f, 1f)).putFloat("y_$id", y.coerceIn(0f, 1f)).putBoolean("manual_$id", true).apply()
        cache.evictAll()
    }

    /**
     * Which home screen page the widget is on, 0 (first) to 1 (last), when the launcher showed it. Launchers that scroll a wide
     * wallpaper with the pages show a different slice of it on every page; null means "the middle", as before.
     */
    fun pageOf(c: Context, id: Int): Float? = prefs(c).takeIf { it.contains("pg_$id") }?.getFloat("pg_$id", 0.5f)

    fun isManual(c: Context, id: Int) = prefs(c).getBoolean("manual_$id", false)

    /** Back to the automatic place (from the accessibility service) for this widget. */
    fun clearManual(c: Context, id: Int) {
        prefs(c).edit().remove("manual_$id").remove("x_$id").remove("y_$id").remove("pg_$id").apply()
        cache.evictAll()
    }

    /** The widgets that currently use a glass theme. */
    fun activeIds(c: Context): List<Int> = prefs(c).getStringSet("active", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }

    /**
     * A place found by the accessibility service. Ignored for widgets placed by hand; returns true only when the place moved
     * enough to need a new picture (so a redraw cannot trigger another one).
     */
    fun setAutoPlace(c: Context, id: Int, x: Float, y: Float, page: Float? = null): Boolean {
        if (isManual(c, id)) return false
        val old = place(c, id)
        val oldPage = pageOf(c, id)
        val samePage = (page == null && oldPage == null) || (page != null && oldPage != null && kotlin.math.abs(page - oldPage) < 0.01f)
        if (old != null && samePage && kotlin.math.abs(old.first - x) < 0.008f && kotlin.math.abs(old.second - y) < 0.008f) return false
        prefs(c).edit().putFloat("x_$id", x.coerceIn(0f, 1f)).putFloat("y_$id", y.coerceIn(0f, 1f)).apply {
            if (page == null) remove("pg_$id") else putFloat("pg_$id", page.coerceIn(0f, 1f))
        }.apply()
        cache.evictAll()
        return true
    }

    /** Widget size in dp for the current orientation, from the options the launcher reports. */
    fun sizeDp(c: Context, id: Int): Pair<Int, Int> {
        val o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id)
        val land = c.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val w = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val h = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        return (if (w > 0) w else 250) to (if (h > 0) h else 110)
    }

    private fun night(c: Context) =
        (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** Changes whenever the glass picture would: goes into the Road widget's "nothing changed" check. */
    fun stamp(c: Context, id: Int, theme: String): Int =
        if (theme == GLASS_FROST || theme == GLASS_LIQUID) java.util.Objects.hash(revision(c), hasAccess(c), place(c, id), pageOf(c, id), sizeDp(c, id), night(c)) else 0

    // ---- the panel ----

    /**
     * Replaces `rv.setInt(R.id.panel, "setBackgroundResource", ...)` in every widget. [wrapsContent] is true for layouts whose
     * panel is as tall as its rows; those are stretched to the widget height (API 31+) so the picture fits behind them.
     */
    fun panel(c: Context, rv: RemoteViews, appWidgetId: Int, panelRes: Int, wrapsContent: Boolean = false) {
        rv.setInt(R.id.panel, "setBackgroundResource", panelRes)
        val style = styleOf(panelRes)
        mark(c, appWidgetId, style != null)
        if (style == null) {
            rv.setViewVisibility(R.id.glass_bg, android.view.View.GONE)
            return
        }
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || (wrapsContent && Build.VERSION.SDK_INT < 31)) {
            rv.setViewVisibility(R.id.glass_bg, android.view.View.GONE)
            return
        }
        val (wDp, hDp) = sizeDp(c, appWidgetId)
        val result = bitmap(c, appWidgetId, style, wDp, hDp)
        if (result == null) {
            rv.setViewVisibility(R.id.glass_bg, android.view.View.GONE)
            return
        }
        rv.setViewVisibility(R.id.glass_bg, android.view.View.VISIBLE)
        rv.setImageViewBitmap(R.id.glass_bg, result.first)
        if (result.second) rv.setInt(R.id.panel, "setBackgroundResource", 0)
        if (wrapsContent && Build.VERSION.SDK_INT >= 31) rv.setViewLayoutHeight(R.id.panel, hDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
    }

    /** The picture and whether it is the full wallpaper render (true) or only the colour tint (false). */
    @Synchronized
    private fun bitmap(c: Context, id: Int, style: String, wDp: Int, hDp: Int): Pair<Bitmap, Boolean>? {
        val density = c.resources.displayMetrics.density
        val night = night(c)
        val wp = wallpaper(c)
        val at = place(c, id)
        val key = "$id|$wDp|$hDp|$style|$night|${wp != null}|${revision(c)}|${at?.first}|${at?.second}|${pageOf(c, id)}"
        cache.get(key)?.let { return it to (wp != null) }
        val wPx = (wDp * density).toInt().coerceAtLeast(8)
        val hPx = (hDp * density).toInt().coerceAtLeast(8)
        val k = min(1f, sqrt(BUDGET_PX.toFloat() / (wPx * hPx)))
        val spec = WidgetGlassBitmapRenderer.Spec(wPx, hPx, k, density, night, style == GLASS_LIQUID)
        val out = runCatching {
            if (wp != null) {
                WidgetGlassBitmapRenderer.render(crop(c, wp, spec, at, if (isManual(c, id)) null else pageOf(c, id)), spec)
            } else {
                val colors = if (Build.VERSION.SDK_INT >= 27) {
                    runCatching { WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
                } else null
                if (colors == null) return null
                WidgetGlassBitmapRenderer.tint(spec, colors.primaryColor.toArgb(), colors.secondaryColor?.toArgb())
            }
        }.getOrNull() ?: return null
        cache.put(key, out)
        return out to (wp != null)
    }

    /** The part of the wallpaper behind the widget, drawn at the output size. */
    private fun crop(c: Context, wp: Bitmap, spec: WidgetGlassBitmapRenderer.Spec, at: Pair<Float, Float>?, page: Float? = null): Bitmap {
        val dm = c.resources.displayMetrics
        val sW = dm.widthPixels.toFloat()
        val sH = dm.heightPixels.toFloat()
        // The launcher shows the wallpaper scaled to cover the screen and centred.
        val s = max(sW / wp.width, sH / wp.height)
        val offX = (wp.width * s - sW) * (page ?: 0.5f)
        val offY = (wp.height * s - sH) / 2f
        val left = (at?.first ?: ((1f - spec.widthPx / sW) / 2f)) * sW
        val top = (at?.second ?: ((1f - spec.heightPx / sH) / 2f)) * sH
        val src = RectF((left + offX) / s, (top + offY) / s, (left + spec.widthPx + offX) / s, (top + spec.heightPx + offY) / s)
        val r = Rect(
            src.left.toInt().coerceIn(0, wp.width - 2), src.top.toInt().coerceIn(0, wp.height - 2),
            src.right.toInt().coerceIn(2, wp.width), src.bottom.toInt().coerceIn(2, wp.height),
        )
        val out = Bitmap.createBitmap(spec.outW, spec.outH, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(wp, r, Rect(0, 0, spec.outW, spec.outH), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }
}
