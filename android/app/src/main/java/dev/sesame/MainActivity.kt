package dev.sesame

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold)) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) { Browser() }
            }
        }
    }
}

@Composable
private fun Browser() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("sesame", 0) }
    var saved by remember { mutableStateOf(preferences.getStringSet("saved", null)?.toSet().orEmpty()) }
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    var fit by rememberSaveable { mutableStateOf(false) }
    var gallery by rememberSaveable { mutableStateOf(false) }
    var discovery by rememberSaveable { mutableIntStateOf(0) }
    val emulator = remember {
        Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish" ||
            Build.PRODUCT.startsWith("sdk_gphone") || Build.MODEL.contains("Android SDK built for")
    }
    var address by rememberSaveable {
        val savedServer = preferences.getString("photoServer", null)?.let(PhotoServer::parse)
        mutableStateOf(savedServer?.origin ?: if (emulator) PhotoServer.EMULATOR else null)
    }
    var retry by remember { mutableIntStateOf(0) }
    var catalog by remember { mutableStateOf<List<Photo>?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(address, retry) {
        val server = address?.let(PhotoServer::parse) ?: return@LaunchedEffect
        failed = false
        catalog = null
        try {
            catalog = Library.photos(server)
            preferences.edit().putString("photoServer", server.origin).apply()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            failed = true
        }
    }

    val all = catalog.orEmpty()
    val photos = if (savedOnly) all.filter { it.id in saved } else all
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            address == null || failed -> ServerPrompt(address, emulator) {
                address = it.origin
                retry++
            }
            catalog?.isEmpty() == true -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No photos yet")
                TextButton(onClick = { retry++ }) { Text("Retry") }
            }
            catalog == null -> CircularProgressIndicator()
            photos.isEmpty() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No saved photos", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { savedOnly = false }) { Text("Discover photos") }
            }
            else -> key(savedOnly) {
                val pager = rememberPagerState(
                    initialPage = if (savedOnly) 0 else discovery.coerceIn(photos.indices),
                    pageCount = { photos.size }
                )
                val scope = rememberCoroutineScope()
                val index = pager.currentPage.coerceIn(photos.indices)
                val current = photos[index]
                val jump: (Int) -> Unit = { target ->
                    gallery = false
                    scope.launch { pager.scrollToPage(target) }
                }
                LaunchedEffect(index) { if (!savedOnly) discovery = index }

                val displayed = remember(current.image) { mutableStateOf<ImageBitmap?>(null) }
                var frame by remember { mutableStateOf(IntSize.Zero) }
                VerticalPager(pager, Modifier.fillMaxSize().onSizeChanged { frame = it }, key = { photos[it].id }) { i ->
                    val photo = photos[i]
                    PhotoImage(photo.image, photo.alt, if (fit) ContentScale.Fit else ContentScale.Crop,
                        displayed = displayed.takeIf { i == index })
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = .55f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = FeedShade))
                )))
                BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val showStrip = maxHeight > 400.dp
                    Column(Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Caption(current, displayed.value, frame, current.id in saved, fit, { fit = !fit }) {
                            saved = if (current.id in saved) saved - current.id else saved + current.id
                            preferences.edit().putStringSet("saved", saved).apply()
                        }
                        if (showStrip) Filmstrip(photos, index, jump)
                    }
                }
                if (gallery) Gallery(photos, index, jump) { gallery = false }
            }
        }
        if (!gallery || photos.isEmpty()) {
            Header(savedOnly, photos.isNotEmpty(), { savedOnly = it }, { gallery = true },
                Modifier.align(Alignment.TopCenter))
        }
    }
    BackHandler(enabled = gallery || savedOnly) {
        if (gallery) gallery = false else savedOnly = false
    }
}
