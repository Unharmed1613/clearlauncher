package eu.clearlauncher.app.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import eu.clearlauncher.app.R
import eu.clearlauncher.app.ui.WallpaperSymbol
import coil3.compose.AsyncImage
import eu.clearlauncher.app.data.Unsplash
import eu.clearlauncher.app.data.UnsplashClient
import eu.clearlauncher.app.data.UnsplashPhoto
import eu.clearlauncher.app.data.UnsplashResult
import eu.clearlauncher.app.data.WallpaperCategory
import eu.clearlauncher.app.data.WallpaperTarget
import eu.clearlauncher.app.data.setUnsplashWallpaper
import eu.clearlauncher.app.data.setBundledWallpaper
import eu.clearlauncher.app.data.BundledWallpaper
import eu.clearlauncher.app.data.CuratedWallpapers
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalResources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The photos of one category loaded so far. */
class WallpaperFeed(private val client: UnsplashClient, private val category: WallpaperCategory) {
    val photos = mutableStateListOf<UnsplashPhoto>()
    var problem by mutableStateOf<UnsplashResult?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var end by mutableStateOf(false)
        private set
    /** Next page to ask for; a state so the grid asks again even if a page held only known photos. */
    var nextPage by mutableStateOf(1)
        private set

    suspend fun loadMore() {
        if (loading || end) return
        if (category.topic == null) {
            // clearlauncher's own pictures come with the app; there is nothing to load.
            end = true
            return
        }
        loading = true
        problem = null
        try {
            when (val result = client.page(category, nextPage)) {
                is UnsplashResult.Page -> {
                    val known = photos.mapTo(HashSet()) { it.id }
                    // Unsplash is asked for portrait only; this keeps out anything that slips through.
                    // The curated ones are already shown under their own category.
                    photos += result.photos.filter {
                        it.height > it.width && it.id !in known && it.id !in CuratedWallpapers.unsplashIds
                    }
                    nextPage++
                    if (result.photos.size < Unsplash.PAGE_SIZE) end = true
                }
                else -> problem = result
            }
        } finally {
            // Also when the grid leaves the screen mid-load and cancels this.
            loading = false
        }
    }
}

/**
 * The Unsplash suggestions by category. A ViewModel, so switching categories, going into a photo
 * and back or turning the phone does not load again.
 */
class WallpaperBrowser(val client: UnsplashClient) : ViewModel() {
    /** Kept here so the grid is where it was after looking at a photo. */
    val grid = LazyGridState()
    private val feeds = WallpaperCategory.entries.associateWith { WallpaperFeed(client, it) }
    var category by mutableStateOf(WallpaperCategory.Curated)
    val feed: WallpaperFeed get() = feeds.getValue(category)
    /** The picture shown full screen, or null for the grid. */
    var selected by mutableStateOf<WallpaperPick?>(null)
    var setting by mutableStateOf(false)
}

/** A picture to look at full screen and set: one of clearlauncher's own or one from Unsplash. */
sealed interface WallpaperPick {
    data class Bundled(val wallpaper: BundledWallpaper) : WallpaperPick
    data class Photo(val photo: UnsplashPhoto) : WallpaperPick
}

/** Position of the category chips in the grid: after the card and the heading. */
private const val CHIPS_INDEX = 2

/** Grid of Unsplash suggestions, with the system's own wallpaper choice above. */
@Composable
fun WallpaperSettings(
    padding: PaddingValues,
    browser: WallpaperBrowser,
    scope: CoroutineScope,
    onOtherWallpapers: () -> Unit,
) {
    val grid = browser.grid
    val feed = browser.feed
    LaunchedEffect(feed) { if (feed.photos.isEmpty()) feed.loadMore() }
    val nearEnd by remember {
        derivedStateOf {
            val last = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= grid.layoutInfo.totalItemsCount - 6
        }
    }
    LaunchedEffect(feed, nearEnd, feed.nextPage) {
        // Wait until new photos are laid out; before that the grid still looks like its end is near.
        withFrameNanos {}
        if (nearEnd && feed.nextPage > 1 && feed.problem == null) feed.loadMore()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = grid,
        // Padding outside the grid at the top, so the chips stick below the title bar, not behind it.
        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            // A card with symbol and arrow, so it reads as something to tap, not as a caption.
            val colors = MaterialTheme.colorScheme
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerHigh)
                    .clickable(onClick = onOtherWallpapers)
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(WallpaperSymbol, contentDescription = null, tint = colors.primary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.wallpaper_other), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(stringResource(R.string.wallpaper_other_summary), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.wallpaper_suggestions),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
            )
        }
        stickyHeader {
            CategoryChips(browser.category) { category ->
                browser.category = category
                // Deep in one category, start the next one at its first photos.
                if (grid.firstVisibleItemIndex >= CHIPS_INDEX) scope.launch { grid.scrollToItem(CHIPS_INDEX) }
            }
        }
        if (browser.category == WallpaperCategory.Curated) {
            items(CuratedWallpapers.bundled, key = { "curated-" + it.unsplashId }) { wallpaper ->
                BundledTile(wallpaper) { browser.selected = WallpaperPick.Bundled(wallpaper) }
            }
            items(CuratedWallpapers.photos, key = { "curated-" + it.id }) { photo ->
                PhotoTile(photo) { browser.selected = WallpaperPick.Photo(photo) }
            }
        }
        items(feed.photos, key = { it.id }) { photo ->
            PhotoTile(photo) { browser.selected = WallpaperPick.Photo(photo) }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                when {
                    feed.loading -> CircularProgressIndicator(Modifier.size(32.dp))
                    feed.problem != null -> Problem(feed.problem!!) { scope.launch { feed.loadMore() } }
                }
            }
        }
    }
}

