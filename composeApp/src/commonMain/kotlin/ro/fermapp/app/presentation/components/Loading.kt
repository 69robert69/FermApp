package ro.fermapp.app.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import ro.fermapp.app.platform.prefersReducedMotion
import ro.fermapp.app.presentation.theme.CardShape
import ro.fermapp.app.presentation.theme.FarmColors
import ro.fermapp.app.presentation.theme.Radius
import ro.fermapp.app.presentation.theme.Space

/** Read once: the system setting does not change while a loader is on screen. */
@Composable
fun rememberReducedMotion(): Boolean = remember { runCatching { prefersReducedMotion() }.getOrDefault(false) }

/**
 * A placeholder surface with a soft light sweeping across it. The animated value is read
 * only while drawing, so a screen full of skeletons does not recompose on every frame.
 */
@Composable
fun Modifier.shimmer(shape: Shape = RoundedCornerShape(Radius.sm)): Modifier {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "shimmer")
    val sweep = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "sweep")
    val pulse = transition.animateFloat(0.55f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    return clip(shape).drawBehind {
        drawRect(FarmColors.ridge)
        if (reduced) {
            // No movement: a gentle change of brightness still says that something is happening.
            drawRect(FarmColors.crest, alpha = 1f - pulse.value)
            return@drawBehind
        }
        val band = max(size.width * 0.55f, 120f)
        val x = -band + (size.width + band * 2) * sweep.value
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.5f to FarmColors.crest,
                1f to Color.Transparent,
                startX = x - band / 2,
                endX = x + band / 2,
            ),
        )
    }
}

/** One grey bar or block standing in for text or a figure. */
@Composable
fun SkeletonBlock(width: Dp? = null, height: Dp = 14.dp, fraction: Float = 1f, shape: Shape = RoundedCornerShape(Radius.sm)) {
    val size = if (width != null) Modifier.width(width) else Modifier.fillMaxWidth(fraction)
    Box(size.height(height).shimmer(shape))
}

/** The outline of a panel: a title, a row of figures and two lines of text. */
@Composable
fun SkeletonPanel(figures: Int = 3, lines: Int = 2) {
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(FarmColors.furrow).border(1.dp, FarmColors.hairline, CardShape).padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        SkeletonBlock(fraction = 0.42f, height = 18.dp)
        if (figures > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                repeat(figures) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonBlock(fraction = 0.8f, height = 26.dp)
                        SkeletonBlock(fraction = 0.55f, height = 10.dp)
                    }
                }
            }
        }
        repeat(lines) { index -> SkeletonBlock(fraction = if (index == lines - 1) 0.66f else 1f, height = 12.dp) }
    }
}

/** What a screen shows while its first data loads: the shape of the panels that are coming. */
@Composable
fun LoadingSkeleton(panels: Int = 3) {
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = "Loading" },
        verticalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        repeat(panels) { index -> SkeletonPanel(figures = if (index == 0) 3 else 0, lines = if (index == 0) 1 else 3) }
    }
}

/**
 * The app's own busy indicator: a seedling that pushes out of the soil, opens its two leaves
 * and starts again. It stands in for the generic spinner on buttons and inline loads.
 */
@Composable
fun SproutSpinner(size: Dp = 32.dp, color: Color = FarmColors.leaf, soil: Color = FarmColors.wheat, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "sprout")
    val cycle = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "cycle")
    val pulse = transition.animateFloat(0.45f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")
    Canvas(modifier.size(size).semantics { contentDescription = "Loading" }) {
        val t = cycle.value
        val w = this.size.width
        val h = this.size.height
        val stroke = max(w * 0.075f, 1.5f)
        val groundY = h * 0.84f
        val cx = w / 2

        // Growth: the stem rises, the leaves open, it holds a moment, then melts away to start again.
        val grow = if (reduced) 1f else ease(seg(t, 0.0f, 0.42f))
        val open = if (reduced) 1f else ease(seg(t, 0.3f, 0.72f))
        val alpha = if (reduced) pulse.value else 1f - seg(t, 0.86f, 1f)
        val sway = if (reduced) 0f else (sin(t * PI * 2).toFloat() * 4f * grow)

        // The soil: a short curved line with a mound where the seed sits.
        val ground = Path().apply {
            moveTo(w * 0.12f, groundY)
            quadraticTo(cx, groundY - h * 0.08f, w * 0.88f, groundY)
        }
        drawPath(ground, soil, style = Stroke(stroke, cap = StrokeCap.Round))

        if (grow <= 0.01f) return@Canvas
        val topY = groundY - (groundY - h * 0.3f) * grow
        val top = Offset(cx, topY)
        rotate(sway, pivot = Offset(cx, groundY)) {
            val stem = Path().apply {
                moveTo(cx, groundY - stroke * 0.5f)
                quadraticTo(cx + w * 0.05f, (groundY + topY) / 2, top.x, top.y)
            }
            drawPath(stem, color, alpha = alpha, style = Stroke(stroke, cap = StrokeCap.Round))
            if (open > 0.01f) {
                val leaf = w * 0.24f * open
                leafAt(top, leaf, -1f, color, alpha)
                leafAt(top, leaf, 1f, color, alpha)
            }
        }
    }
}

/** One leaf drawn from the top of the stem towards [side] (-1 left, 1 right). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.leafAt(base: Offset, length: Float, side: Float, color: Color, alpha: Float) {
    val tip = Offset(base.x + side * length, base.y - length * 0.55f)
    val leaf = Path().apply {
        moveTo(base.x, base.y)
        quadraticTo(base.x + side * length * 0.2f, tip.y - length * 0.35f, tip.x, tip.y)
        quadraticTo(base.x + side * length * 0.8f, base.y + length * 0.1f, base.x, base.y)
        close()
    }
    drawPath(leaf, color, alpha = alpha)
}

private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun ease(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

/** A centred sprout with an optional caption, for the middle of an empty area. */
@Composable
fun CenteredSprout(caption: String? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        SproutSpinner(40.dp)
        if (caption != null) Txt(caption, TextVariant.Small)
    }
}
