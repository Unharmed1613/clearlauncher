package eu.clearlauncher.app.ui

import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.GlassKind
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.data.path
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.FolderPreview
import eu.clearlauncher.app.model.FolderStyle
import eu.clearlauncher.app.model.PanelColor
import eu.clearlauncher.app.model.IconShape
import eu.clearlauncher.app.model.IconStyle
import eu.clearlauncher.app.model.LabelColor
import eu.clearlauncher.app.model.LabelStyle
import androidx.compose.ui.graphics.luminance
import eu.clearlauncher.app.ui.theme.LocalAppFont
import eu.clearlauncher.app.ui.theme.fixedLines

val LocalLauncherModel = staticCompositionLocalOf<LauncherModel> { error("LauncherModel missing") }

/**
 * Icon size at 100 %, the same everywhere. The homescreen starts larger through its default
 * size in the settings ([eu.clearlauncher.app.model.DEFAULT_HOME_ICON_PERCENT]).
 */
val IconSize = 54.dp

/**
 * Height a cell needs below the icon for [label]: the gap above it, a little air and its lines.
 * With the default label 26 dp, the room labels always had. The lines are in sp, so they grow with
 * the system [fontScale] (`LocalDensity.current.fontScale`); at 1 the room is exactly as before.
 */
fun labelRoom(label: LabelStyle, fontScale: Float = 1f): Dp {
    val l = label.clamped()
    return 10.dp + (l.sizeSp * 4 / 3).dp * fontScale * l.lines
}

/**
 * Icon size for [style], made smaller if needed so icon (and [label]) fit into a cell. All
 * icons of an area get the same size, so a larger label shrinks them all alike.
 */
fun fittedIconSize(
    style: IconStyle,
    cellWidth: Dp,
    cellHeight: Dp = Dp.Infinity,
    base: Dp = IconSize,
    label: LabelStyle = LabelStyle(),
    fontScale: Float = 1f,
): Dp {
    val wanted = base * (style.sizePercent / 100f)
    val lines = fittedLabelLines(style, cellWidth, cellHeight, base, label, fontScale)
    val room = if (style.labels) labelRoom(label.copy(lines = lines), fontScale) else 6.dp
    return minOf(wanted, cellWidth - 6.dp, cellHeight - room).coerceAtLeast(16.dp)
}

/** Icons shrink for their labels to no less than this share of their size, as far as one line allows. */
const val MIN_LABELED_ICON_SHARE = 0.7f

/**
 * Lines a label really gets in a cell: two only while they leave the icon at least
 * [MIN_LABELED_ICON_SHARE] of its size; with very large system fonts one line, ending in "…".
 */
fun fittedLabelLines(
    style: IconStyle,
    cellWidth: Dp,
    cellHeight: Dp = Dp.Infinity,
    base: Dp = IconSize,
    label: LabelStyle = LabelStyle(),
    fontScale: Float = 1f,
): Int {
    val lines = label.clamped().lines
    if (!style.labels || lines == 1) return lines
    val unshrunk = minOf(base * (style.sizePercent / 100f), cellWidth - 6.dp)
    val withTwo = cellHeight - labelRoom(label, fontScale)
    return if (withTwo >= unshrunk * MIN_LABELED_ICON_SHARE) lines else 1
}

/** Compose outline of [IconShape], for folder previews and other icon-like tiles. */
@Composable
fun rememberIconShape(shape: IconShape): Shape = remember(shape) {
    GenericShape { size, _ -> addPath(shape.path(size.minDimension).asComposePath()) }
}

/** Shape of icons in the area being drawn: the homescreen's, or the drawer's inside the drawer. */
val LocalIconShape = staticCompositionLocalOf { IconShape.System }

/** Compose outline of the icon shape of the area being drawn. */
@Composable
fun currentIconShape(): Shape = rememberIconShape(LocalIconShape.current)

/** Dark label text, the same near-black as text on light panels ([OnPanel]). */
private val DarkLabel = Color(0xFF1B1B1F)

/**
 * Label text on the wallpaper. Light: white with a soft shadow, like the Pixel launcher (the
 * default, as labels always were); dark: near-black with a light shadow. In a chosen font ([family])
 * the lines are as high as [labelRoom] plans, since fonts differ in height.
 */
