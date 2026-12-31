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
import eu.clearlauncher.app.data.WallpaperSource
import eu.clearlauncher.app.data.WallpaperTarget
import eu.clearlauncher.app.data.setUnsplashWallpaper
import eu.clearlauncher.app.data.CuratedWallpapers
import androidx.lifecycle.ViewModel
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import eu.clearlauncher.app.BuildConfig
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import eu.clearlauncher.app.ui.theme.clearChipColors

/** The photos of one category or one search loaded so far. */
class WallpaperFeed(private val client: UnsplashClient, val source: WallpaperSource) {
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
        if (source is WallpaperSource.Topic && source.category.topic == null) {
            // clearlauncher's own choice is a fixed list in the app; there is nothing to load.
            end = true
            return
        }
        loading = true
        problem = null
        try {
            when (val result = client.page(source, nextPage)) {
                is UnsplashResult.Page -> {
                    val known = photos.mapTo(HashSet()) { it.id }
                    // Unsplash is asked for portrait only; this keeps out anything that slips through.
                    // In the categories, the curated ones are already shown under their own; a search shows them like any hit.
                    val hideCurated = source is WallpaperSource.Topic
                    photos += result.photos.filter {
                        it.height > it.width && it.id !in known && !(hideCurated && it.id in CuratedWallpapers.unsplashIds)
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
class WallpaperBrowser(
    val client: UnsplashClient,
    /** Kept here so the grid is where it was after looking at a photo. */
    val grid: LazyGridState = LazyGridState(),
) : ViewModel() {
    private val feeds = WallpaperCategory.entries.associateWith { WallpaperFeed(client, WallpaperSource.Topic(it)) }
    var category by mutableStateOf(WallpaperCategory.Curated)
    /** Whether the title bar is the search field; the chips are hidden meanwhile. */
    var searching by mutableStateOf(false)
        private set
    /** What is typed in the search field. */
    var query by mutableStateOf("")
    /** The search whose hits are shown; only one at a time, forgotten when the search closes. */
    var search by mutableStateOf<WallpaperFeed?>(null)
        private set
    val feed: WallpaperFeed get() = search ?: feeds.getValue(category)
    /** Where the category's grid was when the search opened; handed back once it closes. */
    private var position: Pair<Int, Int>? = null
    /** False while the search field is open but nothing searched yet: the category's photos would look like hits. */
    val showsPhotos: Boolean get() = !searching || search != null
    /** Opening the search brings up the keyboard, coming back from a photo of the hits does not. */
    val focusField: Boolean get() = searching && search == null

    fun openSearch() {
        position = grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset
        searching = true
    }

    fun closeSearch() {
        searching = false
        query = ""
        search = null
    }

    /** The grid position to go back to after a search, once; null while searching or if already taken. */
    fun takePosition(): Pair<Int, Int>? = if (searching) null else position.also { position = null }

    /** Searches for [query] in [lang]; false if there is nothing to search for. The same term again keeps its hits. */
    fun submitSearch(lang: String): Boolean {
        val term = Unsplash.normalizeQuery(query) ?: return false
        val source = WallpaperSource.Search(term, lang)
        if (search?.source != source) search = WallpaperFeed(client, source)
        return true
    }
    /** The photo shown full screen, or null for the grid. */
    var selected by mutableStateOf<UnsplashPhoto?>(null)
    var setting by mutableStateOf(false)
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
    val lock = LocalSettingsLock.current
    LaunchedEffect(feed) { if (feed.photos.isEmpty()) feed.loadMore() }
    // Back from a search: the category where it was, before the grid decides it is near its end.
    var restoring by remember { mutableStateOf(false) }
    LaunchedEffect(browser.searching) {
        val (index, offset) = browser.takePosition() ?: return@LaunchedEffect
        restoring = true
        grid.scrollToItem(index, offset)
        restoring = false
    }
    val nearEnd by remember {
        derivedStateOf {
            val last = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= grid.layoutInfo.totalItemsCount - 6
        }
    }
    LaunchedEffect(feed, nearEnd, feed.nextPage, restoring, browser.showsPhotos) {
        // Wait until new photos are laid out; before that the grid still looks like its end is near.
        withFrameNanos {}
        // With nothing shown under the open search field, the short grid must not page through the category.
        if (nearEnd && !restoring && browser.showsPhotos && feed.nextPage > 1 && feed.problem == null) feed.loadMore()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = grid,
        // Padding outside the grid at the top, so the chips stick below the title bar, not behind it.
        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).settingViewport(),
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
                    .settingAnchor(SettingId.WallpaperOther)
                    // Other wallpapers are set from there: locked with the settings.
                    .lockable()
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerHigh)
                    .clickable { if (lock.locked) lock.requestUnlock() else onOtherWallpapers() }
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
            // While searching, the row of chips is the search field.
            if (browser.searching) {
                WallpaperSearchField(browser, scope)
            } else {
                CategoryChips(browser.category, onSearch = browser::openSearch.takeIf { BuildConfig.WALLPAPER_SEARCH }) { category ->
                    browser.category = category
                    // Deep in one category, start the next one at its first photos.
                    if (grid.firstVisibleItemIndex >= CHIPS_INDEX) scope.launch { grid.scrollToItem(CHIPS_INDEX) }
                }
            }
        }
        if (!browser.searching && browser.category == WallpaperCategory.Curated) {
            items(CuratedWallpapers.photos, key = { "curated-" + it.id }) { photo ->
                PhotoTile(photo) { browser.selected = photo }
            }
        }
        items(if (browser.showsPhotos) feed.photos else emptyList(), key = { it.id }) { photo ->
            PhotoTile(photo) { browser.selected = photo }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                when {
                    !browser.showsPhotos -> {}
                    feed.loading -> CircularProgressIndicator(Modifier.size(32.dp))
                    feed.problem != null -> Problem(feed.problem!!) { scope.launch { feed.loadMore() } }
                    feed.end && feed.photos.isEmpty() && feed.source is WallpaperSource.Search -> Text(
                        stringResource(R.string.wallpaper_search_none, (feed.source as WallpaperSource.Search).query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

/** The search field that takes the place of the category chips while searching. */
@Composable
private fun WallpaperSearchField(browser: WallpaperBrowser, scope: CoroutineScope) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (browser.focusField) focus.requestFocus() }
    val clear = Color.Transparent
    TextField(
        value = browser.query,
        onValueChange = { browser.query = Unsplash.limitQuery(it) },
        placeholder = { Text(stringResource(R.string.wallpaper_search)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            if (browser.submitSearch(Unsplash.searchLanguage(Locale.getDefault()))) {
                keyboard?.hide()
                // The hits start right below the field, which stays at the top.
                scope.launch { browser.grid.scrollToItem(CHIPS_INDEX) }
            }
        }),
        leadingIcon = {
            IconButton(onClick = browser::closeSearch) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.wallpaper_search_close))
            }
        },
        trailingIcon = {
            IconButton(onClick = { if (browser.query.isEmpty()) browser.closeSearch() else browser.query = "" }) {
                Icon(Icons.Filled.Close, stringResource(R.string.wallpaper_search_close))
            }
        },
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = clear,
            unfocusedIndicatorColor = clear,
        ),
        modifier = Modifier
            .fillMaxWidth()
            // Stays visible while scrolling like the chips, so it needs the same background.
            .background(MaterialTheme.colorScheme.background)
            .focusRequester(focus),
    )
}

/**
 * The categories as chips in one row, led by a magnifier for searching if [onSearch] is given;
 * stays visible while scrolling, so it needs a background.
 */
@Composable
private fun CategoryChips(current: WallpaperCategory, onSearch: (() -> Unit)?, onChoose: (WallpaperCategory) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onSearch != null) {
            FilterChip(
                selected = false,
                onClick = onSearch,
                label = { Icon(Icons.Filled.Search, stringResource(R.string.wallpaper_search), Modifier.size(18.dp)) },
            )
        }
        WallpaperCategory.entries.forEach { category ->
            FilterChip(selected = category == current, onClick = { onChoose(category) }, label = { Text(stringResource(category.label)) }, colors = clearChipColors())
        }
    }
}

