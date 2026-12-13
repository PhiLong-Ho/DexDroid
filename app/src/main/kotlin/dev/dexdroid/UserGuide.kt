package dev.dexdroid

import android.widget.LinearLayout

/** One static offline guide; both surfaces render the same ordered content and passive sketches. */
internal class UserGuide {
    private sealed interface Block {
        data class Paragraph(val text: String) : Block

        data class Items(val text: List<String>, val numbered: Boolean = false) : Block

        data class Diagram(val kind: GuideDiagram.Kind) : Block
    }

    private data class Topic(val title: String, val icon: Int, val blocks: List<Block>)

    companion object {
        private fun paragraph(text: String) = Block.Paragraph(text)

        private fun bullets(vararg text: String) = Block.Items(text.toList())

        private fun steps(vararg text: String) = Block.Items(text.toList(), true)

        private fun diagram(kind: GuideDiagram.Kind) = Block.Diagram(kind)

        private val topics =
            listOf(
                Topic(
                    "Phone screen off",
                    R.drawable.ic_phone_screen_off,
                    listOf(
                        steps(
                            "In Settings → Display, enable Show phone screen button.",
                            "With the desktop ready and phone unlocked, tap the phone-screen icon.",
                            "To restore it, tap Turn phone screen on in monitor Controls.",
                        ),
                        paragraph(
                            "The physical Power button can lock the phone. If restoration is unconfirmed, use Turn phone screen on again."
                        ),
                    ),
                ),
                Topic(
                    "Start the desktop",
                    R.drawable.ic_play,
                    listOf(
                        steps(
                            "Connect a video-capable monitor.",
                            "Start Shizuku and authorize DexDroid.",
                            "Open DexDroid to connect.",
                        ),
                        paragraph(
                            "After a reboot, start Shizuku again, even if pairing is remembered."
                        ),
                    ),
                ),
                Topic(
                    "Apps and split view",
                    R.drawable.ic_layout,
                    listOf(
                        diagram(GuideDiagram.Kind.SPLIT),
                        bullets(
                            "Open Apps, choose a layout, then tap an app or its pane button. Single keeps the first pane.",
                            "Hold a launch button for a one-time angle. To rotate a running app in Split, choose it in Rotate.",
                            "Use Layout to resize, swap or go fullscreen. Expand status if a launch fails.",
                        ),
                    ),
                ),
                Topic(
                    "Workspace shortcut",
                    R.drawable.ic_save,
                    listOf(
                        steps(
                            "Arrange your apps and open Settings → Workspace shortcut.",
                            "Save the current workspace or update the saved one.",
                            "Tap Restore workspace to replace the current arrangement.",
                        ),
                        bullets(
                            "Add to phone Home screen pins a shortcut. If it is missing, check the launcher's shortcut permission.",
                            "Saved workspaces include apps, layout and rotation. App pages and unsaved content are excluded.",
                        ),
                    ),
                ),
                Topic(
                    "Phone touchpad",
                    R.drawable.ic_touchpad,
                    listOf(
                        diagram(GuideDiagram.Kind.TOUCHPAD),
                        paragraph(
                            "The pointer hides after five idle seconds. Moving or touching the pad wakes it."
                        ),
                    ),
                ),
                Topic(
                    "Monitor and keyboard",
                    R.drawable.ic_navigation,
                    listOf(
                        diagram(GuideDiagram.Kind.NAVIGATION),
                        bullets(
                            "Swipe inward from the labeled edges, starting inside system bars.",
                            "In Settings → Display, turn off edge navigation to use the Apps and Controls taskbar.",
                            "Monitor search uses its own keys. Hardware keys go to the focused pane.",
                        ),
                    ),
                ),
                Topic(
                    "Rotation and scrolling",
                    R.drawable.ic_rotation,
                    listOf(
                        diagram(GuideDiagram.Kind.ROTATION),
                        bullets(
                            "Open Rotate to turn the desktop independently of the phone.",
                            "Open Scroll for swipe, wheel and speed. In Split, point at a pane before scrolling.",
                            "Open Settings → App settings to save or reset launch orientation and scrolling for any installed app.",
                        ),
                    ),
                ),
                Topic(
                    "Display and profiles",
                    R.drawable.ic_display,
                    listOf(
                        bullets(
                            "Resolution and DPI change the desktop size. Fit preserves proportions.",
                            "Tap Keep within 15 seconds to confirm a preview.",
                            "Monitor profiles remember settings for a recognized display.",
                        )
                    ),
                ),
                Topic(
                    "Background and status",
                    R.drawable.ic_background,
                    listOf(
                        bullets(
                            "Tap monitor status for details. Use the separate Start or Stop action to control the desktop.",
                            "Background operation lets the desktop continue while the controller is away.",
                        )
                    ),
                ),
                Topic(
                    "Device capabilities",
                    R.drawable.ic_display,
                    listOf(
                        paragraph(
                            "Open Settings → Device capabilities and tap Refresh to check this setup."
                        ),
                        bullets(
                            "Available means prerequisites were found. Confirmed this session applies only to the named operation.",
                            "An input or audio report does not prove an app responded or played sound.",
                        ),
                    ),
                ),
                Topic(
                    "Display & Audio",
                    R.drawable.ic_levels,
                    listOf(
                        paragraph(
                            "Open Levels to dim the monitor until Stop. Volume and mute change Android media and stay after Stop."
                        ),
                        paragraph(
                            "Choose a phone-wide output for this session. System default releases it. If release fails, check Android sound settings."
                        ),
                    ),
                ),
                Topic(
                    "Android keyboard on monitor",
                    R.drawable.ic_keyboard,
                    listOf(
                        steps(
                            "In Settings → Input, enable Android keyboard on monitor.",
                            "If the setting applies on the next start, finish your work, then Stop and Start.",
                            "Tap a text field in your app.",
                        ),
                        paragraph(
                            "Availability varies on Android 12+. Android 11 keeps its existing routing. Placement does not prove typing works."
                        ),
                    ),
                ),
                Topic(
                    "Shizuku and banking apps",
                    R.drawable.ic_setup,
                    listOf(
                        bullets(
                            "Use Settings → Shizuku setup for pairing, permissions and startup after a reboot.",
                            "Settings → Turn off Developer Mode stops the desktop and disables debugging. Ordinary Stop leaves debugging as it was.",
                            "Check the result on the phone. Your bank may still restrict access.",
                        )
                    ),
                ),
                Topic(
                    "Menus and troubleshooting",
                    R.drawable.ic_info,
                    listOf(
                        bullets(
                            "Up returns one level. X closes the menu. Back hides the keyboard first.",
                            "Use Search settings to find a control. Set colors under Appearance.",
                            "Use Diagnostic log to check an error. For a blank app, open Protected screen help.",
                        )
                    ),
                ),
            )

        @JvmStatic
        fun add(style: ControllerStyle?, body: LinearLayout?) {
            val theme = requireNotNull(style)
            val parent = requireNotNull(body)
            topics.forEachIndexed { index, topic ->
                val section =
                    LinearLayout(parent.context).apply {
                        orientation = LinearLayout.VERTICAL
                        tag = "guide-section-$index"
                        setPadding(theme.dp(12f), 0, theme.dp(12f), theme.dp(12f))
                    }
                theme.surfaceOn(section, 18, 8, 40)
                parent.addView(
                    section,
                    LinearLayout.LayoutParams(-1, -2).apply {
                        setMargins(0, theme.dp(6f), 0, theme.dp(6f))
                    },
                )
                theme.readingHeading(section, topic.title, topic.icon).tag = "guide-heading-$index"
                topic.blocks.forEach { block ->
                    when (block) {
                        is Block.Paragraph -> theme.paragraph(section, block.text)
                        is Block.Items -> theme.instructionList(section, block.text, block.numbered)
                        is Block.Diagram -> section.addView(GuideDiagram(theme, block.kind))
                    }
                }
            }
        }
    }
}
