package dev.dexdroid

internal enum class PointerSize(val label: String, val referenceHeight: Float) {
    SMALL("Small", 16f),
    DEFAULT("Default", 20f),
    LARGE("Large", 28f);

    fun height(shortEdge: Int): Float = referenceHeight * shortEdge / 1080f

    companion object {
        fun fromPreference(value: String?): PointerSize =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
