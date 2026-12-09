package dev.dexdroid

import java.util.regex.*

/** Android 11 input-dispatcher evidence, independent of Activity/task visibility. */
object InputWindowState {

    private val displayHeader = Regex("(?m)^  Display: (\\d+)[ \t]*\\r?$")
    private val dispatcherWindow = Regex("""\s*\d+: name='(Window\{.+\})', (displayId=\d+, .+)""")
    private val windowBoundary = Regex("(?m)^  Window #\\d+ [^\\r\\n]*\\r?$")
    private val windowHeader = Regex("  Window #\\d+ (Window\\{[^\\r\\n]+\\}):\\r?")
    private val ownerDisplay = Regex("(?m)^    mDisplayId=(\\d+)\\b")
    private val ownerUid = Regex("(?m)^    mOwnerUid=(\\d+)\\b")
    private val ownerActivity =
        Regex("""(?m)^    mActivityRecord=ActivityRecord\{[a-f0-9]+ u\d+ (\S+) t(\d+)\}\r?$""")
    private val uidField = Pattern.compile("\\bownerUid=(\\d+)\\b")
    private val typeField = Pattern.compile("\\btype=0x([0-9a-fA-F]+)\\b")
    private val flagsField = Pattern.compile("\\bflags=0x([0-9a-fA-F]+)\\b")
    private val frameField =
        Pattern.compile("\\bframe=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]")

    private fun complete(report: String?): Boolean =
        report != null && !report.contains("DUMP TIMEOUT") && !report.contains("Permission Denial")

    /** Opaque window names join the dumps; a title does not establish ownership or eligibility. */
    fun touchWindows(report: String?, display: Int, uid: Int): Set<String> {
        if (!complete(report) || display <= 0 || uid < 1000) return emptySet()
        val text = checkNotNull(report)
        val headers = displayHeader.findAll(text).toList()
        val index = headers.indexOfFirst { it.groupValues[1] == display.toString() }
        if (index < 0 || headers.count { it.groupValues[1] == display.toString() } != 1)
            return emptySet()
        val start = headers[index].range.last + 1
        val end = headers.getOrNull(index + 1)?.range?.first ?: text.length
        val rows =
            text
                .substring(start, end)
                .lineSequence()
                .mapNotNull(dispatcherWindow::matchEntire)
                .toList()
        val counts = rows.groupingBy { it.groupValues[1] }.eachCount()
        return rows
            .filter {
                val fields = it.groupValues[2]
                counts[it.groupValues[1]] == 1 &&
                    fields.startsWith("displayId=$display, ") &&
                    fields.contains(", paused=false,") &&
                    fields.contains(", visible=true,") &&
                    eligible(fields, uid)
            }
            .mapTo(mutableSetOf()) { it.groupValues[1] }
    }

    fun hasTaskWindow(
        report: String?,
        names: Set<String>,
        display: Int,
        task: Int,
        component: String,
        shortComponent: String,
        uid: Int,
    ): Boolean {
        if (names.isEmpty() || !complete(report)) return false
        val text = checkNotNull(report)
        val headers = windowBoundary.findAll(text).toList()
        val identities = headers.map { windowHeader.matchEntire(it.value)?.groupValues?.get(1) }
        val counts = identities.groupingBy { it }.eachCount()
        return headers.withIndex().any { (index, header) ->
            val name = identities[index] ?: return@any false
            if (name !in names || counts[name] != 1) return@any false
            val block =
                text.substring(
                    header.range.last + 1,
                    headers.getOrNull(index + 1)?.range?.first ?: text.length,
                )
            val owner = ownerActivity.findAll(block).singleOrNull() ?: return@any false
            ownerDisplay.findAll(block).singleOrNull()?.groupValues?.get(1) == display.toString() &&
                ownerUid.findAll(block).singleOrNull()?.groupValues?.get(1) == uid.toString() &&
                owner.groupValues[2] == task.toString() &&
                (owner.groupValues[1] == component || owner.groupValues[1] == shortComponent)
        }
    }

    private fun eligible(fields: String, uid: Int): Boolean {
        val owner = uidField.matcher(fields)
        var actual = -1
        while (owner.find()) actual = Integer.parseInt(owner.group(1)!!)
        if (actual != uid || fields.contains("touchableRegion=<empty>")) return false
        val type = typeField.matcher(fields)
        if (!type.find() || java.lang.Long.parseLong(type.group(1)!!, 16) !in 1L..1999L)
            return false
        val flags = flagsField.matcher(fields)
        if (!flags.find() || (java.lang.Long.parseLong(flags.group(1)!!, 16) and 16) != 0L)
            return false
        val frame = frameField.matcher(fields)
        return frame.find() &&
            Integer.parseInt(frame.group(3)!!) > Integer.parseInt(frame.group(1)!!) &&
            Integer.parseInt(frame.group(4)!!) > Integer.parseInt(frame.group(2)!!)
    }

    @JvmStatic
    fun ready(report: String?, display: Int, uid: Int, keyboard: Boolean): Boolean {
        if (display <= 0 || uid < 1000) return false
        val sections =
            report!!
                .split(("(?m)^  Display: ").toRegex())
                .dropLastWhile({ it.isEmpty() })
                .toTypedArray()
        var window = false
        for (section in sections) {
            val end = section!!.indexOf('\n')
            if (
                end < 0 ||
                    section!!.substring(0, end).trim({ it <= ' ' }) != Integer.toString(display)
            )
                continue
            for (line in
                section!!.split(("\n").toRegex()).dropLastWhile({ it.isEmpty() }).toTypedArray()) {
                if (
                    (!line!!.contains("name=") ||
                        !line!!.contains("visible=true") ||
                        line!!.contains("paused=true"))
                )
                    continue
                if (eligible(line, uid)) window = true
            }
        }
        if (!window || !keyboard) return window
        val start = report!!.indexOf("  FocusedWindows:")
        val end = report!!.indexOf("  TouchStates:", start)
        return (start >= 0 &&
            end > start &&
            Pattern.compile("(?m)^\\s*displayId=" + display + ", name=")
                .matcher(report!!.substring(start, end))
                .find())
    }
}
