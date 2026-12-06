package ro.fermapp.app.presentation.loading

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * The loading screen as a botanical plate: a warm paper page with a dark, organic window in
 * the middle where the plant grows in a cut-away of sky and soil. Style from the ui-ux-pro-max
 * skill's direction for farm apps (Organic Biophilic with Nature Distilled tones): earthy warm
 * colours, organic curves, soft natural shadows and a slow breathing motion.
 */

/** The plate's palette: paper, sand and clay around a deep olive window. */
object Plate {
    val paper = Color(0xFFF5F0E1)
    val paperShade = Color(0xFFEDE4CF)
    val sand = Color(0xFFDCCFB3)
    val ink = Color(0xFF2A2117)
    val inkMuted = Color(0xFF6B5B45)
    val sage = Color(0xFF8FA27A)
    val olive = Color(0xFF5E7140)
    val leafDark = Color(0xFF4F7A32)
    val windowNight = Color(0xFF16200F)
    val windowDay = Color(0xFF2E4128)
}

/** The plant's light accent, darkened until it reads as text on the paper. */
fun inkOf(accent: Color): Color = mix(accent, Plate.ink, 0.5)

private class Mote(val x: Double, val y: Double, val r: Double, val speed: Double, val phase: Double)

private val WINDOW_MOTES = List(9) { i -> Mote(hash(i + 701), hash(i + 733), 0.8 + hash(i + 757) * 1.2, 0.05 + hash(i + 787) * 0.06, hash(i + 811) * PI * 2) }

/** Fixed irregularity of the window's outline, so it reads as hand-cut rather than a perfect oval. */
private val OUTLINE = List(10) { i -> 0.96 + hash(i + 901) * 0.07 }

/**
 * The window's outline: ten points around an oval, joined by curves through their midpoints.
 * While [motion] is on, each point swells and settles on a slow five-second breath.
 */
fun windowPath(bounds: Rect, clock: Double, motion: Double): Path {
    val cx = bounds.center.x
    val cy = bounds.center.y
    val rx = bounds.width / 2
    val ry = bounds.height / 2
    val points = OUTLINE.mapIndexed { i, base ->
        val angle = -PI / 2 + i * 2 * PI / OUTLINE.size
        val breath = 0.03 * sin(clock * 2 * PI / 5.0 + i * 1.7) * motion
        val r = base + breath
        Offset((cx + cos(angle) * rx * r).toFloat(), (cy + sin(angle) * ry * r).toFloat())
    }
    val path = Path()
    val first = midpoint(points.last(), points.first())
    path.moveTo(first.x, first.y)
    for (i in points.indices) {
        val next = midpoint(points[i], points[(i + 1) % points.size])
        path.quadraticTo(points[i].x, points[i].y, next.x, next.y)
    }
    path.close()
    return path
}

private fun midpoint(a: Offset, b: Offset) = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)

/**
 * Draws the window: its soft shadow on the paper, then, clipped to the outline, a sky that
 * lightens with the progress, the soil cut-away and the growing plant.
 */
