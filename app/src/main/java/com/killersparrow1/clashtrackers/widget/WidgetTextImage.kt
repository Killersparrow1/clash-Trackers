package com.killersparrow1.clashtrackers.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.ui.theme.AppFont
import com.killersparrow1.clashtrackers.ui.theme.AppFontStore
import kotlin.math.ceil

/**
 * Some launchers ignore a font set in a widget layout, so the texts that carry the look (timer names, levels, the
 * player title) are drawn into a small image with the chosen font and shown instead of the TextView. With the system
 * font nothing is drawn: the plain TextView is used. Countdowns stay TextViews because they tick live.
 */
object WidgetTextImage {
    private fun typeface(ctx: Context, font: AppFont): Typeface? = when (font) {
        AppFont.SUPERCELL -> ResourcesCompat.getFont(ctx, R.font.clash_regular)
        AppFont.CLASH -> ResourcesCompat.getFont(ctx, R.font.lilita_one)
        AppFont.SYSTEM -> null
    }

    private fun isLight(color: Int): Boolean {
        val l = 0.299f * android.graphics.Color.red(color) + 0.587f * android.graphics.Color.green(color) + 0.114f * android.graphics.Color.blue(color)
        return l > 140f
    }

    /** A piece of text: [sizeDp] is the Lilita One size (scaled for Clash), [color] its colour. */
    class Part(val text: String, val sizeDp: Float, val color: Int)

