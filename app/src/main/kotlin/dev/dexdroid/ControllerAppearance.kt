package dev.dexdroid

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup

/** Colors belong to DexDroid chrome, independently of display and app settings. */
internal enum class ControllerAppearance(
    val title: String,
    val foreground: Int,
    val onSelection: Int,
    val ripple: Int,
    val accent: Int = foreground,
) {
    DARK("Dark", -1, 0xff000000.toInt(), gray(80)),
    DIM("Dim dark", 0xffe1e2e5.toInt(), 0xff222429.toInt(), 0xff565b63.toInt()),
    LIGHT("Light", 0xff24272b.toInt(), -1, 0xffcbd2db.toInt());

    fun fill(shade: Int): Int =
        when (this) {
            DARK -> gray(shade)
            DIM -> if (shade >= 200) foreground else rgb(shade + 20, shade + 21, shade + 25)
            LIGHT ->
                when {
                    shade >= 200 -> foreground
                    shade < 12 -> 0xffedf0f2.toInt()
                    shade < 20 -> -1
                    shade < 24 -> 0xfff6f7f9.toInt()
                    else -> 0xffe1e5ea.toInt()
                }
        }

    fun border(shade: Int): Int =
        when (this) {
            DARK -> gray(shade)
            DIM -> if (shade >= 45) 0xff737984.toInt() else rgb(shade + 35, shade + 38, shade + 43)
            LIGHT -> if (shade >= 45) 0xff727c89.toInt() else 0xff8b939e.toInt()
        }

    fun secondary(shade: Int = 155): Int =
        when (this) {
            DARK -> gray(shade)
            DIM -> 0xffb1b4ba.toInt()
            LIGHT -> 0xff565e68.toInt()
        }

    companion object {
        const val KEY = "controllerAppearance"
        const val NIGHT_KEY = "controllerNightAppearance"
        const val SYSTEM = "SYSTEM"
        val nightChoices = listOf(DIM, DARK)

        fun fromStored(value: String?): ControllerAppearance? =
            entries.firstOrNull { it.name == value }

        fun nightChoice(value: String?): ControllerAppearance =
            nightChoices.firstOrNull { it.name == value } ?: DIM

        fun resolve(value: String?, uiMode: Int, night: String? = null): ControllerAppearance =
            fromStored(value) ?: if (isNight(uiMode)) nightChoice(night) else LIGHT

        fun isNight(uiMode: Int): Boolean =
            (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        fun read(context: Context?): ControllerAppearance {
            val app = context?.applicationContext ?: return LIGHT
            val prefs = app.getSharedPreferences("desktop", Context.MODE_PRIVATE)
            return resolve(
                prefs.getString(KEY, null),
                app.resources.configuration.uiMode,
                prefs.getString(NIGHT_KEY, null),
            )
        }
    }
}

private fun gray(shade: Int): Int = rgb(shade, shade, shade)

private fun rgb(red: Int, green: Int, blue: Int): Int =
    (0xff shl 24) or (red shl 16) or (green shl 8) or blue

internal fun addAppearanceChoices(
    session: SessionService,
    style: ControllerStyle,
    body: LinearLayout,
    prefix: String,
): () -> Unit {
    val choices = RadioGroup(body.context)
    body.addView(choices)
    val themes = ControllerAppearance.entries
    val systemId = themes.size + 1
    style.choice(choices, "Follow system", "$prefix-appearance-system", systemId)
    themes.forEachIndexed { index, theme ->
        style.choice(choices, theme.title, "$prefix-appearance-$index", index + 1)
    }
    val nightSection =
        LinearLayout(body.context).apply {
            orientation = LinearLayout.VERTICAL
            tag = "$prefix-appearance-night"
        }
    body.addView(nightSection, LinearLayout.LayoutParams(-1, -2))
    style.readingHeading(nightSection, "When system is dark")
    val nights = RadioGroup(body.context)
    nightSection.addView(nights)
    val nightThemes = ControllerAppearance.nightChoices
    val firstNightId = systemId + 1
    nightThemes.forEachIndexed { index, theme ->
        style.choice(nights, theme.title, "$prefix-night-${theme.name}", firstNightId + index)
    }
    var updating = false
    val refresh = {
        updating = true
        val fixed = session.fixedAppearance()
        choices.check(fixed?.let { it.ordinal + 1 } ?: systemId)
        nightSection.visibility = if (fixed == null) View.VISIBLE else View.GONE
        val selected = nightThemes.indexOf(session.nightAppearance())
        nights.check(firstNightId + selected)
        updating = false
    }
    refresh()
    choices.setOnCheckedChangeListener { _, id ->
        if (!updating && id > 0) session.setAppearance(themes.getOrNull(id - 1))
    }
    nights.setOnCheckedChangeListener { _, id ->
        if (!updating) nightThemes.getOrNull(id - firstNightId)?.let(session::setNightAppearance)
    }
    return refresh
}
