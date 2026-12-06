package ro.fermapp.app.presentation.loading

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import fermapp.composeapp.generated.resources.Res
import fermapp.composeapp.generated.resources.lora
import fermapp.composeapp.generated.resources.lora_italic
import fermapp.composeapp.generated.resources.nunito_sans
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.Font
import ro.fermapp.app.platform.DarkSystemBarIcons
import ro.fermapp.app.platform.SecureStore
import ro.fermapp.app.presentation.components.rememberReducedMotion
import ro.fermapp.app.presentation.loading.plants.alfalfaLoader
import ro.fermapp.app.presentation.loading.plants.cornLoader
import ro.fermapp.app.presentation.loading.plants.potatoLoader
import ro.fermapp.app.presentation.loading.plants.soybeanLoader
import ro.fermapp.app.presentation.loading.plants.sunflowerLoader
import ro.fermapp.app.presentation.loading.plants.wheatLoader

/** Every plant that can grow on the loading screen. Add a new one here. */
val PLANTS: List<PlantLoader> = listOf(cornLoader, sunflowerLoader, wheatLoader, soybeanLoader, potatoLoader, alfalfaLoader)

/** The botanical name printed under each plant, as on a herbarium label. */
private val LATIN = mapOf(
    "corn" to "Zea mays",
    "sunflower" to "Helianthus annuus",
    "wheat" to "Triticum aestivum",
    "soybean" to "Glycine max",
    "potato" to "Solanum tuberosum",
    "alfalfa" to "Medicago sativa",
)

private const val LAST_KEY = "fermapp.loader.last"

/** A random plant, never the one shown at the previous launch when another is available. */
fun pickPlant(plants: List<PlantLoader> = PLANTS, previous: String? = runCatching { SecureStore.get(LAST_KEY) }.getOrNull()): PlantLoader {
    val pool = if (plants.size > 1) plants.filter { it.id != previous } else plants
    return pool.randomOrNull() ?: plants.first()
}

/** A full growth cycle when loading is instant: short enough to never feel slow. */
private const val CYCLE_S = 4.4

/** While a loading step is still running, growth creeps on slowly instead of freezing. */
private const val CREEP_RATE = 0.22
private const val HOLD_MS = 450L
private const val FADE_MS = 550
/** Long enough to read a short sentence before the next one replaces it. */
private const val MESSAGE_MS = 1800L

/** The entrance: each element pops in 60 ms after the previous one and takes 400 ms to settle. */
private const val STAGGER_MS = 60f
private const val POP_MS = 400f
private const val INTRO_MS = 1100
private val EASE_IN_OUT_CUBIC = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val EASE_OUT_CUBIC = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/** Farm messages shown in turn while the app loads. */
val LOADING_MESSAGES = listOf(
    "Loading farm data...",
    "Synchronizing fields...",
    "Checking machinery...",
    "Updating field operations...",
    "Preparing recommendations...",
)
private const val FINAL_MESSAGE = "Loading dashboard..."

/**
 * The loading screen, laid out as a botanical plate: the plant's name and botanical name, a
 * dark organic window where a random plant grows with the real loading progress, and a
 * timeline of its six growth stages. It covers the app, which composes underneath, and calls
 * [onFinish] once it has faded.
 */
@Composable
fun AppLoader(progress: Double, onFinish: () -> Unit) {
    // Chosen once per launch, so the plant never changes mid-animation.
    val plant = remember { pickPlant() }
    LaunchedEffect(plant.id) { runCatching { SecureStore.set(LAST_KEY, plant.id) } }
    LoaderShell(plant, progress, onFinish)
}