fun LabelStyle.textStyle(dark: Boolean, family: FontFamily? = null): TextStyle {
    val l = clamped()
    return TextStyle(
        color = if (dark) DarkLabel else Color.White,
        fontSize = l.sizeSp.sp,
        fontFamily = family,
        lineHeight = if (family == null) TextUnit.Unspecified else (l.sizeSp * 4 / 3).sp,
        lineHeightStyle = fixedLines(family),
        shadow = when {
            !l.shadow -> null
            dark -> Shadow(Color.White.copy(alpha = 0.5f), Offset(0f, 1f), 4f)
            else -> Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 4f)
        },
    )
}

/**
 * Label text on a panel with the theme's text colours (drawer, opened folder): the theme's small
 * body text, by default in the panel's text colour and without shadow, as these labels always were.
 */
@Composable
fun LabelStyle.panelTextStyle(): TextStyle {
    val l = clamped()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val color = when (l.color) {
        LabelColor.Auto -> onSurface
        LabelColor.Light -> Color.White
        LabelColor.Dark -> DarkLabel
    }
    val shadow = if (!l.shadow) null else textStyle(dark = color.luminance() > 0.5f).shadow
    // Line height as the small body text has it at 12 sp (16 sp), growing with the size.
    val base = MaterialTheme.typography.bodySmall
    return base.copy(
        color = color,
        fontSize = l.sizeSp.sp,
        lineHeight = (l.sizeSp * 4 / 3).sp,
        lineHeightStyle = fixedLines(LocalAppFont.current) ?: base.lineHeightStyle,
        shadow = shadow,
    )
}

@Composable
fun AppIconImage(key: AppKey, size: Dp, modifier: Modifier = Modifier) {
    val repo = LocalLauncherModel.current.apps
    val px = with(LocalDensity.current) { size.roundToPx() }
    val version by repo.iconVersion.collectAsState()
    val shape = LocalIconShape.current
    val bitmap by produceState(repo.cachedIcon(key, shape), key, px, version, shape) { value = repo.icon(key, px, shape) }
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size))
    }
}

/**
 * In a chosen font a label is exactly as high as [labelRoom] plans, with the text in the middle: a tall
 * font would otherwise make the cells higher. With the system's font labels size themselves as always.
 */
@Composable
private fun labelHeight(style: TextStyle, lines: Int): Modifier {
    if (LocalAppFont.current == null || !style.lineHeight.isSp) return Modifier
    // As a share of the text size, like Compose: at a large system font scale Android grows 16 sp less than 12 sp.
    val line = with(LocalDensity.current) { style.fontSize.toDp() } * (style.lineHeight.value / style.fontSize.value)
    val height = line * lines.coerceIn(1, 2)
    return Modifier.height(height).wrapContentHeight(unbounded = true)
}

/** Icon with label underneath, as on the homescreen, in folders and in the drawer. */
@Composable
fun LabeledIcon(
    label: String,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    /** Lines the label takes, also for short names; longer names end in "…". */
    lines: Int = 1,
    icon: @Composable () -> Unit,
) {
    Column(
        // One stop for TalkBack: a dot is read together with the name.
        modifier = modifier.semantics(mergeDescendants = true) {}.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon()
        if (!showLabel) return@Column
        Spacer(Modifier.height(6.dp))
        // A word wider than the label is never broken across lines (with the largest system font "Kalender"
        // became "Kalende" and "r"): after laying out, such a word is cut with an ellipsis instead.
        var fitted by remember(label, labelStyle, lines) { mutableStateOf<Pair<Int, String>?>(null) }
        val measurer = rememberTextMeasurer()
        Text(
            text = fitted?.second ?: label,
            style = labelStyle,
            // Every label takes all its lines, so icons in a row stay level and cells as high as labelRoom.
            minLines = lines.coerceIn(1, 2),
            maxLines = lines.coerceIn(1, 2),
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().then(labelHeight(labelStyle, lines)),
            onTextLayout = { result ->
                val width = result.size.width
                val done = fitted
                if (done != null) {
                    // Another width (grid or font size changed): lay out the whole label again.
                    if (done.first != width) fitted = null
                } else if (result.lineCount > 1 && breaksInsideWord(label, (0 until result.lineCount - 1).map { result.getLineEnd(it) })) {
                    fitted = width to ellipsizeLongWords(label, width.toFloat()) { measurer.measure(it, labelStyle, softWrap = false, maxLines = 1).size.width.toFloat() }
                }
            },
        )
    }
}

/** Look of folder icons and opened folders in the area being drawn. */
val LocalFolderStyle = staticCompositionLocalOf { FolderStyle() }

