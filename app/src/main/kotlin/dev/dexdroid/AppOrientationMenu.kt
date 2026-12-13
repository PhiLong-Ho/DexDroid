package dev.dexdroid

import android.content.ComponentName
import android.widget.LinearLayout
import android.widget.RadioGroup

internal data class PaneApp(
    val workspace: SplitWorkspace,
    val pane: Int,
    val component: ComponentName,
    val label: String,
    private val appOwnerGeneration: Long,
) {
    fun current(): Boolean =
        workspace.current() &&
            workspace.appOwnerGeneration(pane) == appOwnerGeneration &&
            workspace.visibleApp(pane)?.packageName == component.packageName
}

internal fun SessionService.paneApps(): List<PaneApp> {
    val workspace = split ?: return emptyList()
    val layout = workspace.state()
    return (0..1).mapNotNull { position ->
        val pane = layout.paneAtPosition(position)
        val component = workspace.visibleApp(pane) ?: return@mapNotNull null
        PaneApp(
            workspace,
            pane,
            component,
            workspace.panePosition(pane) + " · " + appCatalog?.label(component),
            workspace.appOwnerGeneration(pane),
        )
    }
}

internal fun orientationChoices(
    parent: LinearLayout,
    style: ControllerStyle,
    tag: String,
    followLabel: String,
    selected: AppOrientation? = null,
    onSelect: (AppOrientation) -> Unit,
) {
    val choices = RadioGroup(parent.context)
    parent.addView(choices, LinearLayout.LayoutParams(-1, -2))
    AppOrientation.entries.forEachIndexed { index, option ->
        val choice =
            style.choice(
                choices,
                if (option == AppOrientation.FOLLOW) followLabel else option.label,
                "$tag.${option.code}",
                index + 1,
            )
        choice.isChecked = option == selected
        // A checked option is also a valid explicit one-time choice.
        choice.setOnClickListener { onSelect(option) }
    }
}

internal fun monitorAngleChoices(
    parent: LinearLayout,
    style: ControllerStyle,
    labels: Array<out String?>,
    tag: String,
    selected: Int,
    launchOnTap: Boolean = false,
    onSelect: (Int) -> Unit,
) {
    val choices = RadioGroup(parent.context)
    parent.addView(choices)
    for (angle in 0..3) {
        val row = style.choice(choices, labels[angle], "$tag-$angle", 101 + angle)
        if (launchOnTap) row.setOnClickListener { onSelect(angle) }
    }
    choices.check(101 + selected)
    if (!launchOnTap) {
        choices.setOnCheckedChangeListener { _, checked ->
            if (checked in 101..104) onSelect(checked - 101)
        }
    }
}
