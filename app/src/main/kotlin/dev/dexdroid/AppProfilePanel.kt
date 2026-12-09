package dev.dexdroid

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RadioGroup
import java.util.Locale

internal class AppProfilePicker(
    catalog: AppCatalog,
    style: ControllerStyle,
    parent: LinearLayout,
    private val search: EditText,
    surface: String,
    selected: (AppCatalog.Entry) -> Unit,
) : AutoCloseable {
    private var entries = emptyList<AppCatalog.Entry>()
    private var filtered = emptyList<AppCatalog.Entry>()
    val list = ListView(parent.context)
    private val adapter =
        object : BaseAdapter() {
            override fun getCount() = filtered.size

            override fun getItem(position: Int) = filtered[position]

            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, group: ViewGroup?): View {
                val app = getItem(position)
                return style.label(app.name, 14).apply {
                    style.appCard(this, app.icon)
                    tag = "$surface-profile-app.${app.component?.packageName}"
                }
            }
        }
    private val watcher =
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) =
                Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) =
                filter(s)

            override fun afterTextChanged(s: Editable?) = Unit
        }
    private val cleanup: Runnable

    init {
        style.search(search)
        search.tag = "$surface-app-profile-search"
        search.hint = "Search installed apps"
        parent.addView(search, LinearLayout.LayoutParams(-1, -2))
        val status = style.CatalogStatus("$surface-app-profile-loading")
        parent.addView(status)
        style.appList(list)
        list.tag = "$surface-app-profile-list"
        parent.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> selected(adapter.getItem(position)) }
        search.addTextChangedListener(watcher)
        cleanup =
            catalog.observe { state ->
                if (state != null) {
                    status.update(state, Runnable(catalog::invalidate))
                    val position = list.onSaveInstanceState()
                    entries =
                        state.apps.orEmpty().filterNotNull().distinctBy {
                            it.component?.packageName
                        }
                    filter(search.text)
                    list.onRestoreInstanceState(position)
                }
            }
    }

    private fun filter(value: CharSequence?) {
        val query = value.toString().trim().lowercase(Locale.ROOT)
        filtered =
            entries.filter {
                it.name.orEmpty().lowercase(Locale.ROOT).contains(query) ||
                    it.component?.packageName.orEmpty().lowercase(Locale.ROOT).contains(query)
            }
        adapter.notifyDataSetChanged()
    }

    override fun close() {
        cleanup.run()
        search.removeTextChangedListener(watcher)
    }
}

internal fun appProfileEditor(
    session: SessionService,
    style: ControllerStyle,
    parent: LinearLayout,
    footer: LinearLayout,
    app: AppCatalog.Entry,
    surface: String,
    back: () -> Unit,
) {
    val pkg = app.component?.packageName ?: return
    var draft = session.appProfile(pkg)
    parent.addView(style.label(pkg, 12))
    val orientationBlock =
        LinearLayout(parent.context).apply { orientation = LinearLayout.VERTICAL }
    parent.addView(orientationBlock)
    fun drawOrientations() {
        orientationBlock.removeAllViews()
        orientationBlock.addView(style.label("Launch orientation", 16))
        if (draft.orientation == null && draft.legacyRotation != null)
            orientationBlock.addView(
                style.label(
                    "Using the previous Single orientation until you choose a launch orientation.",
                    12,
                )
            )
        orientationChoices(
            orientationBlock,
            style,
            "$surface-profile-orientation",
            "Follow layout",
            draft.orientation ?: AppOrientation.FOLLOW.takeIf { draft.legacyRotation == null },
        ) {
            draft = draft.copy(orientation = it)
        }
    }
    drawOrientations()
    if (session.currentAppOrientation(pkg) != null) {
        style
            .button(
                parent,
                "Use current orientation",
                {
                    val orientation = session.currentAppOrientation(pkg)
                    if (orientation == null)
                        session.report("This app is no longer running on the monitor")
                    else {
                        draft = draft.copy(orientation = orientation)
                        drawOrientations()
                    }
                },
            )
            .tag = "$surface-profile-use-current"
    }
    val modes = RadioGroup(parent.context)
    style.choice(modes, "Swipe", "$surface-profile-scroll-swipe", 101)
    style.choice(modes, "Wheel", "$surface-profile-scroll-wheel", 102)
    modes.check(if (draft.swipe) 101 else 102)
    modes.setOnCheckedChangeListener { _, id -> draft = draft.copy(swipe = id == 101) }
    parent.addView(style.label("Scrolling", 16))
    parent.addView(modes)
    val speeds = RadioGroup(parent.context)
    val values = listOf(.2f, .5f, 1f)
    listOf("Slow", "Normal", "Fast").forEachIndexed { index, label ->
        style.choice(speeds, label, "$surface-profile-speed-$index", 201 + index)
    }
    speeds.check(if (draft.speed < .35f) 201 else if (draft.speed < .75f) 202 else 203)
    speeds.setOnCheckedChangeListener { _, id -> draft = draft.copy(speed = values[id - 201]) }
    parent.addView(speeds)
    val actions = LinearLayout(parent.context)
    footer.addView(actions, LinearLayout.LayoutParams(-1, -2))
    style
        .button(
            actions,
            "Save app settings",
            {
                session.saveAppProfile(pkg, draft)
                back()
            },
        )
        .tag = "$surface-profile-save"
    style
        .button(
            actions,
            "Reset saved",
            {
                session.resetAppProfile(pkg)
                back()
            },
        )
        .tag = "$surface-profile-reset"
}