/** Glass of folder tiles and opened folders in the area being drawn. */
val LocalFolderGlass = staticCompositionLocalOf { GlassKind.Off }

/** Colour of a panel (dock background, folder tile) at [opacityPercent]. */
@Composable
fun PanelColor.color(opacityPercent: Int): Color {
    val base = when (this) {
        PanelColor.Wallpaper -> wallpaperPanelColor()
        PanelColor.Light -> Color.White
        PanelColor.Dark -> Color.Black
    }
    return base.copy(alpha = opacityPercent.coerceIn(0, 100) / 100f)
}

/** Folder icon: its first apps as a grid, a stack or a line, on a tile in the icon shape. */
@Composable
fun FolderIcon(folder: FolderItem, size: Dp, modifier: Modifier = Modifier) {
    val style = LocalFolderStyle.current
    val shape = currentIconShape()
    val glass = LocalFolderGlass.current
    // Opacity 0 means no tile, glass or not.
    val tile = when {
        style.opacity <= 0 -> Modifier
        glassActive(glass) -> Modifier.glass(LocalGlass.current, shape, glass)
        else -> Modifier.background(style.color.color(style.opacity))
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(tile),
        contentAlignment = Alignment.Center,
    ) {
        when (style.preview) {
            FolderPreview.Grid -> {
                val mini = size * 0.36f
                Column(verticalArrangement = Arrangement.spacedBy(size * 0.04f)) {
                    folder.apps.take(4).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(size * 0.04f)) {
                            row.forEach { AppIconImage(it, mini) }
                            if (row.size == 1) Spacer(Modifier.size(mini))
                        }
                    }
                }
            }
            FolderPreview.Stack -> {
                // First app in front, lower right; the next two behind it, up and to the left.
                val mini = size * 0.5f
                val step = size * 0.1f
                val shown = folder.apps.take(3)
                shown.indices.reversed().forEach { i ->
                    val shift = step * (1 - i)
                    AppIconImage(shown[i], mini, Modifier.offset(shift, shift))
                }
            }
            FolderPreview.Line -> {
                val mini = size * 0.27f
                Row(horizontalArrangement = Arrangement.spacedBy(size * 0.03f)) {
                    folder.apps.take(3).forEach { AppIconImage(it, mini) }
                }
            }
        }
    }
}

@Composable
fun FolderItem.displayName(): String = name.ifBlank { stringResource(R.string.folder) }

/** Scripts written without spaces between words: a line may break between any two of their characters. */
private val UnspacedScripts = setOf(
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.THAI,
    Character.UnicodeScript.LAO,
    Character.UnicodeScript.KHMER,
    Character.UnicodeScript.MYANMAR,
)

private fun Int.isUnspaced(): Boolean = runCatching { Character.UnicodeScript.of(this) in UnspacedScripts }.getOrDefault(false)

/**
 * Whether a label laid out with its lines ending at [lineEnds] (character offsets where each line but
 * the last one stops) is broken inside a word. A break at a space, after a hyphen or next to a
 * character of a script without spaces (Chinese, Japanese, Thai, ...) is fine.
 */
internal fun breaksInsideWord(text: String, lineEnds: List<Int>): Boolean = lineEnds.any { end ->
    if (end !in 1 until text.length) return@any false
    val before = text.codePointBefore(end)
    val after = text.codePointAt(end)
    !Character.isWhitespace(before) && before != '-'.code && !Character.isWhitespace(after) &&
        !before.isUnspaced() && !after.isUnspaced()
}

/** Runs of characters that may not be broken: no spaces and no characters of scripts without spaces. */
private val UnbreakableRun = Regex("[^\\s\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsThai}\\p{IsLao}\\p{IsKhmer}\\p{IsMyanmar}]+")

/**
 * [text] with every word wider than [maxWidth] ([widthOf] measures a piece of text) cut down to the
 * part that fits plus "…", so no word has to be broken across lines. Spacing between words stays,
 * and text in scripts without spaces is left alone: it may break anywhere.
 */
internal fun ellipsizeLongWords(text: String, maxWidth: Float, widthOf: (String) -> Float): String =
    UnbreakableRun.replace(text) { match ->
        val word = match.value
        if (widthOf(word) <= maxWidth) {
            word
        } else {
            (word.length - 1 downTo 1).firstNotNullOfOrNull { n -> (word.take(n) + "…").takeIf { widthOf(it) <= maxWidth } } ?: "…"
        }
    }