fun DrawScope.drawWindow(bounds: Rect, plant: PlantLoader, progress: Double, clock: Double, motion: Double) {
    val outline = windowPath(bounds, clock * motion, motion)
    val day = seg(progress, 0.0, 1.0)

    // A natural shadow: a soft, wide oval under the window rather than a hard drop shadow.
    val shadowCenter = Offset(bounds.center.x, bounds.bottom - bounds.height * 0.02f)
    drawOval(
        Brush.radialGradient(0f to Plate.ink.copy(alpha = 0.18f), 1f to Color.Transparent, center = shadowCenter, radius = bounds.width * 0.55f),
        topLeft = Offset(bounds.left - bounds.width * 0.05f, shadowCenter.y - bounds.height * 0.08f),
        size = Size(bounds.width * 1.1f, bounds.height * 0.18f),
    )

    clipPath(outline) {
        // The scene is scaled so its whole 200 x 240 box, roots included, fits the window's height.
        val scale = bounds.height / VB_H.toFloat() * 0.98f
        val left = bounds.center.x - VB_W.toFloat() * scale / 2
        val top = bounds.top + bounds.height * 0.01f
        val ground = top + GROUND.toFloat() * scale

        drawRect(
            Brush.verticalGradient(
                0f to mix(Plate.windowNight, Plate.windowDay, day),
                1f to mix(Plate.windowNight, mix(Plate.windowDay, plant.accent, 0.25), day),
                startY = bounds.top,
                endY = ground,
            ),
            topLeft = bounds.topLeft,
            size = Size(bounds.width, ground - bounds.top),
        )
        // Morning light gathers behind the plant in its own colour.
        val glowCenter = Offset(bounds.center.x, top + 70f * scale)
        val glow = (0.25 + 0.75 * seg(progress, 0.05, 0.95)).toFloat()
        drawCircle(
            Brush.radialGradient(0f to plant.accent.copy(alpha = 0.32f * glow), 0.6f to plant.accent.copy(alpha = 0.06f * glow), 1f to Color.Transparent, center = glowCenter, radius = bounds.width * 0.55f),
            radius = bounds.width * 0.55f,
            center = glowCenter,
        )
        // The soil cut-away, with a lighter rim where the plant breaks through.
        drawRect(
            Brush.verticalGradient(0f to Soil.top, 0.5f to Soil.mid, 1f to Soil.bottom, startY = ground, endY = bounds.bottom),
            topLeft = Offset(bounds.left, ground),
            size = Size(bounds.width, bounds.bottom - ground),
        )
        drawLine(Soil.rim, Offset(bounds.left, ground), Offset(bounds.right, ground), strokeWidth = 1.4f * scale)
        drawOval(Color.Black, topLeft = Offset(bounds.center.x - 22 * scale, ground - 2.5f * scale), size = Size(44 * scale, 5 * scale), alpha = 0.22f)

        withTransform({
            translate(left, top)
            scale(scale, scale, Offset.Zero)
        }) {
            plant.draw(Pen(this), PlantFrame(progress, clock, motion))
        }

        // Pollen drifts up through the window, brighter as the plant matures.
        val t = clock * motion
        for (mote in WINDOW_MOTES) {
            val y = bounds.bottom - (((mote.y + t * mote.speed) % 1.0) * bounds.height).toFloat()
            val x = bounds.left + (mote.x * bounds.width + sin(t * 0.6 + mote.phase) * 8 * density).toFloat()
            drawCircle(Plate.paper, radius = (mote.r * density).toFloat(), center = Offset(x, y), alpha = (0.15 + 0.35 * progress).toFloat())
        }
    }

    // A fine paper-coloured edge, like a cut-out mounted on the page.
    drawPath(outline, Plate.paper.copy(alpha = 0.6f), style = Stroke(width = 1.5f * density))
}

/**
 * Two flat leaves tucked behind the window's lower corners. They unfurl with the progress and
 * sway gently, echoing the plant inside.
 */
fun DrawScope.drawPlateLeaves(bounds: Rect, progress: Double, clock: Double, motion: Double) {
    val unfurl = (0.55 + 0.45 * easeOutBack(seg(progress, 0.05, 0.6))).toFloat()
    val sway = (4 * sin(clock * 2 * PI / 5.5) * motion).toFloat()
    val size = bounds.width * 0.32f * unfurl
    leaf(Offset(bounds.left + bounds.width * 0.12f, bounds.bottom - bounds.height * 0.1f), size, -128f + sway, Plate.olive)
    leaf(Offset(bounds.left + bounds.width * 0.08f, bounds.bottom - bounds.height * 0.18f), size * 0.7f, -160f - sway, Plate.sage)
    leaf(Offset(bounds.right - bounds.width * 0.12f, bounds.bottom - bounds.height * 0.1f), size * 0.9f, -52f - sway, Plate.sage)
}

