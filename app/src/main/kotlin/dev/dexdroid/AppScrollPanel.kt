package dev.dexdroid

import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup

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
    private val mode = RadioGroup(parent.context)
    private val speed = RadioGroup(parent.context)
    private val savedLabel = parent.context.getString(R.string.scroll_saved_for_app, app.orEmpty())
    private val speeds = floatArrayOf(.2f, .5f, 1f)
    private var refreshing = false

    init {
        status.setTextColor(Color.LTGRAY)
        status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        status.tag = "$tag-scroll-target"
        parent.addView(status)
        if (target != null) {
            parent.addView(style.label("MODE", 12))
            parent.addView(mode)
            style.choice(mode, "Swipe · Touchscreen drag", "$tag-swipe", 201)
            style.choice(mode, "Wheel · Mouse scrolling", "$tag-wheel", 202)
            mode.setOnCheckedChangeListener { _, id ->
                if (!refreshing && id in 201..202) session.editScrollMode(target, id == 201)
                if (!refreshing) refresh()
            }
            parent.addView(style.label("SPEED", 12))
            parent.addView(speed)
            listOf("Slow · 20%", "Normal · 50%", "Fast · 100%").forEachIndexed { i, label ->
                style.choice(speed, label, "$tag-speed-$i", 211 + i)
            }
            speed.setOnCheckedChangeListener { _, id ->
                if (!refreshing && id in 211..213) session.editScrollSpeed(target, speeds[id - 211])
                if (!refreshing) refresh()
            }
        }
        refresh()
    }

    fun refresh() {
        if (refreshing) return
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
        val profile = session.appProfile(owner.pkg)
        refreshing = true
        try {
            mode.check(if (profile.swipe) 201 else 202)
            speed.check(if (profile.speed < .35f) 211 else if (profile.speed < .75f) 212 else 213)
            for (group in listOf(mode, speed)) {
                for (i in 0 until group.childCount) group.getChildAt(i).isEnabled = enabled
            }
        } finally {
            refreshing = false
        }
    }
}
