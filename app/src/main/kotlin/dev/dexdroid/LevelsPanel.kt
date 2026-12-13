package dev.dexdroid

import android.content.res.ColorStateList
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar

/** Dimming is live. A media drag commits once on release. */
internal class LevelsPanel(
    private val session: SessionService,
    private val style: ControllerStyle,
    parent: LinearLayout,
    private val prefix: String,
) {
    private val levels = session.levels
    private val changed: () -> Unit = { refresh() }
    private var shown: MediaLevel? = null
    private var drag: MediaLevel? = null
    private var dragging = false
    private val dim = Row(parent, "dim", "Monitor dimming", "Reset") { session.dimMonitor(0) }
    private val volume =
        Row(parent, "volume", "Media volume", "Mute") { shown?.let { levels.change(it, null) } }
    private val note = style.readingLabel("")

    init {
        dim.slider.max = MediaLevel.MAX_DIM
        dim.slider.setOnSeekBarChangeListener(
            object : Listener() {
                override fun onProgressChanged(bar: SeekBar, progress: Int, user: Boolean) {
                    if (user) session.dimMonitor(progress)
                }
            }
        )
        volume.slider.setOnSeekBarChangeListener(
            object : Listener() {
                override fun onStartTrackingTouch(bar: SeekBar) {
                    dragging = true
                    drag = shown
                }

                override fun onProgressChanged(bar: SeekBar, progress: Int, user: Boolean) {
                    if (!user) return
                    if (!dragging) shown?.let { levels.change(it, progress) }
                    else drag?.let { volume.value(it.copy(value = progress).percent) }
                }

                override fun onStopTrackingTouch(bar: SeekBar) {
                    val start = drag
                    drag = null
                    dragging = false
                    if (start != null && start == shown && bar.progress != start.value)
                        levels.change(start, bar.progress)
                    refresh()
                }
            }
        )
        note.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        parent.addView(note)
        style.paragraph(
            parent,
            "Dimming resets on Stop. Media volume also changes on your phone and stays after Stop.",
        )
        parent.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = levels.observe(changed)

                override fun onViewDetachedFromWindow(v: View) {
                    drag = null
                    dragging = false
                    levels.detach(changed)
                }
            }
        )
        if (parent.isAttachedToWindow) levels.observe(changed)
    }

    fun refresh() {
        val active = session.id >= 0
        dim.slider.isEnabled = active
        dim.slider.progress = session.monitorDimming
        dim.value(session.monitorDimming)
        dim.button.isEnabled = active && session.monitorDimming != 0
        val snapshot = levels.current
        val enabled = active && snapshot != null && !levels.pending && !session.audioState().pending
        if (dragging && (!enabled || drag != snapshot)) drag = null
        shown = snapshot
        if (drag == null) {
            volume.slider.min = 0
            volume.slider.max = snapshot?.max ?: 100
            volume.slider.min = snapshot?.min ?: 0
            volume.slider.progress = snapshot?.value ?: 0
            volume.value(snapshot?.percent)
        }
        volume.slider.isEnabled = enabled && snapshot?.muted == false
        volume.button.isEnabled = enabled
        volume.button.text = if (snapshot?.muted == true) "Unmute" else "Mute"
        val message =
            when {
                !active -> "Start the desktop to adjust levels."
                levels.pending -> "Changing volume..."
                levels.message.isNotEmpty() -> levels.message
                snapshot == null -> "Media volume unavailable here. Use Android volume keys."
                else -> ""
            }
        if (note.text.toString() != message) note.text = message
        note.visibility = if (message.isEmpty()) View.GONE else View.VISIBLE
    }

    private abstract class Listener : SeekBar.OnSeekBarChangeListener {
        override fun onStartTrackingTouch(bar: SeekBar) {}

        override fun onStopTrackingTouch(bar: SeekBar) {}
    }

    private inner class Row(
        parent: LinearLayout,
        key: String,
        val title: String,
        action: String,
        onAction: Runnable,
    ) {
        private val row =
            LinearLayout(parent.context).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        private val track =
            LinearLayout(parent.context).apply { orientation = LinearLayout.VERTICAL }
        private val label = style.readingLabel(title)
        val slider = SeekBar(parent.context)
        val button: android.widget.Button

        init {
            parent.addView(row, LinearLayout.LayoutParams(-1, -2))
            row.addView(track, LinearLayout.LayoutParams(0, -2, 1f))
            track.addView(label)
            track.addView(slider, LinearLayout.LayoutParams(-1, style.dp(48f)))
            slider.tag = "$prefix-$key"
            slider.contentDescription = title
            style.paint(slider) {
                val tint = ColorStateList.valueOf(style.appearance.foreground)
                thumbTintList = tint
                progressTintList = tint
                progressBackgroundTintList = ColorStateList.valueOf(style.appearance.secondary(80))
            }
            button = style.button(row, action, onAction)
            button.layoutParams = LinearLayout.LayoutParams(style.dp(84f), style.dp(48f))
            button.tag = "$prefix-$key-action"
        }

        fun value(percent: Int?) {
            val value = percent?.let { "$it%" } ?: "Unavailable"
            val text = "$title  $value"
            if (label.text.toString() != text) {
                label.text = text
                slider.stateDescription = value
            }
        }
    }
}
