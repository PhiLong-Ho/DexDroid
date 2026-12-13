package dev.dexdroid

import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.view.*
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.*

/** Shared launcher mode/actions; each menu owns a session-scoped choice, never a display ID. */
class LauncherControls(
    private val session: SessionService?,
    context: Context?,
    pane: Int,
    val bound: Boolean = false,
) {
    private val style: ControllerStyle?
    private var choice: SessionService.AppSelection? = null
    private var modeOrigin: SessionService.AppSelection? = null
    private var modeWorkspace: SplitWorkspace? = null
    private var requestedMode: Int = 0
    private var modes: LayoutModeControls? = null
    private var changingMode: Boolean = false
    private var closed: Boolean = false
    private var lastMode: Int = -1
    private var lastCurrent: Boolean? = null
    private var revision: Int = 0
    private var changed: Runnable? = Runnable {}
    private var container: LinearLayout? = null

    init {
        style = ControllerStyle(context)
        choice = session!!.beginAppSelection(pane, false)
    }

    fun current(): Boolean {
        return !closed && session!!.currentAppSelection(choice)
    }

    fun close() {
        closed = true
        session!!.finishAppSelection(choice)
    }

    fun addModes(parent: LinearLayout) {
        container = parent
        if (!bound) modes = LayoutModeControls(parent, style!!, session!!, "launcher", ::mode)
    }

    fun title(): String =
        choice
            ?.let { it.workspace?.panePosition(it.pane) }
            ?.takeIf { bound }
            ?.let { position ->
                val label =
                    when (position) {
                        "Up" -> "upper"
                        "Down" -> "lower"
                        else -> position.lowercase(java.util.Locale.ROOT)
                    }
                "Open in $label pane"
            } ?: "Open on monitor"

    fun hint(): String =
        when {
            !current() && !changingMode -> "Destination changed. Reopen Apps."
            session!!.busy -> "Updating layout…"
            session.splitEnabled() && !bound -> "Choose a pane · Hold for a one-time orientation"
            else -> "Tap to launch · Hold for a one-time orientation"
        }

    fun onChanged(callback: Runnable?) {
        changed = callback
        refresh()
    }

    private fun mode(requested: Int) {
        if (bound || !current() || !session!!.shouldChangeLayoutMode(requested)) return
        revision++
        modeOrigin = choice
        requestedMode = requested
        session!!.finishAppSelection(choice)
        choice = null
        session.changeLayoutMode(requested)
        modeWorkspace = if (requested == 0) null else session!!.split
        changingMode = true
        refresh()
    }

    internal fun releasePreview() {
        holdPreview = false
        session!!.previewAppSelection(choice, false)
    }

    fun refresh() {
        if (closed) return
        var completed = false
        if (changingMode && !session!!.busy) {
            changingMode = false
            if (
                (session!!.split == modeWorkspace &&
                    session.layoutMode() == requestedMode &&
                    (session!!.split == null || session!!.split!!.state().maximized < 0))
            )
                choice = session!!.resumeAppSelection(modeOrigin)
            modeOrigin = null
            completed = true
        }
        val mode = session!!.layoutMode()
        modes?.refresh(current())
        if (mode != lastMode || completed || current() != lastCurrent) {
            lastMode = mode
            lastCurrent = current()
            changed!!.run()
            if (container != null) {
                container!!.requestLayout()
                container!!.invalidate()
            }
        }
    }

    private fun pane(position: Int): Int {
        return if (session!!.split == null) 0
        else session!!.split!!.state().paneAtPosition(position)
    }

    fun preview(position: Int, pressed: Boolean) {
        if (!current()) return
        if (pressed) holdPreview = false
        if (pressed && !bound && !session!!.busy && !session!!.awaitingConfirmation()) {
            choice = session!!.beginAppSelection(pane(position), false)
        }
        session!!.previewAppSelection(choice, pressed)
    }

    fun launch(app: ComponentName?, rotation: Int?, position: Int): Boolean {
        if (!current() || session!!.busy || session!!.awaitingConfirmation()) {
            session!!.report("App destination changed. Reopen Apps or wait for the display.")
            return false
        }
        // Accessibility/keyboard clicks also capture an explicit current spatial destination.
        holdPreview = false
        if (!bound && choice!!.pane != pane(position))
            choice = session!!.beginAppSelection(pane(position), false)
        return session!!.launchSelection(choice, app, rotation)
    }

    internal fun appRow(
        app: AppCatalog.Entry,
        orientation: String?,
        success: Runnable?,
        chooseOrientation: (AppCatalog.Entry, SessionService.AppSelection) -> Unit,
    ): View {
        val rowRevision = revision
        if (bound) {
            val label = DestinationButton(style!!.context, 0)
            label.setAllCaps(false)
            label.text =
                label.context.getString(R.string.launch_bound_app_row, app.name, orientation)
            label.setTag("app." + app.component!!.packageName)
            style.appCard(label, app.icon)
            label.isEnabled = current()
            label.contentDescription = "${app.name} · ${title()}"
            bindLaunch(label, app, 0, title(), rowRevision, success, chooseOrientation)
            return label
        }
        val label = style!!.label(app.name + "\n" + orientation, 14)
        style!!.appCard(label, app.icon)
        if (!session!!.splitEnabled()) {
            label.setTag("app." + app.component!!.getPackageName())
            return label
        }
        val row = LinearLayout(style!!.context)
        row.setTag("app." + app.component!!.getPackageName())
        row.setGravity(Gravity.CENTER_VERTICAL)
        style!!.surfaceOn(row, 18, 8, 40)
        style!!.paint(label) { setBackgroundColor(Color.TRANSPARENT) }
        label.setMaxLines(3)
        row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
        val vertical = session!!.split!!.state().vertical
        for (i in 0..1) {
            val position = i
            val target =
                if (vertical) (if (i == 0) "Up" else "Down") else (if (i == 0) "Left" else "Right")
            val button =
                style!!.button(row, target, {}, DestinationButton(style!!.context, position))
            bindLaunch(button, app, position, target, rowRevision, success, chooseOrientation)
            button.setTag("launch." + app.component!!.getPackageName() + "." + i)
            button.setContentDescription(
                "Open " + app.name + " " + target.lowercase(java.util.Locale.ROOT!!)
            )
            val lp = button.getLayoutParams() as LinearLayout.LayoutParams?
            lp!!.width = style!!.dp(56f)
            lp!!.height = style!!.dp(56f)
            lp!!.weight = 0f
        }
        return row
    }

    private fun bindLaunch(
        button: Button,
        app: AppCatalog.Entry,
        position: Int,
        target: String,
        rowRevision: Int,
        success: Runnable?,
        chooseOrientation: (AppCatalog.Entry, SessionService.AppSelection) -> Unit,
    ) {
        button.setOnClickListener {
            if (rowRevision == revision && launch(app.component, null, position)) success?.run()
        }
        fun openOrientations() {
            if (!button.isAttachedToWindow || rowRevision != revision || !current()) return
            val origin = choice ?: return
            val destination = if (bound) origin.pane else pane(position)
            // Android finishes long-click feedback on this window before we can replace it.
            button.post {
                if (
                    !button.isAttachedToWindow ||
                        rowRevision != revision ||
                        choice !== origin ||
                        !current() ||
                        session!!.busy ||
                        session.split?.paneChanging() == true ||
                        (!bound && pane(position) != destination)
                )
                    return@post
                if (!bound) choice = session.beginAppSelection(destination, false)
                choice?.let {
                    holdPreview = true
                    session.previewAppSelection(it, true)
                    chooseOrientation(app, it)
                }
            }
        }
        button.setOnLongClickListener {
            openOrientations()
            true
        }
        button.accessibilityDelegate =
            object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: AccessibilityNodeInfo,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.removeAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
                    info.addAction(
                        AccessibilityNodeInfo.AccessibilityAction(
                            AccessibilityNodeInfo.ACTION_LONG_CLICK,
                            "Choose launch orientation for " + app.name + " · " + target,
                        )
                    )
                }
            }
        button.setOnKeyListener { _, key, event ->
            if (
                (key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_DPAD_CENTER) &&
                    event.isShiftPressed
            ) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) openOrientations()
                true
            } else false
        }
    }

    private var holdPreview = false

    private inner class DestinationButton(context: Context?, private val position: Int) :
        Button(context) {
        private val rowRevision: Int
        private val ready: Boolean

        init {
            rowRevision = revision
            ready = true
        }

        public override fun setPressed(pressed: Boolean) {
            super.setPressed(pressed)
            if (ready && rowRevision == revision && (pressed || !isLongClickable || !holdPreview))
                preview(position, pressed)
        }
    }
}
