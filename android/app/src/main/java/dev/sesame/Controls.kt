package dev.sesame

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException

val Gold = Color(0xFFFFDB67)

@Composable
fun PhotoImage(path: String, alt: String?, scale: ContentScale, displayed: MutableState<ImageBitmap?>? = null) {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(path) { mutableStateOf(false) }
    var attempt by remember(path) { mutableIntStateOf(0) }
    LaunchedEffect(path, attempt) {
        failed = false
        try {
            bitmap = Library.image(path).asImageBitmap()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        }
    }
    if (displayed != null) {
        DisposableEffect(displayed, bitmap) {
            displayed.value = bitmap
            onDispose { displayed.value = null }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null) Image(image, alt, Modifier.fillMaxSize(), contentScale = scale)
        else if (failed && alt != null) TextButton(onClick = { attempt++ }) { Text("Retry photo") }
        else if (!failed) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun CircleAction(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    IconButton(onClick, Modifier.size(48.dp).background(Color.Black.copy(alpha = .32f), CircleShape)
        .border(1.dp, Color.White.copy(alpha = .25f), CircleShape)
        .semantics { contentDescription = label }) {
        content()
    }
}

@Composable
fun Header(savedOnly: Boolean, canBrowse: Boolean, select: (Boolean) -> Unit,
           show: () -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.offset((-8).dp, (-4).dp).rotate(-29f).size(10.dp, 22.dp).background(Gold, CircleShape))
            Box(Modifier.offset(7.dp, (-7).dp).rotate(30f).size(10.dp, 20.dp).background(Gold, CircleShape))
            Box(Modifier.offset(6.dp, 8.dp).rotate(61f).size(10.dp, 21.dp).background(Gold, CircleShape))
        }
        Spacer(Modifier.weight(1f))
        for (saved in listOf(false, true)) {
            val active = savedOnly == saved
            Column(Modifier.semantics { selected = active }.clickable { select(saved) }
                .padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (saved) "Saved" else "Discover", Modifier.padding(vertical = 12.dp),
                    color = Color.White.copy(alpha = if (active) 1f else .78f),
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.size(26.dp, 3.dp).background(if (active) Gold else Color.Transparent, CircleShape))
            }
        }
        Spacer(Modifier.weight(1f))
        if (canBrowse) CircleAction("Gallery", show) {
            Canvas(Modifier.size(22.dp)) {
                for (x in listOf(.08f, .58f)) for (y in listOf(.08f, .58f)) {
                    drawRoundRect(Color.White, Offset(size.width * x, size.height * y),
                        Size(size.width * .34f, size.height * .34f), CornerRadius(2.dp.toPx()),
                        style = Stroke(1.6.dp.toPx()))
                }
            }
        } else Spacer(Modifier.size(48.dp))
    }
}

@Composable
fun Caption(photo: Photo, image: ImageBitmap?, frame: IntSize, saved: Boolean, fit: Boolean,
            changeFit: () -> Unit, toggle: () -> Unit) {
    var bounds by remember { mutableStateOf(IntRect.Zero) }
    val color = remember(image, frame, bounds, fit) {
        if (image == null) Color.White else labelColor(
            IntSize(image.width, image.height), frame, bounds, fit, pixel = image.asAndroidBitmap()::getPixel
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).wrapContentWidth(Alignment.Start).onGloballyPositioned {
            bounds = IntRect(it.positionInRoot().round(), it.size)
        }) {
            Text(photo.title, color = color, fontSize = 29.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, Modifier.size(16.dp), tint = color)
                Text(photo.location, Modifier.padding(start = 4.dp), color = color, fontSize = 14.sp)
            }
        }
        CircleAction(if (fit) "Fill screen" else "Fit entire photo", changeFit) {
            Canvas(Modifier.size(22.dp)) {
                val s = size.width
                for (side in listOf(1f, -1f)) {
                    val start = if (fit) .40f else .10f
                    val end = .50f - start
                    val tip = center - Offset(s * start, s * start) * side
                    val delta = (start - end) * side * s
                    drawLine(Color.White, tip, tip + Offset(delta, delta), 2.dp.toPx())
                    drawLine(Color.White, tip, tip + Offset(delta, 0f), 2.dp.toPx())
                    drawLine(Color.White, tip, tip + Offset(0f, delta), 2.dp.toPx())
                }
            }
        }
        CircleAction(if (saved) "Remove from Saved" else "Save photo", toggle) {
            Icon(if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null,
                tint = if (saved) Gold else Color.White)
        }
    }
}

@Composable
fun Filmstrip(photos: List<Photo>, active: Int, jump: (Int) -> Unit) {
    val list = rememberLazyListState()
    LaunchedEffect(active, photos.size) {
        list.scrollToItem(active, -list.layoutInfo.viewportSize.width / 2 + 24)
    }
    LazyRow(Modifier.padding(top = 14.dp), state = list, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
            val border = if (index == active) Color.White else Color.Transparent
            Box(Modifier.size(48.dp, 60.dp).border(2.dp, border, RoundedCornerShape(11.dp))
                .semantics { contentDescription = photo.title; selected = index == active }
                .clickable { jump(index) }.padding(4.dp).clip(RoundedCornerShape(8.dp))) {
                PhotoImage(photo.thumbnail, null, ContentScale.Crop)
            }
        }
    }
}

@Composable
fun Gallery(photos: List<Photo>, active: Int, jump: (Int) -> Unit, close: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFF17181C)).safeDrawingPadding().padding(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Gallery", Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.headlineSmall)
            CircleAction("Close gallery", close) { Icon(Icons.Default.Close, null, tint = Color.White) }
        }
        LazyVerticalStaggeredGrid(StaggeredGridCells.Adaptive(145.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalItemSpacing = 10.dp) {
            itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
                val shape = RoundedCornerShape(12.dp)
                val displayed = remember(photo.thumbnail) { mutableStateOf<ImageBitmap?>(null) }
                var frame by remember { mutableStateOf(IntSize.Zero) }
                Box(Modifier.fillMaxWidth().aspectRatio(if (index % 3 == 0) .82f else 1.15f)
                    .onSizeChanged { frame = it }.clip(shape).border(2.dp, if (index == active) Gold else Color.Transparent, shape)
                    .clickable { jump(index) }) {
                    PhotoImage(photo.thumbnail, null, ContentScale.Crop, displayed)
                    GalleryTitle(photo.title, displayed.value, frame, Modifier.align(Alignment.BottomStart))
                }
            }
        }
    }
}

@Composable
private fun GalleryTitle(title: String, image: ImageBitmap?, frame: IntSize, modifier: Modifier) {
    val padding = 12.dp
    val inset = with(LocalDensity.current) { padding.roundToPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var size by remember { mutableStateOf(IntSize.Zero) }
    val color = remember(image, frame, size, inset, rtl) {
        val x = if (rtl) frame.width - inset - size.width else inset
        val bounds = IntRect(IntOffset(x, frame.height - inset - size.height), size)
        if (image == null) Color.White else labelColor(
            IntSize(image.width, image.height), frame, bounds, fit = false,
            galleryPadding = inset, pixel = image.asAndroidBitmap()::getPixel
        )
    }
    Text(title, modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = GalleryShade))))
        .padding(padding).wrapContentWidth(Alignment.Start).onSizeChanged { size = it },
        color = color, fontWeight = FontWeight.SemiBold)
}
