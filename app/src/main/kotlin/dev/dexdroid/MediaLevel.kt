package dev.dexdroid

/** A readback belongs to one observed Android media route and volume range. */
internal data class MediaLevel(
    val port: Int,
    val type: Int,
    val min: Int,
    val max: Int,
    val value: Int,
    val muted: Boolean,
) {
    val percent
        get() = ((value - min) * 100 + (max - min) / 2) / (max - min)

    fun sameRoute(other: MediaLevel?) =
        other != null &&
            other.port == port &&
            other.type == type &&
            other.min == min &&
            other.max == max

    fun accepts(before: MediaLevel?, target: Int?) =
        this == before && (target == null || (!muted && target in min..max))

    fun confirmed(after: MediaLevel?, target: Int?) =
        sameRoute(after) &&
            after != null &&
            if (target == null) after.muted != muted
            else after.value == target && (!after.muted || target == min)

    companion object {
        const val MAX_DIM = 70

        fun alpha(percent: Int) = (percent.coerceIn(0, MAX_DIM) * 255 + 50) / 100
    }
}