/** The categories as chips in one row; stays visible while scrolling, so it needs a background. */
@Composable
private fun CategoryChips(current: WallpaperCategory, onChoose: (WallpaperCategory) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WallpaperCategory.entries.forEach { category ->
            FilterChip(selected = category == current, onClick = { onChoose(category) }, label = { Text(stringResource(category.label)) })
        }
    }
}

@Composable
private fun PhotoTile(photo: UnsplashPhoto, onClick: () -> Unit) {
    Tile(photo.user.name, photo.placeholder(), onClick) {
        AsyncImage(
            model = photo.urls.small,
            contentDescription = stringResource(R.string.photo_by, photo.user.name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun BundledTile(wallpaper: BundledWallpaper, onClick: () -> Unit) {
    // A quarter of the size is plenty for a tile.
    val picture = rememberBundledPicture(wallpaper, sampleSize = 4)
    Tile(wallpaper.photographer, BUNDLED_PLACEHOLDER, onClick) {
        if (picture != null) {
            Image(
                picture,
                contentDescription = stringResource(R.string.photo_by, wallpaper.photographer),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** A portrait tile with the photographer's name at the bottom. */
@Composable
private fun Tile(photographer: String, placeholder: Color, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Box(
        Modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(16.dp))
            .background(placeholder)
            .clickable(onClick = onClick),
    ) {
        picture()
        Text(
            photographer,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Problem(problem: UnsplashResult, onRetry: () -> Unit) {
    val text = when (problem) {
        UnsplashResult.RateLimited -> stringResource(R.string.unsplash_limit)
        UnsplashResult.Offline -> stringResource(R.string.unsplash_offline)
        is UnsplashResult.Failed -> stringResource(R.string.unsplash_failed, problem.code)
        is UnsplashResult.Page -> return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

/** One picture full screen, with credit and the button to set it as wallpaper. */
@Composable
fun WallpaperPhotoView(pick: WallpaperPick, browser: WallpaperBrowser, scope: CoroutineScope) {
    val context = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    val (photographer, profile) = when (pick) {
        is WallpaperPick.Bundled -> pick.wallpaper.photographer to pick.wallpaper.profile
        is WallpaperPick.Photo -> pick.photo.user.name to pick.photo.user.links.html
    }
    val placeholder = when (pick) {
        is WallpaperPick.Bundled -> BUNDLED_PLACEHOLDER
        is WallpaperPick.Photo -> pick.photo.placeholder()
    }

    Box(Modifier.fillMaxSize().background(placeholder)) {
        when (pick) {
            is WallpaperPick.Bundled -> {
                // Half the size still covers the screen sharply.
                val picture = rememberBundledPicture(pick.wallpaper, sampleSize = 2)
                if (picture != null) {
                    Image(picture, stringResource(R.string.photo_by, photographer), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            is WallpaperPick.Photo -> {
                // The small picture from the grid is cached and shows at once; the sharper one covers it.
                AsyncImage(pick.photo.urls.small, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                AsyncImage(pick.photo.urls.regular, stringResource(R.string.photo_by, photographer), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }

        IconButton(
            onClick = { browser.selected = null },
            modifier = Modifier
                .statusBarsPadding()
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f)),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(credit(photographer, profile), style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { choosing = true }, enabled = !browser.setting, modifier = Modifier.fillMaxWidth()) {
                if (browser.setting) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(stringResource(R.string.wallpaper_set))
                }
            }
        }
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.wallpaper_set_for)) },
            text = {
                Column {
                    WallpaperTarget.entries.forEach { target ->
                        TextButton(
                            onClick = {
                                choosing = false
                                browser.setting = true
                                scope.launch {
                                    val app = context.applicationContext
                                    val ok = when (pick) {
                                        is WallpaperPick.Bundled -> setBundledWallpaper(app, pick.wallpaper, target)
                                        is WallpaperPick.Photo -> setUnsplashWallpaper(app, browser.client, pick.photo, target)
                                    }
                                    browser.setting = false
                                    val message = if (ok) R.string.wallpaper_set_done else R.string.wallpaper_set_failed
                                    Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(target.label), modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** "Foto von <Name> auf Unsplash", both linked as Unsplash's guidelines ask. */
@Composable
private fun credit(photographer: String, profile: String): AnnotatedString {
    // The sentence is cut at the two names, so each of them can be a link.
    val (before, between, after) = stringResource(R.string.photo_credit, CUT, CUT).split(CUT)
    val link = TextLinkStyles(SpanStyle(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline))
    return buildAnnotatedString {
        append(before)
        withLink(LinkAnnotation.Url(Unsplash.withReferral(profile), link)) { append(photographer) }
        append(between)
        withLink(LinkAnnotation.Url(Unsplash.withReferral(Unsplash.HOME), link)) { append("Unsplash") }
        append(after)
    }
}

private const val CUT = "\n"

/** Shown until a bundled picture is decoded; close to the default wallpaper's colours. */
private val BUNDLED_PLACEHOLDER = Color(0xFF2B2350)

/** Decodes a bundled picture off the main thread, at 1/[sampleSize] of its size. */
@Composable
private fun rememberBundledPicture(wallpaper: BundledWallpaper, sampleSize: Int): ImageBitmap? {
    val resources = LocalResources.current
    val picture by produceState<ImageBitmap?>(null, wallpaper, sampleSize) {
        value = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            resources.openRawResource(wallpaper.picture).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
        }
    }
    return picture
}

private fun UnsplashPhoto.placeholder(): Color =
    color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color.Gray
