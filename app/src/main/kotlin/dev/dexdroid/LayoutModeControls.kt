package dev.dexdroid

import android.widget.LinearLayout

/** Shared renderer for the immediate workspace modes. Does not own app selection. */
internal class LayoutModeControls(
    parent: LinearLayout,
    private val style: ControllerStyle,
    private val session: SessionService,
    tag: String,
    onMode: (Int) -> Unit,
) {
    private val row =
        LinearLayout(style.context).apply {
            this.tag = "$tag-modes"
            parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    private val buttons =
        listOf("Single", "Left/right", "Up/down").mapIndexed { index, name ->
            style.button(row, name, { onMode(index) }).apply {
                this.tag = "$tag-mode-$index"
                layoutParams.height = style.dp(48f)
                style.paint(this) { paintMode(this, isSelected) }
            }
        }

    private fun paintMode(button: android.widget.Button, selected: Boolean) {
        val palette = style.appearance
        button.setTextColor(if (selected) palette.onSelection else palette.foreground)
        button.background = style.ripple(style.surface(if (selected) 240 else 20, 10, 45))
    }

    fun refresh(enabled: Boolean) {
        val mode = session.layoutMode()
        val available = enabled && session.layoutModeAvailable()
        for ((index, button) in buttons.withIndex()) {
            val checked = mode == index
            if (button.isSelected != checked) paintMode(button, checked)
            button.isSelected = checked
            button.contentDescription = if (checked) "${button.text}, selected" else button.text
            button.isEnabled = available
        }
    }
}

internal fun SessionService.layoutMode(): Int =
    split?.state()?.let { if (it.vertical) 2 else 1 } ?: 0

internal fun SessionService.layoutModeAvailable(): Boolean =
    id >= 0 && !busy && !awaitingConfirmation() && split?.paneChanging() != true

internal fun SessionService.shouldChangeLayoutMode(mode: Int): Boolean =
    layoutModeAvailable() && (layoutMode() != mode || (split?.state()?.maximized ?: -1) >= 0)

internal fun SessionService.changeLayoutMode(mode: Int) {
    if (!shouldChangeLayoutMode(mode)) return
    val workspace = split
    if (mode == 0) workspace?.end()
    else if (workspace == null) enableSplit(mode == 2) else workspace.direction(mode == 2)
}
