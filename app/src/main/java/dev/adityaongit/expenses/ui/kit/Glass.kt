package dev.adityaongit.expenses.ui.kit

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.ui.theme.isDark
import dev.adityaongit.expenses.ui.theme.tint

/** What a screen draws, kept as a layer so glass floating above it can blur and bend it. */
class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Records everything inside into [b]. Glass must be a sibling above it, never inside. */
fun Modifier.backdropSource(b: Backdrop) =
    this.onGloballyPositioned { b.origin = it.positionInRoot() }
        .drawWithContent {
            b.layer.record { this@drawWithContent.drawContent() }
            drawLayer(b.layer)
        }

/** Bends the backdrop inwards near a rounded edge, the way thick glass does. */
private const val LENS =
    """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float rim;
uniform float bend;
float sd(float2 p) {
    float2 q = abs(p) - size * 0.5 + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}
half4 main(float2 xy) {
    float2 p = xy - size * 0.5;
    float t = clamp(1.0 + sd(p) / rim, 0.0, 1.0);
    if (t <= 0.0) return content.eval(xy);
    float2 n = float2(sd(p + float2(1.0, 0.0)) - sd(p - float2(1.0, 0.0)), sd(p + float2(0.0, 1.0)) - sd(p - float2(0.0, 1.0)));
    n = n / max(length(n), 0.001);
    return content.eval(clamp(xy - n * t * t * bend, float2(0.0), size));
}
"""

@RequiresApi(Build.VERSION_CODES.S)
private fun glassEffect(size: Size, radius: Float, blur: Float, rim: Float): RenderEffect {
    val soft = RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || rim <= 0f) return soft
    val lens =
        RuntimeShader(LENS).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("radius", radius)
            setFloatUniform("rim", rim)
            setFloatUniform("bend", rim * 1.4f)
        }
    return RenderEffect.createChainEffect(
        RenderEffect.createRuntimeShaderEffect(lens, "content"),
        soft,
    )
}

/**
 * Liquid glass: the screen behind, blurred and bent at the rim, under a thin tint with a lit edge.
 * Below Android 12 there is no live blur, so it is a nearly solid panel.
 */
fun Modifier.glass(): Modifier = composed {
    val backdrop = LocalBackdrop.current
    val dark = isDark
    val live = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val body =
        MaterialTheme.colorScheme.run { if (dark) surfaceContainerHigh else surfaceContainerLowest }
    val fill = body.copy(alpha = if (live) (if (dark) 0.62f else 0.78f) else 0.96f)
    val lit =
        if (dark)
            listOf(
                Color.White.copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.12f),
            )
        else
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.25f),
                Color.White.copy(alpha = 0.7f),
            )
    val pane = rememberGraphicsLayer()
    var at by remember { mutableStateOf(Offset.Zero) }
    this.softShadow(14.dp, if (dark) 0.36f else 0.07f)
        .onGloballyPositioned { at = it.positionInRoot() }
        .drawBehind {
            val r = size.minDimension / 2
            if (live && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pane.renderEffect =
                    glassEffect(size, r, 14.dp.toPx(), 12.dp.toPx().coerceAtMost(r))
                        .asComposeRenderEffect()
                pane.setRoundRectOutline(Offset.Zero, size, r)
                pane.clip = true
                pane.record(IntSize(size.width.toInt(), size.height.toInt())) {
                    translate(backdrop.origin.x - at.x, backdrop.origin.y - at.y) {
                        drawLayer(backdrop.layer)
                    }
                }
                drawLayer(pane)
            }
            drawRoundRect(fill, cornerRadius = CornerRadius(r))
        }
        .border(1.dp, Brush.verticalGradient(lit), CircleShape)
}

/** The shadow under what floats: buttons, thumbs and glass. */
fun Modifier.softShadow(radius: Dp, alpha: Float): Modifier =
    dropShadow(
        CircleShape,
        Shadow(radius, Color.Black.copy(alpha = alpha), offset = DpOffset(0.dp, radius / 4)),
    )

/** Shrinks a little while pressed, on a spring, so a tap feels like touching something. */
fun Modifier.press(source: MutableInteractionSource): Modifier = composed {
    val down by source.collectIsPressedAsState()
    val s by
        animateFloatAsState(
            if (down) 0.96f else 1f,
            spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
            label = "press",
        )
    graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/** [clickable] with [press] in place of a ripple. */
fun Modifier.tap(
    label: String? = null,
    role: Role? = Role.Button,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    press(source)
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
        Modifier.tap(label, onClick = onClick).size(48.dp).glass(),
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
        Modifier.tap(label, onClick = onClick).size(width = 44.dp, height = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(size))
    }
}