    /** Fills [imgId] with [parts] and hides [textId]; returns false (and shows the TextView) when the font is the system one. */
    fun apply(
        ctx: Context, rv: RemoteViews, textId: Int, imgId: Int, parts: List<Part>,
        maxWidthDp: Float, shadow: Boolean = true, endParts: List<Part> = emptyList(),
    ): Boolean {
        val font = AppFontStore.get(ctx)
        val tf = typeface(ctx, font)
        val density = ctx.resources.displayMetrics.density
        if (tf == null || parts.isEmpty() || parts.all { it.text.isEmpty() }) {
            rv.setViewVisibility(imgId, View.GONE)
            rv.setViewVisibility(textId, if (parts.isEmpty()) View.GONE else View.VISIBLE)
            return false
        }
        val scale = if (font == AppFont.SUPERCELL) AppFontStore.SUPERCELL_SCALE else 1f
        val pad = (2 * density)
        fun paintFor(p: Part) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf; textSize = p.sizeDp * scale * density; color = p.color
            // The dark shadow lifts light text off a dark panel; under dark text (light themes) it only smears the letters.
            if (shadow && isLight(p.color)) setShadowLayer(1.6f * density, 0f, density, 0xF0000000.toInt())
        }
        // [endParts] sit at the right edge of a picture that is always [maxWidthDp] wide, so they stay put whatever the length of the text.
        val endPaints = endParts.map { paintFor(it) }
        val endWidths = endParts.mapIndexed { i, p -> endPaints[i].measureText(p.text) }
        val endWidth = endWidths.sum()
        var remaining = maxWidthDp * density - 2 * pad - (if (endParts.isEmpty()) 0f else endWidth + 6 * density)
        val paints = parts.map { paintFor(it) }
        val shown = ArrayList<CharSequence>()
        parts.forEachIndexed { i, p ->
            val t = TextUtils.ellipsize(p.text, paints[i], remaining.coerceAtLeast(0f), TextUtils.TruncateAt.END)
            shown += t
            remaining -= paints[i].measureText(t, 0, t.length)
        }
        val widths = shown.mapIndexed { i, t -> paints[i].measureText(t, 0, t.length) }
        val big = (paints + endPaints).maxByOrNull { it.textSize }!!
        val fm = big.fontMetrics
        val w = (if (endParts.isEmpty()) ceil(widths.sum() + 2 * pad) else ceil(maxWidthDp * density)).toInt().coerceAtLeast(1)
        val h = ceil(fm.descent - fm.ascent + 2 * pad).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val baseline = pad - fm.ascent
        var x = pad
        shown.forEachIndexed { i, t ->
            c.drawText(t, 0, t.length, x, baseline, paints[i])
            x += widths[i]
        }
        var ex = w - pad - endWidth
        endParts.forEachIndexed { i, p ->
            c.drawText(p.text, ex, baseline, endPaints[i])
            ex += endWidths[i]
        }
        rv.setImageViewBitmap(imgId, bmp)
        rv.setViewVisibility(imgId, View.VISIBLE)
        rv.setViewVisibility(textId, View.GONE)
        return true
    }

    /**
     * Several lines, each a list of coloured parts (for example the footer), as one picture in the chosen font. Every line is
     * cut with an ellipsis at [maxWidthDp]. Returns false (and shows the TextView) with the system font.
     */
    fun applyLines(ctx: Context, rv: RemoteViews, textId: Int, imgId: Int, lines: List<List<Part>>, maxWidthDp: Float): Boolean {
        val font = AppFontStore.get(ctx)
        val tf = typeface(ctx, font)
        val rows = lines.filter { l -> l.any { it.text.isNotEmpty() } }
        if (tf == null || rows.isEmpty()) {
            rv.setViewVisibility(imgId, View.GONE)
            rv.setViewVisibility(textId, if (rows.isEmpty()) View.GONE else View.VISIBLE)
            return false
        }
        val density = ctx.resources.displayMetrics.density
        val scale = if (font == AppFont.SUPERCELL) AppFontStore.SUPERCELL_SCALE else 1f
        val pad = 2 * density
        class Run(val text: CharSequence, val paint: TextPaint, val width: Float)
        val built = rows.map { line ->
            var remaining = maxWidthDp * density - 2 * pad
            line.map { p ->
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = p.sizeDp * scale * density; color = p.color }
                val t = TextUtils.ellipsize(p.text, paint, remaining.coerceAtLeast(0f), TextUtils.TruncateAt.END)
                val w = paint.measureText(t, 0, t.length)
                remaining -= w
                Run(t, paint, w)
            }
        }
        val lineH = built.map { l -> l.maxOf { it.paint.fontMetrics.descent - it.paint.fontMetrics.ascent } }
        val w = ceil(built.maxOf { l -> l.sumOf { it.width.toDouble() }.toFloat() } + 2 * pad).toInt().coerceAtLeast(1)
        val h = ceil(lineH.sum() + 2 * pad).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        var y = pad
        built.forEachIndexed { i, l ->
            val ascent = l.maxOf { -it.paint.fontMetrics.ascent }
            var x = pad
            l.forEach { r -> c.drawText(r.text, 0, r.text.length, x, y + ascent, r.paint); x += r.width }
            y += lineH[i]
        }
        rv.setImageViewBitmap(imgId, bmp)
        rv.setViewVisibility(imgId, View.VISIBLE)
        rv.setViewVisibility(textId, View.GONE)
        return true
    }

    /**
     * The minimal style's dot-matrix text. Some launchers ignore the font set in a widget layout, so the text is drawn into
     * an image with Doto and shown instead of the TextView, like [apply] does for the other styles. No shadow, one run.
     */
    fun applyDoto(ctx: Context, rv: RemoteViews, textId: Int, imgId: Int, text: String, sizeDp: Float, color: Int, maxWidthDp: Float, endText: String? = null): Boolean {
        val tf = runCatching { ResourcesCompat.getFont(ctx, R.font.doto) }.getOrNull()
        if (tf == null || text.isEmpty()) {
            rv.setViewVisibility(imgId, View.GONE)
            rv.setViewVisibility(textId, if (text.isEmpty()) View.GONE else View.VISIBLE)
            return false
        }
        val density = ctx.resources.displayMetrics.density
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = sizeDp * density; this.color = color }
        // [endText] sits at the right edge of a picture that is always [maxWidthDp] wide, so it stays put whatever the length of the text.
        val endWidth = endText?.let { paint.measureText(it) } ?: 0f
        val room = maxWidthDp * density - (if (endText == null) 0f else endWidth + 8 * density)
        val shown = TextUtils.ellipsize(text, paint, room.coerceAtLeast(1f), TextUtils.TruncateAt.END)
        val fm = paint.fontMetrics
        val w = (if (endText == null) ceil(paint.measureText(shown, 0, shown.length) + 2) else ceil(maxWidthDp * density)).toInt().coerceAtLeast(1)
        val h = ceil(fm.descent - fm.ascent + 2).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply {
            drawText(shown, 0, shown.length, 1f, 1f - fm.ascent, paint)
            if (endText != null) drawText(endText, w - 1f - endWidth, 1f - fm.ascent, paint)
        }
        rv.setImageViewBitmap(imgId, bmp)
        rv.setViewVisibility(imgId, View.VISIBLE)
        rv.setViewVisibility(textId, View.GONE)
        return true
    }
}
