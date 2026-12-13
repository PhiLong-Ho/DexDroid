package dev.dexdroid

import android.widget.*

/** Shared, offline instructions. No browser launch or configuration changes. */
internal class ProtectedScreenGuide {
    companion object {
        @JvmField val TITLE: String = "Protected screen help"
        @JvmField
        val TEXT: String? =
            ("Why the screen is blank\n" +
                "Android can block protected windows. A blank screen alone does not confirm protection. Detection does not identify private browsing.\n\n" +
                "Privacy consequence\n" +
                "This optional Chrome setting allows incognito screenshots and thumbnails throughout Chrome.\n\n" +
                "Optional Chrome workaround\n" +
                "1. On the phone, open chrome://flags/#incognito-screenshot in a regular tab.\n" +
                "2. Set Incognito Screenshot to Enabled and tap Relaunch.\n" +
                "3. Reopen Chrome through DexDroid and try a new incognito tab.\n\n" +
                "Undo\n" +
                "Set the flag to Default and tap Relaunch. The flag may be unavailable and the workaround is not guaranteed.")

        @JvmStatic
        fun add(style: ControllerStyle, parent: LinearLayout, prefix: String?) {
            val text = style.readingLabel(TEXT)
            val content = android.text.SpannableString(TEXT)
            for (heading in
                listOf(
                    "Why the screen is blank",
                    "Optional Chrome workaround",
                    "Privacy consequence",
                    "Undo",
                )) {
                val start = content.toString().indexOf(heading)
                if (start < 0) continue
                content.setSpan(
                    android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    start,
                    start + heading.length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                content.setSpan(
                    android.text.style.AbsoluteSizeSpan(16, true),
                    start,
                    start + heading.length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
            text.text = content
            style.readingSpacing(text)
            text.setTag(prefix!! + "-protected-guide")
            text.setTextIsSelectable(true)
            parent.addView(text)
        }
    }
}
