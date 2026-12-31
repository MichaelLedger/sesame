package dev.sesame

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelContrastTest {
    private val frame = IntSize(100, 100)
    private val title = IntRect(5, 70, 45, 80)

    @Test fun samplesUnderTheLabelInsteadOfTheEntirePhoto() {
        val split = { x: Int, _: Int -> if (x < 50) -1 else 0xff000000.toInt() }
        assertEquals(Color.Black, labelColor(frame, frame, title, false, pixel = split))
        assertEquals(Color.White, labelColor(frame, frame, IntRect(55, 70, 95, 80), false, pixel = split))
    }

    @Test fun handlesCenteredCropAndBlackFitBars() {
        val wide = IntSize(200, 100)
        val center = { x: Int, _: Int -> if (x in 50..149) -1 else 0xff000000.toInt() }
        assertEquals(Color.Black, labelColor(wide, frame, title, false, pixel = center))
        assertEquals(Color.White, labelColor(wide, frame, title, true) { _, _ -> -1 })
    }

    @Test fun switchesForBrightAndDarkFeedCaptionsAtTheSamePosition() {
        val screen = IntSize(1440, 3120)
        val caption = IntRect(56, 2510, 706, 2710)
        assertEquals(Color.Black, labelColor(screen, screen, caption, false) { _, _ -> 0xffeeeeee.toInt() })
        assertEquals(Color.White, labelColor(screen, screen, caption, false) { _, _ -> 0xff333333.toInt() })
    }

    @Test fun accountsForShadingAndIgnoresIsolatedHighlights() {
        assertEquals(Color.White, labelColor(frame, frame, IntRect(5, 90, 45, 100), false) { _, _ -> -1 })
        val tile = IntRect(12, 68, 70, 88)
        assertEquals(Color.Black, labelColor(frame, frame, tile, false, 12) { _, _ -> -1 })
        assertEquals(Color.White, labelColor(frame, frame, tile, false, 12) { x, _ -> if (x < 20) -1 else 0xff111111.toInt() })
    }
}
