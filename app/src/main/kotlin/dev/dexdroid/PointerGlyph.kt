package dev.dexdroid

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path

/** The outer path starts exactly at the pointer's hit point. */
internal class PointerGlyph {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline =
        Path().apply {
            moveTo(0f, 0f)
            lineTo(0f, .84f)
            lineTo(.23f, .64f)
            lineTo(.39f, 1f)
            lineTo(.55f, .93f)
            lineTo(.39f, .57f)
            lineTo(.72f, .57f)
            close()
        }
    private val fill =
        Path().apply {
            moveTo(.065f, .135f)
            lineTo(.065f, .70f)
            lineTo(.25f, .54f)
            lineTo(.42f, .92f)
            lineTo(.47f, .90f)
            lineTo(.29f, .505f)
            lineTo(.53f, .505f)
            close()
        }

    fun draw(canvas: Canvas, x: Float, y: Float, height: Float, rotation: Int = 0) {
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.rotate(90f * rotation)
        canvas.scale(height, height)
        paint.color = Color.WHITE
        canvas.drawPath(outline, paint)
        paint.color = Color.BLACK
        canvas.drawPath(fill, paint)
        canvas.restoreToCount(save)
    }
}
