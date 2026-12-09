package dev.dexdroid

import android.view.MotionEvent

/** Copies the active pointer set after this event, excluding a pointer that just lifted. */
internal fun MotionEvent.remainingMonitorContacts(): MotionEvent? {
    val action = actionMasked
    if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) return null
    if (action != MotionEvent.ACTION_POINTER_UP) return MotionEvent.obtainNoHistory(this)

    val count = pointerCount - 1
    val properties = Array(count) { MotionEvent.PointerProperties() }
    val coordinates = Array(count) { MotionEvent.PointerCoords() }
    var out = 0
    for (index in 0 until pointerCount) {
        if (index == actionIndex) continue
        getPointerProperties(index, properties[out])
        getPointerCoords(index, coordinates[out])
        out++
    }
    return MotionEvent.obtain(
        downTime,
        eventTime,
        MotionEvent.ACTION_MOVE,
        count,
        properties,
        coordinates,
        metaState,
        buttonState,
        xPrecision,
        yPrecision,
        deviceId,
        edgeFlags,
        source,
        flags,
    )
}
