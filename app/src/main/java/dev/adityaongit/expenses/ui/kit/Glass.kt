package dev.adityaongit.expenses.ui.kit

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntSize
import dev.adityaongit.expenses.ui.theme.glassGlow
import dev.adityaongit.expenses.ui.theme.glassTint
import dev.adityaongit.expenses.ui.theme.isDark
import dev.adityaongit.expenses.ui.theme.tint
import kotlinx.coroutines.flow.collectLatest

/** What a screen draws, kept as a layer so glass floating above it can blur and bend it. */
class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** The whole app with the glass in it, for a sheet, which stands in a window over all of it. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** Records everything inside into [b]. Glass must be a sibling above it, never inside. */
fun Modifier.backdropSource(b: Backdrop) =
    this.onGloballyPositioned { b.origin = it.positionInRoot() }
        .drawWithContent {
            b.layer.record { this@drawWithContent.drawContent() }
            drawLayer(b.layer)
        }

/**
 * A lens with a round edge. Its middle is flat; within [rim] of the edge it shows what lies further
 * in, more so the closer to the edge, and splits the colours a little, as thick glass does.
 */
private const val LENS =
    """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float rim;
uniform float bend;

float edge(float2 p) {
    float2 q = abs(p) - size * 0.5 + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 at) {
    float2 p = at - size * 0.5;
    float depth = clamp(1.0 + edge(p) / rim, 0.0, 1.0);
    if (depth <= 0.0) return content.eval(at);
    float2 out_ = float2(
        edge(p + float2(1.0, 0.0)) - edge(p - float2(1.0, 0.0)),
        edge(p + float2(0.0, 1.0)) - edge(p - float2(0.0, 1.0)));
    float2 shift = out_ / max(length(out_), 0.001) * (1.0 - sqrt(1.0 - depth * depth)) * bend;
    half4 mid = content.eval(at - shift);
    mid.r = content.eval(at - shift * 0.97).r;
    mid.b = content.eval(at - shift * 1.03).b;
    return mid;
}
"""

private val hasLens = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun lens(size: Size, radius: Float, rim: Float, bend: Float): RenderEffect {
    val shader = RuntimeShader(LENS)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("rim", rim)
    shader.setFloatUniform("bend", bend)
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}

/** Blurred, with stronger colours so they still show through the tint, then bent at the [rim]. */
@RequiresApi(Build.VERSION_CODES.S)
private fun glassEffect(size: Size, radius: Float, blur: Float, rim: Float): RenderEffect {
    val vivid = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.6f) })
    val soft =
        RenderEffect.createColorFilterEffect(
            vivid,
            RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP),
        )
    if (!hasLens) return soft
    return RenderEffect.createChainEffect(lens(size, radius, rim, rim * 1.5f), soft)
}

/** Light caught on the edge of glass, from the top left, and leaving at the bottom right. */
@Composable
private fun rimLight(): Brush {
    val (near, far) = if (isDark) 0.42f to 0.2f else 1f to 0.8f
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = near),
        0.45f to Color.White.copy(alpha = near * 0.2f),
        1f to Color.White.copy(alpha = far),
    )
}

/**
 * Liquid glass, after iOS and the open source Kyant0/backdrop: the screen behind, blurred and bent
 * at the rim, under a thin [tint] with a lit edge. Below Android 12 there is no live blur, so it is
 * a nearly solid panel. Round, unless [corner] is given. It goes on for [below] under its end, for
 * what stands on the edge of the screen.
 */
fun Modifier.glass(
    tint: Color = Color.Unspecified,
    corner: Dp = Dp.Infinity,
    blur: Dp = 6.dp,
    below: Dp = 0.dp,
): Modifier = composed {
    val backdrop = LocalBackdrop.current
    val live = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val body = tint.takeOrElse { glassTint }
    val fill = if (live) body else body.copy(alpha = 0.97f)
    val pane = rememberGraphicsLayer()
    val shape = if (corner == Dp.Infinity) CircleShape else RoundedCornerShape(corner)
    val rim = rimLight()
    val page = MaterialTheme.colorScheme.background
    var at by remember { mutableStateOf(Offset.Zero) }
    this.softShadow(18.dp, if (isDark) 0.4f else 0.12f, shape)
        .onGloballyPositioned { at = it.positionInRoot() }
        .drawWithCache {
            val whole = Size(size.width, size.height + below.toPx())
            val r = corner.toPx().coerceAtMost(whole.minDimension / 2)
            if (live && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pane.renderEffect =
                    glassEffect(whole, r, blur.toPx(), 18.dp.toPx().coerceAtMost(r))
                        .asComposeRenderEffect()
                pane.setRoundRectOutline(Offset.Zero, whole, r)
                pane.clip = true
            }
            onDrawBehind {
                if (live) {
                    pane.record(whole.toIntSize()) {
                        // The blur would thin out at the end of the screen and let it show through.
                        drawRect(page)
                        translate(backdrop.origin.x - at.x, backdrop.origin.y - at.y) {
                            drawLayer(backdrop.layer)
                        }
                    }
                    drawLayer(pane)
                }
                drawRoundRect(fill, size = whole, cornerRadius = CornerRadius(r))
                drawRoundRect(
                    rim,
                    Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                    Size(whole.width - 1.dp.toPx(), whole.height - 1.dp.toPx()),
                    CornerRadius(r),
                    style = Stroke(1.dp.toPx()),
                )
            }
        }
}

