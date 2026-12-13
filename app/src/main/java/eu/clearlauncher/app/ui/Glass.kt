package eu.clearlauncher.app.ui

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.layout.registerOnLayoutRectChanged
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.data.GlassImage
import eu.clearlauncher.app.data.GlassImages
import eu.clearlauncher.app.data.WallpaperCopy
import eu.clearlauncher.app.data.darkContentOn
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.GlassKind
import eu.clearlauncher.app.model.usesGlass

/*
 * Glass panels. Android draws the wallpaper behind clearlauncher's window, so a panel cannot blur
 * it: instead each panel draws its own part of the blurred wallpaper ([GlassImage]) behind itself.
 * The part follows from where the panel is on the screen, or, in the settings preview, where it is
 * inside the screen-sized frame the preview scales down ([GlassFrame]).
 */

/** The screen-sized box a preview draws the wallpaper into; glass inside it maps to that box. */
class GlassFrame {
    var coordinates: LayoutCoordinates? = null
}

fun Modifier.glassFrame(frame: GlassFrame): Modifier = onPlaced { frame.coordinates = it }

/** What glass panels need: the blurred wallpaper (null: fall back to colours), tint and text colour. */
class GlassEnv(
    val image: GlassImage?,
    val tint: Color,
    /** Whether text on the glass is dark. */
    val darkContent: Boolean,
    val frame: GlassFrame?,
    val screenWidth: Int,
    val screenHeight: Int,
)

val LocalGlass = staticCompositionLocalOf<GlassEnv?> { null }

/**
 * Loads the blurred wallpaper when [appearance] uses glass and provides it to [content].
 * It follows [WallpaperCopy.status], so a changed wallpaper never leaves the old glass behind.
 */
@Composable
fun ProvideGlass(appearance: Appearance, frame: GlassFrame? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val screen = remember(context) { context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds }
    val uses = appearance.usesGlass()
    val status by WallpaperCopy.status.collectAsState()
    val blur = appearance.glass.blurPercent
    val image by produceState<GlassImage?>(null, uses, blur, status, screen) {
        value = if (uses) GlassImages.load(context, screen.width(), screen.height(), blur) else null
    }
    val tint = appearance.glass.tint.color(appearance.glass.tintOpacity)
    val shown = image.takeIf { uses }
    val dark = shown?.let { darkContentOn(tint.toArgb(), tint.alpha, it.average) } ?: false
    val env = remember(shown, tint, dark, frame, screen) { GlassEnv(shown, tint, dark, frame, screen.width(), screen.height()) }
    CompositionLocalProvider(LocalGlass provides env) { content() }
}

/** Whether panels of [kind] are drawn as glass right now (not without the wallpaper). */
@Composable
fun glassActive(kind: GlassKind): Boolean = kind != GlassKind.Off && LocalGlass.current?.image != null

/** Text and icon colours for content on glass of [kind]; without glass the theme's. */
@Composable
fun GlassContent(kind: GlassKind, content: @Composable () -> Unit) {
    val env = LocalGlass.current
    if (!glassActive(kind) || env == null) return content()
    OnPanel(env.darkContent, content)
}

/** Text in dark or light on a panel whose colour is not the theme's. */
@Composable
fun OnPanel(dark: Boolean, content: @Composable () -> Unit) {
    val on = if (dark) Color(0xFF1B1B1F) else Color.White
    val variant = if (dark) Color(0xFF46464F) else Color.White.copy(alpha = 0.78f)
    val scheme = MaterialTheme.colorScheme.copy(onSurface = on, onSurfaceVariant = variant)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalContentColor provides on) { content() }
    }
}

/**
 * Draws glass of [kind] in [shape] behind the content: the blurred wallpaper and the tint,
 * for liquid glass also the lens at the edge and the bright rim. Draws nothing without the
 * wallpaper; callers then keep their colour.
 */
fun Modifier.glass(env: GlassEnv?, shape: Shape, kind: GlassKind): Modifier =
    if (env?.image == null || kind == GlassKind.Off) this else this then GlassElement(env, shape, kind)

private data class GlassElement(val env: GlassEnv, val shape: Shape, val kind: GlassKind) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(env, shape, kind)
    override fun update(node: GlassNode) {
        node.env = env
        node.shape = shape
        node.kind = kind
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "glass"
    }
}

