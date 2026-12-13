package dev.dexdroid

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Handler

/**
 * Main-thread state. Only attached panels observe it, with at most one read and one queued edit.
 */
internal class SessionLevels(
    private val context: Context,
    private val main: Handler,
    private val audio: SessionAudio,
) {
    private val observers = mutableSetOf<() -> Unit>()
    private var working = false
    @Volatile private var epoch = 0L

    private data class Edit(val from: MediaLevel, val target: Int?)

    private var queued: Edit? = null
    var current: MediaLevel? = null
        private set

    var message = ""
        private set

    var pending = false
        private set

    private val poll =
        object : Runnable {
            override fun run() {
                if (observers.isEmpty()) return
                if (!working) submit(null)
                main.postDelayed(this, 1000)
            }
        }

    fun observe(observer: () -> Unit) {
        if (observers.add(observer) && observers.size == 1) poll.run()
        observer()
    }

    fun detach(observer: () -> Unit) {
        observers.remove(observer)
        if (observers.isEmpty()) {
            main.removeCallbacks(poll)
            current = null
            message = ""
        }
    }

    fun publish() {
        observers.toList().forEach { it() }
    }

    fun invalidate() {
        epoch++
        queued = null
        pending = false
        current = null
        message = ""
        publish()
    }

    // Null target toggles mute explicitly against the observed state.
    fun change(from: MediaLevel, target: Int?) {
        if (pending || !from.accepts(current, target) || audio.state.pending) {
            publish()
            return
        }
        pending = true
        message = ""
        val edit = Edit(from, target)
        if (working) queued = edit else submit(edit)
        publish()
    }

    private fun submit(edit: Edit?) {
        val ticket = epoch
        working =
            audio.submitLevel {
                val result =
                    try {
                        val manager = context.getSystemService(AudioManager::class.java)
                        val before = read(manager)
                        if (
                            edit != null &&
                                edit.from.accepts(before, edit.target) &&
                                ticket == epoch
                        ) {
                            if (edit.target == null) {
                                val direction =
                                    if (edit.from.muted) AudioManager.ADJUST_UNMUTE
                                    else AudioManager.ADJUST_MUTE
                                manager.adjustStreamVolume(STREAM, direction, 0)
                            } else manager.setStreamVolume(STREAM, edit.target, 0)
                            read(manager)
                        } else before
                    } catch (_: RuntimeException) {
                        null
                    }
                main.post {
                    working = false
                    if (epoch == ticket) {
                        val changed = current != result
                        if (edit != null) {
                            pending = false
                            message =
                                if (edit.from.confirmed(result, edit.target)) ""
                                else "Volume change unconfirmed. Check Android sound settings."
                        } else if (changed) message = ""
                        current = if (observers.isEmpty()) null else result
                        if (changed || edit != null) publish()
                    }
                    queued?.let {
                        queued = null
                        submit(it)
                    }
                }
            }
        if (!working) {
            current = null
            pending = false
            if (edit != null) message = "Output changing. Try again."
            publish()
        }
    }

    private fun read(manager: AudioManager): MediaLevel? {
        if (
            Build.VERSION.SDK_INT < 33 ||
                manager.isVolumeFixed ||
                manager.mode != AudioManager.MODE_NORMAL
        )
            return null
        val attributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        val device = manager.getAudioDevicesForAttributes(attributes).singleOrNull() ?: return null
        val min = manager.getStreamMinVolume(STREAM)
        val max = manager.getStreamMaxVolume(STREAM)
        val value = manager.getStreamVolume(STREAM)
        if (max <= min || value !in min..max) return null
        return MediaLevel(device.id, device.type, min, max, value, manager.isStreamMute(STREAM))
    }

    companion object {
        private const val STREAM = AudioManager.STREAM_MUSIC
    }
}