/** Glass for what scrolls with the page, which has nothing behind it to show: a tint and a rim. */
fun Modifier.frost(tint: Color = Color.Unspecified): Modifier = composed {
    val c = MaterialTheme.colorScheme
    background(tint.takeOrElse { c.surfaceContainer }, CircleShape)
        .border(1.dp, c.outlineVariant.copy(alpha = 0.7f), CircleShape)
        .border(1.dp, rimLight(), CircleShape)
}

/**
 * The part of a control that slides, while it moves: a drop of clear glass that swells over the
 * [bar] and bends what is on it. [grip] goes from 0, when it is flat and gone, to 1. [at] is its
 * place in the bar.
 */
@Composable
fun Droplet(bar: Backdrop, size: DpSize, grip: () -> Float, at: () -> Offset) {
    val pane = rememberGraphicsLayer()
    val rim = rimLight()
    Box(
        Modifier.offset { at().round() }
            .size(size)
            .graphicsLayer {
                scaleX = 1f + 0.22f * grip()
                scaleY = 1f + 0.3f * grip()
                alpha = (grip() * 2).coerceIn(0f, 1f)
            }
            .softShadow(10.dp, 0.22f)
            .drawBehind {
                val r = this.size.minDimension / 2
                val held = grip().coerceIn(0f, 1f)
                if (held == 0f) return@drawBehind
                if (hasLens)
                    pane.renderEffect =
                        lens(this.size, r, r * 0.45f, r * 0.3f * held).asComposeRenderEffect()
                pane.setRoundRectOutline(Offset.Zero, this.size, r)
                pane.clip = true
                pane.record(this.size.toIntSize()) {
                    translate(-at().x, -at().y) { drawLayer(bar.layer) }
                }
                drawLayer(pane)
                drawRoundRect(Color.White.copy(alpha = 0.08f), cornerRadius = CornerRadius(r))
            }
            .border(1.dp, rim, CircleShape)
    )
}

/** The shadow under what floats: buttons, thumbs and glass. */
fun Modifier.softShadow(radius: Dp, alpha: Float, shape: Shape = CircleShape): Modifier =
    dropShadow(
        shape,
        Shadow(radius, Color.Black.copy(alpha = alpha), offset = DpOffset(0.dp, radius / 4)),
    )

/** How glass moves: quick, and a little past where it is going. */
private val Gel = spring<Float>(dampingRatio = 0.5f, stiffness = 320f)

/**
 * Swells while pressed and springs back, so a tap feels like touching something soft. With a [glow]
 * the light also spreads from the finger.
 */
fun Modifier.press(source: InteractionSource, glow: Color? = null): Modifier = composed {
    val held = remember { Animatable(0f) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(source) {
        source.interactions.collectLatest {
            when (it) {
                is PressInteraction.Press -> {
                    finger = it.pressPosition
                    held.animateTo(1f, Gel)
                }
                is PressInteraction.Release,
                is PressInteraction.Cancel -> {
                    // A quick tap is let go before anything has moved, and should show too.
                    if (held.value < 0.7f) held.animateTo(0.7f, tween(90))
                    held.animateTo(0f, Gel)
                }
            }
        }
    }
    graphicsLayer {
        // By the same few pixels whatever its size, or a card would jump.
        val grown = 1f + held.value * 5.dp.toPx() / size.maxDimension.coerceAtLeast(48.dp.toPx())
        scaleX = grown
        scaleY = grown
    }
        .drawWithContent {
            drawContent()
            if (glow != null && held.value > 0f)
                drawRoundRect(
                    Brush.radialGradient(
                        listOf(glow, glow.copy(alpha = 0f)),
                        finger,
                        size.minDimension * 1.6f,
                    ),
                    cornerRadius = CornerRadius(size.minDimension / 2),
                    alpha = held.value.coerceIn(0f, 1f),
                )
        }
}

/** [clickable] with [press] in place of a ripple. */
fun Modifier.tap(
    label: String? = null,
    role: Role? = Role.Button,
    enabled: Boolean = true,
    glow: Color? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    press(source, glow)
        .clickable(
            source,
            indication = null,
            enabled = enabled,
            onClickLabel = label,
            role = role,
            onClick = onClick,
        )
}

/** A round glass button with an icon. */
@Composable
fun GlassButton(
    icon: ImageVector,
    label: String,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Box(
        Modifier.tap(label, glow = glassGlow, onClick = onClick).size(48.dp).glass(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(24.dp), tint = ink)
    }
}

/** Icon buttons sharing one glass capsule, for the end of a top bar. */
@Composable
fun GlassPill(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.height(48.dp).glass().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
fun PillIcon(icon: ImageVector, label: String, size: Dp = 24.dp, onClick: () -> Unit) {
    Box(
        Modifier.tap(label, glow = glassGlow, onClick = onClick)
            .size(width = 44.dp, height = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(size))
    }
}
