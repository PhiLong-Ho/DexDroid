package dev.dexdroid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneGeometryTest {
    @Test
    fun fitsUprightAndFlippedContentWithinEitherSplitDirection() {
        for (vertical in listOf(false, true)) for (rotation in 0..3) {
            val width = if (rotation % 2 == 0) 1920 else 1200
            val height = if (rotation % 2 == 0) 1200 else 1920
            val layout =
                SplitLayout().apply {
                    enabled = true
                    this.vertical = vertical
                    ratio = .35f
                }
            for (orientation in AppOrientation.entries) {
                layout.setOrientation(0, orientation)
                val slot = layout.pane(0, width, height, 2)
                val fit = layout.geometry(0, width, height, 2)
                val box = fit.box
                assertTrue(slot.contains(box.x.toFloat(), box.y.toFloat()))
                assertTrue(
                    slot.contains(
                        (box.x + box.width - 1).toFloat(),
                        (box.y + box.height - 1).toFloat(),
                    )
                )
                assertTrue(kotlin.math.abs(slot.width - box.width - 2 * (box.x - slot.x)) <= 1)
                assertTrue(kotlin.math.abs(slot.height - box.height - 2 * (box.y - slot.y)) <= 1)
                val (x, y) = fit.point(box.x + 24f, box.y + 35f)
                assertEquals(if (orientation.flipped) box.width - 24.001f else 24f, x, .001f)
                assertEquals(if (orientation.flipped) box.height - 35.001f else 35f, y, .001f)
                val matching =
                    slot.width != slot.height &&
                        (slot.width > slot.height) == (orientation.code % 2 == 0)
                if (orientation == AppOrientation.FOLLOW || matching) {
                    assertEquals(slot.x, box.x)
                    assertEquals(slot.y, box.y)
                    assertEquals(slot.width, box.width)
                    assertEquals(slot.height, box.height)
                } else {
                    assertEquals(orientation.code % 2 == 0, box.width > box.height)
                    assertEquals(
                        if (box.width > box.height) 1.6f else .625f,
                        box.width.toFloat() / box.height,
                        .01f,
                    )
                    assertTrue(box.width < slot.width || box.height < slot.height)
                }
                assertEquals(AppOrientation.FOLLOW, layout.orientation(1))
            }
        }
    }

    @Test
    fun halfPanesFillWhenTheirShapeMatchesAndSquareStillFits() {
        val layout = SplitLayout().apply { enabled = true }
        for (pane in 0..1) {
            layout.setOrientation(pane, AppOrientation.PORTRAIT_FLIPPED)
            val slot = layout.pane(pane, 1921, 1200, 4)
            val geometry = layout.geometry(pane, 1921, 1200, 4)
            assertEquals(slot.width, geometry.box.width)
            assertEquals(slot.height, geometry.box.height)
            assertEquals(slot.x, geometry.box.x)
            assertTrue(geometry.flipped)
        }
        val square = SplitLayout.Box(8, 9, 100, 100)
        val portrait = PaneGeometry.fit(square, AppOrientation.PORTRAIT, 1920, 1200)
        assertTrue(portrait.box.width < square.width)
        assertEquals(square.height, portrait.box.height)
    }

    @Test
    fun paneChoiceStaysWithLogicalAppAndDoesNotBecomeASingleLayoutChoice() {
        val start =
            SplitLayout().apply {
                enabled = true
                setOrientation(0, AppOrientation.PORTRAIT_FLIPPED)
                setOrientation(1, AppOrientation.LANDSCAPE)
            }
        val swapped = start.copy().apply { this.swapped = true }
        assertEquals(AppOrientation.LANDSCAPE, swapped.orientation(swapped.paneAtPosition(0)))
        assertEquals(
            AppOrientation.PORTRAIT_FLIPPED,
            swapped.orientation(swapped.paneAtPosition(1)),
        )
        swapped.maximized = 1
        assertEquals(1920, swapped.geometry(1, 1920, 1200, 2).box.width)
        assertFalse(swapped.geometry(1, 1920, 1200, 2).flipped)
        assertEquals(0, swapped.pane(0, 1920, 1200, 2).width)
        swapped.enabled = false
        assertEquals(AppOrientation.FOLLOW, swapped.orientation(0))
    }

    @Test
    fun semanticSingleOrientationUsesOutputShapeAndKeepsFollowFallback() {
        assertEquals(1, AppOrientation.PORTRAIT.singleRotation(1920, 1200, 0))
        assertEquals(0, AppOrientation.PORTRAIT.singleRotation(1200, 1920, 0))
        assertEquals(2, AppOrientation.LANDSCAPE_FLIPPED.singleRotation(1920, 1200, 0))
        assertEquals(3, AppOrientation.LANDSCAPE_FLIPPED.singleRotation(1200, 1920, 0))
        assertEquals(3, AppOrientation.FOLLOW.singleRotation(1920, 1200, 3))
    }
}
