package dev.dexdroid

import android.graphics.Canvas
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup

internal class PointerSizePanel(
    private val session: SessionService,
    style: ControllerStyle,
    parent: LinearLayout,
    prefix: String,
) {
    private val choices = RadioGroup(parent.context)
    private val glyph = PointerGlyph()
    private val preview =
        object : View(parent.context) {
                override fun onDraw(canvas: Canvas) {
                    val height = style.dp(session.pointerSize.referenceHeight).toFloat()
                    glyph.draw(
                        canvas,
                        (width - .72f * height) / 2,
                        (this.height - height) / 2,
                        height,
                    )
                }
            }
            .apply {
                tag = "$prefix-pointer-size-preview"
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                background = style.surface(42, 8, -1)
            }

    init {
        parent.addView(preview, LinearLayout.LayoutParams(-1, style.dp(56f)))
        parent.addView(choices)
        val sizes = PointerSize.entries
        sizes.forEachIndexed { index, size ->
            style.choice(choices, size.label, "$prefix-pointer-size-$index", FIRST_ID + index)
        }
        refresh()
        choices.setOnCheckedChangeListener { _, id ->
            sizes.getOrNull(id - FIRST_ID)?.let(session::setPointerSize)
        }
    }

    fun refresh() {
        choices.check(FIRST_ID + session.pointerSize.ordinal)
        preview.invalidate()
    }

    private companion object {
        const val FIRST_ID = 311
    }
}
