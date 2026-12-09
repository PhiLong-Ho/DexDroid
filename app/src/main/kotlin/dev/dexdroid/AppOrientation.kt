package dev.dexdroid

/** Stable launch and saved-workspace values. Output rotation remains a separate setting. */
internal enum class AppOrientation(val code: Int, val label: String) {
    FOLLOW(-1, "Follow layout"),
    LANDSCAPE(0, "Landscape"),
    PORTRAIT(1, "Portrait"),
    LANDSCAPE_FLIPPED(2, "Landscape flipped"),
    PORTRAIT_FLIPPED(3, "Portrait flipped");

    val flipped: Boolean
        get() = code >= 2

    fun paneLabel(): String = if (this == FOLLOW) "Follow pane" else label

    fun singleRotation(baseWidth: Int, baseHeight: Int, fallback: Int): Int {
        if (this == FOLLOW) return fallback
        val quarterTurn = if ((code % 2 == 0) == (baseWidth >= baseHeight)) 0 else 1
        return quarterTurn + if (flipped) 2 else 0
    }

    companion object {
        fun fromCode(code: Int): AppOrientation? = entries.firstOrNull { it.code == code }
    }
}