@Composable
fun LoaderShell(plant: PlantLoader, realProgress: Double, onFinish: () -> Unit) {
    val real by rememberUpdatedState(realProgress)
    val finish by rememberUpdatedState(onFinish)
    var progress by remember { mutableDoubleStateOf(0.0) }
    var clock by remember { mutableDoubleStateOf(0.0) }
    val fade = remember { Animatable(1f) }
    // With animations turned off in the system, everything appears in place at once and only
    // what the progress drives still changes: the plant, the light and the timeline.
    val reduced = rememberReducedMotion()
    val motion = if (reduced) 0.0 else 1.0
    val intro = remember { Animatable(if (reduced) INTRO_MS.toFloat() else 0f) }
    LaunchedEffect(Unit) { intro.animateTo(INTRO_MS.toFloat(), tween(INTRO_MS, easing = LinearEasing)) }

    // The light page needs dark status bar icons while the plate is on screen.
    DarkSystemBarIcons()

    // Growth never runs ahead of the real progress; while a step is still running it creeps on.
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = min((now - last) / 1e9, 0.05)
                last = now
                clock += dt
                val target = real
                val p = progress
                if (p < target) {
                    progress = min(target, p + dt / CYCLE_S)
                } else if (target < 1) {
                    val ceiling = min(0.95, target + (1 - target) * 0.45)
                    if (p < ceiling) progress = min(ceiling, p + dt * CREEP_RATE / CYCLE_S)
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { progress >= 1 }.first { it }
        delay(HOLD_MS)
        fade.animateTo(0f, tween(FADE_MS, easing = EASE_IN_OUT_CUBIC))
        finish()
    }

    val percent by remember { derivedStateOf { floor(progress * 100 + 1e-6).toInt() } }

    // Plant messages and farm messages alternate; the last moments always say what comes next.
    val messages = remember(plant) {
        buildList {
            for (i in 0 until max(plant.messages.size, LOADING_MESSAGES.size)) {
                LOADING_MESSAGES.getOrNull(i)?.let(::add)
                plant.messages.getOrNull(i)?.let(::add)
            }
        }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MESSAGE_MS)
            tick += 1
        }
    }
    val message = if (percent >= 90) FINAL_MESSAGE else messages[tick % messages.size]

    var stage = 0
    STAGE_STARTS.forEachIndexed { i, start -> if (percent >= kotlin.math.round(start * 100).toInt()) stage = i }

    // The skill's pairing for organic, natural brands: Lora for names, a clean sans for the rest.
    val serif = FontFamily(Font(Res.font.lora, FontWeight.SemiBold), Font(Res.font.lora_italic, FontWeight.Normal, FontStyle.Italic))
    val sans = FontFamily(Font(Res.font.nunito_sans, FontWeight.Medium), Font(Res.font.nunito_sans, FontWeight.Bold))
    val accentInk = inkOf(plant.accent)

    /** How far element [index] is through its pop-in, overshooting slightly before it settles. */
    fun pop(index: Int): Float {
        val k = ((intro.value - index * STAGGER_MS) / POP_MS).coerceIn(0f, 1f)
        return easeOutBack(k.toDouble()).toFloat()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Brush.verticalGradient(listOf(Plate.paper, Plate.paperShade)))
            // The app underneath stays untouchable while the loader covers it.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .semantics {
                contentDescription = "Loading FermApp. ${plant.name}, stage ${stage + 1} of ${STAGE_STARTS.size}: ${plant.stages[stage]}"
                progressBarRangeInfo = ProgressBarRangeInfo(percent / 100f, 0f..1f)
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(WindowInsets.safeDrawing.asPaddingValues()).padding(horizontal = 28.dp, vertical = 24.dp)) {
            // The window takes the room the texts leave, and stays a little taller than wide.
            val windowWidth = min(maxWidth, min(360.dp, maxHeight * 0.48f / 1.12f))
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "FERMAPP",
                        modifier = Modifier.popIn(pop(0)),
                        style = TextStyle(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 3.5.sp, color = Plate.inkMuted),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        plant.name,
                        modifier = Modifier.popIn(pop(1)),
                        style = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 42.sp, lineHeight = 46.sp, color = Plate.ink),
                    )
                    Text(
                        LATIN[plant.id] ?: "",
                        modifier = Modifier.popIn(pop(2)),
                        style = TextStyle(fontFamily = serif, fontStyle = FontStyle.Italic, fontSize = 16.sp, color = accentInk),
                    )
                }

                Canvas(
                    Modifier
                        .size(windowWidth, windowWidth * 1.12f)
                        .graphicsLayer {
                            val k = pop(3)
                            alpha = k.coerceIn(0f, 1f)
                            // The window grows from 92% into place, and swells a touch as the screen fades away.
                            val scale = (0.92f + 0.08f * k) * (1f + 0.06f * (1f - fade.value))
                            scaleX = scale
                            scaleY = scale
                        },
                ) {
                    val bounds = Rect(0f, 0f, size.width, size.height)
                    drawPlateLeaves(bounds, progress, clock, motion)
                    drawWindow(bounds, plant, progress, clock, motion)
                }

                Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.popIn(pop(4)), verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "STAGE ${stage + 1} OF ${STAGE_STARTS.size}",
                                style = TextStyle(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.4.sp, color = Plate.inkMuted),
                            )
                            AnimatedContent(
                                targetState = stage,
                                transitionSpec = {
                                    (fadeIn(tween(360, easing = EASE_OUT_CUBIC)) + slideInVertically(tween(360, easing = EASE_OUT_CUBIC)) { it / 2 }) togetherWith
                                        (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 2 })
                                },
                                label = "stage",
                            ) { shown ->
                                Text(
                                    plant.stages[shown],
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = if (shown == STAGE_STARTS.size - 1) accentInk else Plate.ink),
                                )
                            }
                        }
                        Text(
                            buildAnnotatedString {
                                append(percent.toString())
                                withStyle(SpanStyle(fontSize = 16.sp, color = Plate.inkMuted)) { append("%") }
                            },
                            // Tabular digits: the number changes without the line shifting sideways.
                            style = TextStyle(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = Plate.ink, fontFeatureSettings = "tnum"),
                        )
                    }

                    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                        drawTimeline(progress, stage, plant.accent, clock, motion) { node -> pop(5 + node) }
                    }

                    AnimatedContent(
                        targetState = message,
                        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(200)) },
                        modifier = Modifier.fillMaxWidth().popIn(pop(11)),
                        label = "message",
                    ) { shown ->
                        Text(
                            shown,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Plate.inkMuted),
                        )
                    }
                }
            }
        }
    }
}

/** Pops a block in: it fades up from 12 dp lower and overshoots a touch before settling. */
private fun Modifier.popIn(k: Float): Modifier = graphicsLayer {
    alpha = k.coerceIn(0f, 1f)
    translationY = (1f - k) * 12f * density
}