private fun DrawScope.leaf(base: Offset, length: Float, angle: Float, color: Color) {
    rotate(angle, pivot = base) {
        val tip = Offset(base.x + length, base.y)
        val path = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x + length * 0.45f, base.y - length * 0.32f, tip.x, tip.y)
            quadraticTo(base.x + length * 0.45f, base.y + length * 0.32f, base.x, base.y)
            close()
        }
        drawPath(path, color)
        drawLine(Plate.paper.copy(alpha = 0.45f), base, Offset(base.x + length * 0.85f, base.y), strokeWidth = length * 0.025f, cap = StrokeCap.Round)
    }
}

/**
 * The six growth stages as a timeline: finished stages are filled with a check, the current
 * one is a ring that fills as the stage advances, the rest wait as outlines. [appear] lets each
 * node pop in on its own beat during the entrance.
 */
fun DrawScope.drawTimeline(progress: Double, stage: Int, accent: Color, clock: Double, motion: Double, appear: (Int) -> Float) {
    val count = STAGE_STARTS.size
    val r = min(size.height / 2 - 2 * density, 10 * density)
    val inset = r + 2 * density
    val step = (size.width - inset * 2) / (count - 1)
    val cy = size.height / 2
    val lineWidth = 2.5f * density

    // The track, and its filled part up to the current point in the current stage.
    drawLine(Plate.sand, Offset(inset, cy), Offset(size.width - inset, cy), strokeWidth = lineWidth, cap = StrokeCap.Round)
    val current = STAGE_STARTS.getOrElse(stage) { 0.0 }
    val next = STAGE_STARTS.getOrElse(stage + 1) { 1.0 }
    val within = seg(progress, current, next).toFloat()
    val reached = inset + step * (stage + if (stage < count - 1) within else 0f)
    drawLine(Plate.leafDark, Offset(inset, cy), Offset(reached, cy), strokeWidth = lineWidth, cap = StrokeCap.Round)

    val accentInk = inkOf(accent)
    for (i in 0 until count) {
        val k = appear(i)
        if (k <= 0f) continue
        val center = Offset(inset + step * i, cy)
        val radius = r * k
        when {
            i < stage || (i == count - 1 && progress >= 1) -> {
                drawCircle(Plate.leafDark, radius, center)
                val check = Path().apply {
                    moveTo(center.x - radius * 0.42f, center.y + radius * 0.02f)
                    lineTo(center.x - radius * 0.1f, center.y + radius * 0.34f)
                    lineTo(center.x + radius * 0.45f, center.y - radius * 0.3f)
                }
                drawPath(check, Plate.paper, style = Stroke(width = radius * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            i == stage -> {
                // A soft halo breathes around the stage in progress.
                val pulse = if (motion > 0) (0.5 + 0.5 * sin(clock * 2 * PI / 1.4)).toFloat() else 0.5f
                drawCircle(accent.copy(alpha = 0.18f + 0.14f * pulse), radius * (1.35f + 0.15f * pulse), center)
                drawCircle(Plate.paper, radius, center)
                drawArc(
                    accentInk,
                    startAngle = -90f,
                    sweepAngle = 360f * within,
                    useCenter = true,
                    topLeft = Offset(center.x - radius * 0.62f, center.y - radius * 0.62f),
                    size = Size(radius * 1.24f, radius * 1.24f),
                )
                drawCircle(accentInk, radius, center, style = Stroke(width = 2f * density))
            }
            else -> {
                drawCircle(Plate.paper, radius, center)
                drawCircle(Plate.sand, radius, center, style = Stroke(width = 2f * density))
            }
        }
    }
}

/** Overshoots a little and settles: the skill's back-out (1.4) easing for things that pop in. */
fun easeOutBack(x: Double, overshoot: Double = 1.4): Double {
    val c3 = overshoot + 1
    val d = x - 1
    return 1 + c3 * d * d * d + overshoot * d * d
}
