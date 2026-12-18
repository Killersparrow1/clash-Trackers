package com.killersparrow1.clashtrackers.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Thin rounded bars for the war widget, drawn as pictures so they work on every launcher and in every theme. */
internal object WarWidgetBars {
    /** A bar of [fraction] (0..1) in [fill] on a [track]; the left part is the fill. */
    fun bar(fraction: Float, fill: Int, track: Int, widthPx: Int = 480, heightPx: Int = 16): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = heightPx / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = track
        c.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), r, r, paint)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            paint.color = fill
            val w = maxOf(heightPx.toFloat(), widthPx * f)
            c.drawRoundRect(RectF(0f, 0f, w, heightPx.toFloat()), r, r, paint)
        }
        return bmp
    }
}
