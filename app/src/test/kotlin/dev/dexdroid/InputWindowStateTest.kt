package dev.dexdroid

import org.junit.Assert.*
import org.junit.Test

open class InputWindowStateTest {
    private fun window(display: Int, uid: Int): String {
        return ("  Display: " +
            display +
            "\n" +
            "      0: name='app', displayId=" +
            display +
            ", paused=false, visible=true, flags=0x81810100, type=0x00000001, frame=[0,0][948,1200], touchableRegion=[0,0][948,1200], ownerUid=" +
            uid +
            "\n")
    }

    @Test
    open fun requiresOwnedTouchableWindowOnExactDisplay() {
        assertTrue(InputWindowState.ready(window(12, 10234), 12, 10234, false))
        assertFalse(InputWindowState.ready(window(13, 10234), 12, 10234, false))
        assertFalse(InputWindowState.ready(window(12, 1000), 12, 10234, false))
        assertFalse(InputWindowState.ready(window(12, 10235), 12, 10234, false))
        assertFalse(InputWindowState.ready(window(12, 10234), 0, 10234, false))
    }

    @Test
    fun singleTouchJoinsNativeReadinessToExactWindowOwner() {
        val name = "Window{a1 mode=0 rootTaskId=42 u0 Custom, visible=true, title's}"
        val dispatcher = window(12, 10234).replace("name='app'", "name='$name'")
        val owner =
            """
              Window #9 $name:
                mDisplayId=12 rootTaskId=42
                mOwnerUid=10234 showForAllUsers=false
                mActivityRecord=ActivityRecord{bd1 u0 app.example/.ExampleActivity t42}
        """
                .trimIndent()
                .prependIndent("  ")
        fun ready(input: String?, windows: String?) =
            InputWindowState.hasTaskWindow(
                windows,
                InputWindowState.touchWindows(input, 12, 10234),
                12,
                42,
                "app.example/app.example.ExampleActivity",
                "app.example/.ExampleActivity",
                10234,
            )
        assertTrue(ready(dispatcher, owner))
        assertTrue(
            ready(dispatcher, owner.replace("/.ExampleActivity", "/app.example.ExampleActivity"))
        )
        assertFalse(ready(dispatcher, owner.replace("t42}", "t43}")))
        assertFalse(ready(dispatcher, owner.replace("/.ExampleActivity", "/.SiblingActivity")))
        assertFalse(ready(dispatcher, owner.replace("{a1", "{b2")))
        assertFalse(ready(dispatcher, owner.replace("mDisplayId=12", "mDisplayId=13")))
        assertFalse(ready(dispatcher, owner.replace("mOwnerUid=10234", "mOwnerUid=10235")))
        assertFalse(ready(dispatcher, owner + "\n" + owner.replace("#9", "#10")))
        assertFalse(ready(dispatcher, owner + "\n*** SERVICE 'window' DUMP TIMEOUT ***"))
        assertFalse(
            ready(
                dispatcher.replace("paused=false, visible=true", "paused=false, visible=false"),
                owner,
            )
        )
        assertFalse(ready(dispatcher.replace("ownerUid=10234", "ownerUid=10235"), owner))
        assertFalse(
            ready(
                dispatcher + dispatcher.lineSequence().elementAt(1).replace("0: name", "1: name"),
                owner,
            )
        )
        assertFalse(ready(dispatcher + "\n*** SERVICE 'input' DUMP TIMEOUT ***", owner))
        assertFalse(ready(null, owner))
    }

    @Test
    open fun rejectsStaleLetterboxHiddenPausedAndEmptyWindows() {
        val valid = window(12, 10234)
        for (invalid in
            arrayOf<String?>(
                window(12, 1000),
                valid.replace("visible=true", "visible=false"),
                valid.replace("paused=false", "paused=true"),
                valid.replace("0x81810100", "0x81810110"),
                valid.replace("touchableRegion=[0,0][948,1200]", "touchableRegion=<empty>"),
                valid.replace("frame=[0,0][948,1200]", "frame=[0,0][0,1200]"),
                "",
            )) assertFalse(invalid, InputWindowState.ready(invalid, 12, 10234, false))
    }

    @Test
    open fun initialKeyboardReadinessRequiresTargetDisplayFocus() {
        val valid = window(12, 10234)
        assertFalse(InputWindowState.ready(valid, 12, 10234, true))
        assertFalse(
            InputWindowState.ready(
                ("  FocusedWindows:\n    displayId=13, name='app'\n  TouchStates: <no displays touched>\n" +
                    valid),
                12,
                10234,
                true,
            )
        )
        assertTrue(
            InputWindowState.ready(
                ("  FocusedWindows:\n    displayId=12, name='app'\n  TouchStates: <no displays touched>\n" +
                    valid),
                12,
                10234,
                true,
            )
        )
    }

    @Test
    open fun supportsSystemUidAppButRejectsSystemLetterbox() {
        val app = window(12, 1000)
        assertTrue(InputWindowState.ready(app, 12, 1000, false))
        assertFalse(
            InputWindowState.ready(
                app.replace("type=0x00000001", "type=0x000007e6"),
                12,
                1000,
                false,
            )
        )
    }
}
