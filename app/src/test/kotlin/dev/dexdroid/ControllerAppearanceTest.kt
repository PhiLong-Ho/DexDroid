package dev.dexdroid

import android.content.res.Configuration
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerAppearanceTest {
    @Test
    fun followSystemDefaultsAndLegacyChoices() {
        val night = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
        val day = Configuration.UI_MODE_NIGHT_NO or Configuration.UI_MODE_TYPE_DESK
        for (mode in listOf(null, "retired", "SYSTEM")) {
            assertEquals(ControllerAppearance.LIGHT, ControllerAppearance.resolve(mode, day))
            assertEquals(ControllerAppearance.LIGHT, ControllerAppearance.resolve(mode, 0))
            assertEquals(ControllerAppearance.DIM, ControllerAppearance.resolve(mode, night))
        }
        for (theme in ControllerAppearance.entries) {
            assertEquals(theme, ControllerAppearance.resolve(theme.name, night))
            assertEquals(theme, ControllerAppearance.resolve(theme.name, day))
        }
        assertEquals(0xff121212.toInt(), ControllerAppearance.DARK.fill(18))
    }

    @Test
    fun publicPalettesAndUnavailablePreferences() {
        val night = Configuration.UI_MODE_NIGHT_YES
        assertEquals(
            listOf("Dark", "Dim dark", "Light"),
            ControllerAppearance.entries.map { it.title },
        )
        assertEquals(listOf("Dim dark", "Dark"), ControllerAppearance.nightChoices.map { it.title })
        assertEquals(null, ControllerAppearance.fromStored("SKADI"))
        assertEquals(ControllerAppearance.LIGHT, ControllerAppearance.resolve("SKADI", 0, "DARK"))
        assertEquals(
            ControllerAppearance.DARK,
            ControllerAppearance.resolve("SKADI", night, "DARK"),
        )
        assertEquals(
            ControllerAppearance.DIM,
            ControllerAppearance.resolve("SKADI", night, "SKADI"),
        )
        assertEquals(
            ControllerAppearance.LIGHT,
            ControllerAppearance.resolve("LIGHT", night, "SKADI"),
        )
    }

    @Test
    fun nightChoiceOnlyAffectsAutomaticDarkMode() {
        val night = Configuration.UI_MODE_NIGHT_YES
        val day = Configuration.UI_MODE_NIGHT_NO
        for (theme in listOf(ControllerAppearance.DIM, ControllerAppearance.DARK)) {
            assertEquals(theme, ControllerAppearance.resolve("SYSTEM", night, theme.name))
            assertEquals(
                ControllerAppearance.LIGHT,
                ControllerAppearance.resolve("SYSTEM", day, theme.name),
            )
            assertEquals(
                ControllerAppearance.DARK,
                ControllerAppearance.resolve("DARK", night, theme.name),
            )
        }
        for (invalid in listOf(null, "LIGHT", "SYSTEM", "removed")) {
            assertEquals(
                ControllerAppearance.DIM,
                ControllerAppearance.resolve("SYSTEM", night, invalid),
            )
        }
    }

    @Test
    fun alternativeThemesKeepTextAndSelectionReadable() {
        ControllerAppearance.entries
            .filter { it != ControllerAppearance.DARK }
            .forEach { theme ->
                listOf(8, 18, 20, 42).forEach { surface ->
                    assertTrue(contrast(theme.foreground, theme.fill(surface)) >= 4.5)
                    assertTrue(contrast(theme.secondary(), theme.fill(surface)) >= 4.5)
                    assertTrue(contrast(theme.accent, theme.fill(surface)) >= 3.0)
                }
                assertTrue(contrast(theme.onSelection, theme.fill(240)) >= 4.5)
            }
    }

    private fun contrast(first: Int, second: Int): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + .05) / (minOf(a, b) + .05)
    }

    private fun luminance(color: Int): Double =
        listOf(16 to .2126, 8 to .7152, 0 to .0722).sumOf { (shift, weight) ->
            val channel = ((color ushr shift) and 255) / 255.0
            weight * if (channel <= .04045) channel / 12.92 else ((channel + .055) / 1.055).pow(2.4)
        }
}