private class GlassNode(var env: GlassEnv, var shape: Shape, var kind: GlassKind) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private val matrix = Matrix()
    private var bitmapShader: BitmapShader? = null
    private var shaderFor: GlassImage? = null
    private var clearShader: BitmapShader? = null
    private var clearFor: GlassImage? = null
    private var lens: Any? = null
    private var outline: Outline? = null
    private var outlineKey: Any? = null
    private var rectHandle: DelegatableNode.RegistrationHandle? = null

    override fun onAttach() {
        // Also moves that change no layout, only a layer above (the homescreen pushed aside by
        // the agenda, a menu scaling in): the part of the wallpaper behind the panel changed.
        rectHandle = registerOnLayoutRectChanged(0, 0) { invalidateDraw() }
    }

    override fun onDetach() {
        rectHandle?.unregister()
        rectHandle = null
    }

    // Moved (page swipe, sheet sliding in, popup window placed): redraw with the new part.
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) = invalidateDraw()

    override fun ContentDrawScope.draw() {
        val image = env.image
        if (image != null && size.width > 0f && size.height > 0f) drawGlass(image)
        drawContent()
    }

    private fun ContentDrawScope.drawGlass(image: GlassImage) {
        val coords = requireLayoutCoordinates()
        if (!coords.isAttached) return
        // Where the panel lies in the screen (or the preview's frame), and how big that is;
        // scaled layers above it count, so the bounds may be smaller than the panel's own size.
        val root = coords.findRootCoordinates()
        val frame = env.frame?.coordinates?.takeIf { it.isAttached && it.findRootCoordinates() == root }
        val rect: Rect
        val frameWidth: Float
        val frameHeight: Float
        if (frame != null) {
            rect = frame.localBoundingBoxOf(coords, clipBounds = false)
            frameWidth = frame.size.width.toFloat()
            frameHeight = frame.size.height.toFloat()
        } else {
            rect = root.localBoundingBoxOf(coords, clipBounds = false).translate(root.positionOnScreen())
            frameWidth = env.screenWidth.toFloat()
            frameHeight = env.screenHeight.toFloat()
        }
        if (rect.width <= 0f || rect.height <= 0f) return
        // Wallpaper pixel → panel pixel.
        val sx = frameWidth / image.bitmap.width * (size.width / rect.width)
        val sy = frameHeight / image.bitmap.height * (size.height / rect.height)
        matrix.setScale(sx, sy)
        matrix.postTranslate(-rect.left * size.width / rect.width, -rect.top * size.height / rect.height)
        val bitmap = bitmapShader.takeIf { shaderFor === image }
            ?: BitmapShader(image.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
                smooth(it)
                bitmapShader = it
                shaderFor = image
            }
        bitmap.setLocalMatrix(matrix)

        val key = Triple(shape, size, layoutDirection)
        val outline = this@GlassNode.outline.takeIf { outlineKey == key }
            ?: shape.createOutline(size, layoutDirection, this).also {
                this@GlassNode.outline = it
                outlineKey = key
            }
        val radius = lensRadius(outline)
        if (radius != null && kind.forSdk(Build.VERSION.SDK_INT) == GlassKind.Liquid && Build.VERSION.SDK_INT >= 33) {
            val clear = clearShader.takeIf { clearFor === image }
                ?: BitmapShader(image.clear, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
                    smooth(it)
                    clearShader = it
                    clearFor = image
                }
            clear.setLocalMatrix(matrix)
            drawOutline(outline, ShaderBrush(liquidShader(clear, outline.bounds, radius, env.tint)))
        } else {
            drawOutline(outline, ShaderBrush(bitmap))
            drawOutline(outline, env.tint)
        }
    }

    /**
     * Corner radius of the rounded rectangle the lens follows, or null for shapes it cannot
     * follow (icon shapes such as the squircle): those get frosted glass.
     */
    private fun ContentDrawScope.lensRadius(outline: Outline): Float? = when (outline) {
        is Outline.Rectangle -> 0f
        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
        is Outline.Generic -> (shape as? BubbleShape)?.corner?.toPx()
    }

    @RequiresApi(33)
    private fun ContentDrawScope.liquidShader(image: Shader, bounds: Rect, radius: Float, tint: Color): Shader {
        val shader = (lens as? RuntimeShader) ?: RuntimeShader(LIQUID_GLASS).also { lens = it }
        val shortSide = minOf(bounds.width, bounds.height)
        shader.setInputShader("image", image)
        shader.setFloatUniform("origin", bounds.left, bounds.top)
        shader.setFloatUniform("size", bounds.width, bounds.height)
        shader.setFloatUniform("radius", radius.coerceIn(0f, shortSide / 2f))
        shader.setFloatUniform("edge", minOf(LensEdge.toPx(), shortSide / 2f))
        shader.setFloatUniform("strength", LensStrength.toPx())
        shader.setFloatUniform("shine", minOf(ShineWidth.toPx(), shortSide / 2f))
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        return shader
    }
}

