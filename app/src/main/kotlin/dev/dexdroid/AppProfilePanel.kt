package dev.dexdroid

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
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

internal class AppProfileEditor(
    private val session: SessionService,
    app: AppCatalog.Entry,
    private val surface: String,
) {
    private val pkg = requireNotNull(app.component).packageName
    val name = app.name
    private var orientation: AppOrientation? = null
    private var swipe: Boolean? = null
    private var speed: Float? = null

    private fun draft(): AppPreferences {
        val saved = session.appProfile(pkg)
        return saved.copy(
            orientation = orientation ?: saved.orientation,
            swipe = swipe ?: saved.swipe,
            speed = speed ?: saved.speed,
        )
    }

    fun summary(
        style: ControllerStyle,
        parent: LinearLayout,
        footer: LinearLayout,
        openOrientation: () -> Unit,
        openScrolling: () -> Unit,
        back: () -> Unit,
    ) {
        val profile = draft()
        fun row(title: String, detail: String, icon: Int, key: String, open: () -> Unit) {
            val line = style.settingRow(parent, icon)
            line.tag = "$surface-profile-$key"
            val labels =
                LinearLayout(parent.context).apply { this.orientation = LinearLayout.VERTICAL }
            labels.addView(style.label(title, 14))
            labels.addView(style.readingLabel(detail, 12))
            line.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            style.settingChevron(line)
            line.setOnClickListener { open() }
        }
        row(
            "Launch orientation",
            profile.orientation?.label
                ?: profile.legacyRotation?.let { "Previous Single angle · ${it * 90}°" }
                ?: "Follow layout",
            R.drawable.ic_rotation,
            "orientation-open",
            openOrientation,
        )
        row(
            "Phone scrolling",
            ScrollOptions.summary(profile),
            R.drawable.ic_scroll,
            "scroll-open",
            openScrolling,
        )
        val actions = LinearLayout(parent.context)
        footer.addView(actions, LinearLayout.LayoutParams(-1, -2))
        style
            .button(
                actions,
                "Save app settings",
                {
                    session.saveAppProfile(pkg, orientation, swipe, speed)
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

    fun orientations(style: ControllerStyle, parent: LinearLayout, back: () -> Unit) {
        val profile = draft()
        parent.addView(style.readingLabel(name, 12))
        if (profile.orientation == null && profile.legacyRotation != null) {
            parent.addView(
                style.readingLabel(
                    "Using the saved Single angle until you choose a launch orientation.",
                    12,
                )
            )
        }
        orientationChoices(
            parent,
            style,
            "$surface-profile-orientation",
            "Follow layout",
            profile.orientation ?: AppOrientation.FOLLOW.takeIf { profile.legacyRotation == null },
        ) { selected ->
            orientation = selected
            back()
        }
        if (session.currentAppOrientation(pkg) != null) {
            style
                .button(
                    parent,
                    "Use current orientation",
                    {
                        val live = session.currentAppOrientation(pkg)
                        if (live == null)
                            session.report("This app is no longer running on the monitor")
                        else {
                            orientation = live
                            back()
                        }
                    },
                )
                .tag = "$surface-profile-use-current"
        }
    }

    fun scrolling(style: ControllerStyle, parent: LinearLayout) {
        parent.addView(style.readingLabel(name, 12))
        parent.addView(style.readingLabel("Applies after saving app settings", 12))
        ScrollOptions(style, parent, "$surface-profile-scroll", { swipe = it }, { speed = it })
            .show(draft())
    }
}
