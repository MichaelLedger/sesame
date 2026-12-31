package dev.sesame

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

internal const val FeedShade = .73f
internal const val GalleryShade = .7f
private const val Rows = 5
private const val Columns = 11

// Sample a small grid inside the label, mapped through the image's centered crop or fit.
internal fun labelColor(
    image: IntSize,
    frame: IntSize,
    label: IntRect,
    fit: Boolean,
    galleryPadding: Int? = null,
    pixel: (Int, Int) -> Int
): Color {
    if (image.width <= 0 || image.height <= 0 || frame.width <= 0 || frame.height <= 0 ||
        label.width <= 0 || label.height <= 0) return Color.White
    val sx = frame.width.toFloat() / image.width
    val sy = frame.height.toFloat() / image.height
    val scale = if (fit) minOf(sx, sy) else maxOf(sx, sy)
    val left = (frame.width - image.width * scale) / 2
    val top = (frame.height - image.height * scale) / 2
    var light = 0
    for (row in 0 until Rows) {
        val y = label.top + (row + .5f) * label.height / Rows
        val sourceY = (y - top) / scale
        if (sourceY < 0 || sourceY >= image.height) continue // Black letterbox bars.
        val alpha = if (galleryPadding != null) {
            val height = label.height + 2 * galleryPadding
            GalleryShade * (1f - (frame.height - y) / height)
        } else {
            // The last third of the feed fades from transparent to black.
            FeedShade * (3f * y / frame.height - 2f).coerceIn(0f, 1f)
        }
        val shade = Color.Black.copy(alpha = alpha)
        for (column in 0 until Columns) {
            val x = label.left + (column + .5f) * label.width / Columns
            val sourceX = (x - left) / scale
            if (sourceX < 0 || sourceX >= image.width) continue
            val background = shade.compositeOver(Color(pixel(sourceX.toInt(), sourceY.toInt())))
            // Black and white have equal contrast at relative luminance sqrt(.0525) - .05.
            if (background.luminance() > .17913f) light++
        }
    }
    return if (light > Rows * Columns / 2) Color.Black else Color.White
}
