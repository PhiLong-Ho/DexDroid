package dev.dexdroid

import android.content.SharedPreferences

internal data class AppPreferences(
    val orientation: AppOrientation?,
    val legacyRotation: Int?,
    val swipe: Boolean,
    val speed: Float,
) {
    companion object {
        fun read(prefs: SharedPreferences, pkg: String): AppPreferences {
            val reader = pkg == "eu.kanade.tachiyomi"
            return AppPreferences(
                AppOrientation.fromCode(prefs.getInt("appOrientation.$pkg", Int.MIN_VALUE)),
                prefs.getInt("app.$pkg", -1).takeIf { it in 0..3 },
                prefs.getBoolean(
                    "swipeScroll.$pkg",
                    reader || prefs.getBoolean("swipeScroll", false),
                ),
                prefs.getFloat("scrollSpeed.$pkg", if (reader) .2f else .5f),
            )
        }

        fun save(
            prefs: SharedPreferences,
            pkg: String,
            orientation: AppOrientation?,
            swipe: Boolean?,
            speed: Float?,
        ) {
            val edit = prefs.edit()
            swipe?.let { edit.putBoolean("swipeScroll.$pkg", it) }
            speed?.let { edit.putFloat("scrollSpeed.$pkg", it) }
            orientation?.let { edit.putInt("appOrientation.$pkg", it.code).remove("app.$pkg") }
            edit.apply()
        }

        fun reset(prefs: SharedPreferences, pkg: String) {
            prefs
                .edit()
                .remove("appOrientation.$pkg")
                .remove("app.$pkg")
                .remove("swipeScroll.$pkg")
                .remove("scrollSpeed.$pkg")
                .apply()
        }
    }
}