@Composable
private fun PhotoTile(photo: UnsplashPhoto, onClick: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(16.dp))
            .background(photo.placeholder())
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = photo.urls.small,
            contentDescription = stringResource(R.string.photo_by, photo.user.name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            photo.user.name,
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

/** One photo full screen, with credit and the button to set it as wallpaper. */
@Composable
fun WallpaperPhotoView(photo: UnsplashPhoto, browser: WallpaperBrowser, scope: CoroutineScope) {
    val context = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    val lock = LocalSettingsLock.current
    val locked = lock.locked

    Box(Modifier.fillMaxSize().background(photo.placeholder())) {
        // The small picture from the grid is cached and shows at once; the sharper one covers it.
        AsyncImage(photo.urls.small, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        AsyncImage(photo.urls.regular, stringResource(R.string.photo_by, photo.user.name), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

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
        // Below the back button: looking at the photo stays free, only setting it is locked.
        SettingsLockedBanner(Modifier.statusBarsPadding().padding(top = 56.dp))

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(credit(photo), style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { if (locked) lock.requestUnlock() else choosing = true }, enabled = !browser.setting, modifier = Modifier.lockable().fillMaxWidth()) {
                if (browser.setting) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(stringResource(R.string.wallpaper_set))
                }
            }
        }
    }

    if (choosing && !locked) {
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
                                    val ok = setUnsplashWallpaper(context.applicationContext, browser.client, photo, target)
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
private fun credit(photo: UnsplashPhoto): AnnotatedString {
    // The sentence is cut at the two names, so each of them can be a link.
    val (before, between, after) = stringResource(R.string.photo_credit, CUT, CUT).split(CUT)
    val link = TextLinkStyles(SpanStyle(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline))
    return buildAnnotatedString {
        append(before)
        withLink(LinkAnnotation.Url(Unsplash.withReferral(photo.user.links.html), link)) { append(photo.user.name) }
        append(between)
        withLink(LinkAnnotation.Url(Unsplash.withReferral(Unsplash.HOME), link)) { append("Unsplash") }
        append(after)
    }
}

private const val CUT = "\n"

private fun UnsplashPhoto.placeholder(): Color =
    color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color.Gray
