package dev.dexdroid

import kotlin.math.roundToInt

/** One native producer pixel per logical pixel inside the fitted app rectangle. */
internal data class PaneGeometry(val box: SplitLayout.Box, val flipped: Boolean) {
    fun point(x: Float, y: Float): Pair<Float, Float> =
        if (flipped) (box.x + box.width - .001f - x) to (box.y + box.height - .001f - y)
        else (x - box.x) to (y - box.y)

    companion object {
        fun fit(
            slot: SplitLayout.Box,
            orientation: AppOrientation,
            outputWidth: Int,
            outputHeight: Int,
        ): PaneGeometry {
            if (orientation == AppOrientation.FOLLOW) return PaneGeometry(slot, false)
            val landscape = orientation.code % 2 == 0
            if (slot.width != slot.height && (slot.width > slot.height) == landscape) {
                return PaneGeometry(slot, orientation.flipped)
            }
            val ratio =
                maxOf(outputWidth, outputHeight).toDouble() / minOf(outputWidth, outputHeight)
            val aspect = if (landscape) ratio else 1 / ratio
            val width = minOf(slot.width, (slot.height * aspect).roundToInt()).coerceAtLeast(1)
            val height = minOf(slot.height, (width / aspect).roundToInt()).coerceAtLeast(1)
            return PaneGeometry(
                SplitLayout.Box(
                    slot.x + (slot.width - width) / 2,
                    slot.y + (slot.height - height) / 2,
                    width,
                    height,
                ),
                orientation.flipped,
            )
        }
    }
}
