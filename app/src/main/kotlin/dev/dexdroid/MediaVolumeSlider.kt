package dev.dexdroid

import android.content.Context
import android.view.MotionEvent
import android.widget.SeekBar

/** SeekBar's stop callback also fires on CANCEL. Only a handled UP can commit a touch. */
internal class MediaVolumeSlider(context: Context) : SeekBar(context) {
    var preview: (Int?) -> Unit = {}
    var commit: (MediaLevel, Int) -> Unit = { _, _ -> }
    private var displayed: MediaLevel? = null
    private var drag: MediaLevel? = null
    private var dispatching = false

    init {
        setOnSeekBarChangeListener(
            object : OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) {}

                override fun onStopTrackingTouch(bar: SeekBar) {}

                override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                    if (!user || !isEnabled) return
                    if (dispatching) {
                        drag?.let { preview(it.copy(value = value).percent) }
                    } else {
                        // Hardware keys and accessibility progress actions do not dispatch touch.
                        drag = null
                        displayed?.let { commit(it, value) }
                    }
                }
            }
        )
    }

    fun showLevel(level: MediaLevel?, editable: Boolean) {
        displayed = level
        isEnabled = editable && level?.muted == false
        if (!isEnabled || drag != level) drag = null
        if (drag == null) restore()
    }

    private fun restore() {
        val level = displayed
        min = 0
        max = level?.max ?: 100
        min = level?.min ?: 0
        progress = level?.value ?: 0
        preview(level?.percent)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) drag = displayed?.takeIf { isEnabled }
        val handled =
            try {
                dispatching = true
                super.dispatchTouchEvent(event)
            } finally {
                dispatching = false
            }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || !handled) {
            val start = drag
            drag = null
            val value = progress
            restore()
            if (
                action == MotionEvent.ACTION_UP &&
                    handled &&
                    isEnabled &&
                    start != null &&
                    start == displayed &&
                    value != start.value
            )
                commit(start, value)
        }
        return handled
    }

    override fun onDetachedFromWindow() {
        drag = null
        restore()
        super.onDetachedFromWindow()
    }
}
