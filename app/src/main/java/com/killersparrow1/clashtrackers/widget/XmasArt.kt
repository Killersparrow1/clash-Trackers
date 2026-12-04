package com.killersparrow1.clashtrackers.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Small drawing helpers for the Winter Village theme. */
object XmasArt {
    /** A copy of [src] wearing a little elf hat in the top-left corner (the builders' icons in Winter Village). */
    fun withElfHat(src: Bitmap): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true) ?: return src
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val hat = Path().apply {
            moveTo(w * 0.02f, h * 0.46f)
            lineTo(w * 0.52f, h * 0.46f)
            lineTo(w * 0.30f, h * 0.04f)
            close()
        }
        p.style = Paint.Style.FILL
        p.color = 0xFF2E9A58.toInt()
        c.drawPath(hat, p)
        p.color = 0xFFFFFFFF.toInt()
        c.drawRoundRect(w * 0.0f, h * 0.42f, w * 0.56f, h * 0.54f, h * 0.05f, h * 0.05f, p)
        p.color = 0xFFE53935.toInt()
        c.drawCircle(w * 0.30f, h * 0.05f, h * 0.075f, p)
        return out
    }
}
