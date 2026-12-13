package dev.dexdroid

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.view.Display
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Shared one-time setup. The service owns snapshots and restoration; views own no launch state. */
internal class WorkspaceShortcutPanel(
    private val session: SessionService,
    private val style: ControllerStyle,
    parent: LinearLayout,
    private val prefix: String,
) {
    private val current = style.readingLabel("")
    private val saved = style.readingLabel("")
    private val status = style.readingLabel("")
    private val saveTitle = style.label("Save current workspace", 14)
    private val save: View
    private val restore: View
    private val pin: View
    private val clear: View

    init {
        status.tag = "$prefix-workspace-status"
        style.readingSpacing(status)
        status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        parent.addView(status)
        style.readingHeading(parent, "Current workspace", R.drawable.ic_layout)
        current.tag = "$prefix-workspace-current"
        style.readingSpacing(current)
        parent.addView(current)
        save = action(parent, saveTitle, "", "save") { session.workspaceShortcut.save() }
        style.readingHeading(parent, "Saved workspace", R.drawable.ic_save)
        saved.tag = "$prefix-workspace-saved"
        style.readingSpacing(saved)
        parent.addView(saved)
        val warning =
            style.paragraph(
                parent,
                "Restoring replaces the current apps and layout, including empty panes.",
            )
        warning.tag = "$prefix-workspace-warning"
        restore =
            action(parent, style.label("Restore workspace", 14), "", "restore") {
                val owner = session.workspaceShortcut
                if (owner.saved != null && !owner.busy) owner.request()
            }
        pin =
            action(parent, style.label("Add to phone Home screen", 14), "", "pin") {
                val context = parent.context
                if (prefix == "phone" && context is Activity) session.workspaceShortcut.pin(context)
                else
                    try {
                        context.startActivity(
                            Intent(context, WorkspaceShortcutActivity::class.java)
                                .setAction(WorkspaceShortcut.PIN)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            ActivityOptions.makeBasic()
                                .setLaunchDisplayId(Display.DEFAULT_DISPLAY)
                                .toBundle(),
                        )
                    } catch (_: RuntimeException) {
                        session.workspaceShortcut.pinOpenFailed()
                    }
            }
        clear =
            action(
                parent,
                style.label("Clear saved workspace", 14),
                "Keeps the current workspace",
                "clear",
            ) {
                session.workspaceShortcut.clear()
            }
        refresh()
    }

    private fun action(
        parent: LinearLayout,
        title: TextView,
        detail: String,
        key: String,
        run: () -> Unit,
    ): View {
        val icon =
            when (key) {
                "save" -> R.drawable.ic_save
                "restore" -> R.drawable.ic_layout
                "pin" -> R.drawable.ic_apps
                else -> R.drawable.ic_reset
            }
        val row = style.settingRow(parent, icon)
        row.tag = "$prefix-workspace-$key"
        row.isFocusable = true
        val labels = LinearLayout(parent.context).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(title)
        if (detail.isNotEmpty()) labels.addView(style.readingLabel(detail, 12))
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        row.setOnClickListener { run() }
        return row
    }

    private fun text(view: TextView, value: String) {
        if (view.text.toString() != value) view.text = value
    }

    private fun enabled(view: View, value: Boolean) {
        view.isEnabled = value
        view.alpha = if (value) 1f else .5f
    }

    fun refresh() {
        val owner = session.workspaceShortcut
        val snapshot = session.workspaceSnapshot()
        text(
            current,
            snapshot?.let { owner.currentSummary(it, compact = true) }
                ?: "Open an app and wait for the workspace to settle before saving.",
        )
        text(
            saved,
            owner.saved?.let { owner.currentSummary(it, compact = true) } ?: "No workspace saved",
        )
        text(
            saveTitle,
            if (owner.saved == null) "Save current workspace" else "Update saved workspace",
        )
        save.contentDescription = saveTitle.text
        restore.contentDescription = "Restore workspace. Replaces the current monitor arrangement."
        pin.contentDescription = "Add to phone Home screen"
        clear.contentDescription = "Clear saved workspace"
        enabled(save, snapshot != null && !owner.busy)
        enabled(restore, owner.saved != null && !owner.busy)
        enabled(pin, owner.saved != null && !owner.busy)
        enabled(clear, owner.saved != null || owner.active)
        text(status, owner.message)
        status.visibility = if (owner.message.isBlank()) View.GONE else View.VISIBLE
    }
}
