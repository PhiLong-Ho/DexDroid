package dev.dexdroid

import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup

internal class ScrollOptions(
    style: ControllerStyle,
    parent: LinearLayout,
    tag: String,
    editMode: (Boolean) -> Unit,
    editSpeed: (Float) -> Unit,
) {
    private val mode = RadioGroup(parent.context)
    private val speed = RadioGroup(parent.context)
    private var refreshing = false

    init {
        style.readingHeading(parent, "Mode")
        parent.addView(mode)
        style.choice(mode, "Swipe · Touchscreen drag", "$tag-swipe", 201)
        style.choice(mode, "Wheel · Mouse scrolling", "$tag-wheel", 202)
        mode.setOnCheckedChangeListener { _, id ->
            if (!refreshing && id in 201..202) editMode(id == 201)
        }
        style.readingHeading(parent, "Speed")
        parent.addView(speed)
        speedLabels.forEachIndexed { i, label ->
            style.choice(speed, label, "$tag-speed-$i", 211 + i)
        }
        speed.setOnCheckedChangeListener { _, id ->
            if (!refreshing && id in 211..213) editSpeed(speeds[id - 211])
        }
    }

    fun show(profile: AppPreferences, enabled: Boolean = true) {
        refreshing = true
        try {
            mode.check(if (profile.swipe) 201 else 202)
            speed.check(211 + speedIndex(profile.speed))
            for (group in listOf(mode, speed)) {
                for (i in 0 until group.childCount) group.getChildAt(i).isEnabled = enabled
            }
        } finally {
            refreshing = false
        }
    }

    companion object {
        private val speeds = floatArrayOf(.2f, .5f, 1f)
        private val speedLabels = listOf("Slow · 20%", "Normal · 50%", "Fast · 100%")

        private fun speedIndex(value: Float) = if (value < .35f) 0 else if (value < .75f) 1 else 2

        fun summary(profile: AppPreferences): String =
            (if (profile.swipe) "Swipe" else "Wheel") +
                " · " +
                speedLabels[speedIndex(profile.speed)]
    }
}

/** The same saved scrolling controls and ownership checks on both screens. */
internal class AppScrollPanel(
    private val session: SessionService,
    style: ControllerStyle,
    parent: LinearLayout,
    tag: String,
    private val target: SessionService.ScrollEditorTarget?,
    app: String?,
) {
    private val status = style.label("", 12)
    private val savedLabel = parent.context.getString(R.string.scroll_saved_for_app, app.orEmpty())
    private val options: ScrollOptions?

    init {
        style.muted(status, 204)
        status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        status.tag = "$tag-scroll-target"
        parent.addView(status)
        options =
            target?.let { owner ->
                ScrollOptions(
                    style,
                    parent,
                    tag,
                    {
                        session.editScrollMode(owner, it)
                        refresh()
                    },
                    {
                        session.editScrollSpeed(owner, it)
                        refresh()
                    },
                )
            }
        refresh()
    }

    fun refresh() {
        val owner =
            target
                ?: run {
                    status.setText(R.string.scroll_no_app)
                    return
                }
        val valid = session.scrollEditorTarget() == owner
        val enabled = valid && session.canEditScroll(owner)
        val label =
            if (valid) savedLabel else status.context.getString(R.string.scroll_target_changed)
        if (status.text != label) status.text = label
        options?.show(session.appProfile(owner.pkg), enabled)
    }
}