/** The small picture is blown up four times: smoothly, not in blocks. */
private fun smooth(shader: BitmapShader) {
    if (Build.VERSION.SDK_INT >= 33) shader.filterMode = BitmapShader.FILTER_MODE_LINEAR
}

/** Width of the band at the edge that bends like a lens, how far it bends at most, and the shine's width. */
private val LensEdge = 24.dp
private val LensStrength = 30.dp
private val ShineWidth = 10.dp

/*
 * Liquid glass, on a picture half as blurred as frosted glass:
 * - inside a band along the edge the picture is sampled from further out, steeply near the edge
 *   like light bent by a thick, round glass rim;
 * - red bends a little less and blue a little more there, which gives coloured fringes;
 * - colours are stronger and brighter than the wallpaper's;
 * - a highlight where light from the upper left meets the rim, a weaker one opposite, and a
 *   thin bright rim all round.
 */
private const val LIQUID_GLASS = """
uniform shader image;
uniform float2 origin;
uniform float2 size;
uniform float radius;
uniform float edge;
uniform float strength;
uniform float shine;
uniform float4 tint;

float box(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 half_ = size * 0.5;
    float2 p = coord - origin - half_;
    float inside = -box(p, half_, radius);
    float2 e = float2(0.5, 0.0);
    float2 n = float2(box(p + e.xy, half_, radius) - box(p - e.xy, half_, radius),
                      box(p + e.yx, half_, radius) - box(p - e.yx, half_, radius));
    n = n / max(length(n), 0.0001);
    // Outside the rounded body (a bubble's tip): plain glass, no lens.
    float t = inside < 0.0 ? 0.0 : clamp(1.0 - inside / edge, 0.0, 1.0);
    // A round rim: flat inside, ever steeper towards the edge.
    float bend = (1.0 - sqrt(max(1.0 - t * t, 0.0))) * strength;
    float2 dir = n * bend;
    half4 color = image.eval(coord + dir);
    color.r = image.eval(coord + dir * 0.86).r;
    color.b = image.eval(coord + dir * 1.14).b;

    // Stronger and brighter colours.
    half luma = dot(color.rgb, half3(0.2126, 0.7152, 0.0722));
    color.rgb = mix(half3(luma), color.rgb, 1.35) * 1.06 + 0.03;
    color.rgb = mix(color.rgb, half3(tint.rgb), half(tint.a));

    // Light from the upper left: a highlight on that part of the rim, a weaker one opposite.
    float2 light = normalize(float2(-0.6, -0.8));
    float near = inside < 0.0 ? 0.0 : 1.0 - smoothstep(0.0, shine, inside);
    float facing = dot(n, light);
    float spec = pow(max(facing, 0.0), 3.0) * 0.55 + pow(max(-facing, 0.0), 3.0) * 0.22;
    float rim = (1.0 - smoothstep(0.0, 1.6, inside)) * step(0.0, inside);
    float glow = t * t * 0.06;
    color.rgb = clamp(color.rgb + half(near * near * spec + rim * 0.25 + glow), half3(0.0), half3(1.0));
    color.a = 1.0;
    return color;
}
"""

/**
 * The drawer's glass: fixed to the screen while the drawer slides up, cut off above the drawer's
 * top edge ([top], in pixels), with the drawer's [alpha].
 */
@Composable
fun GlassBackdrop(kind: GlassKind, top: () -> Float, alpha: () -> Float, modifier: Modifier = Modifier) {
    val env = LocalGlass.current
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha() }
            .drawWithContent { clipRect(top = top()) { this@drawWithContent.drawContent() } }
            .glass(env, RectangleShape, kind),
    )
}
