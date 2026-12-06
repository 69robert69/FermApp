package ro.fermapp.app.presentation.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ro.fermapp.app.platform.bodyFontFamily
import ro.fermapp.app.platform.displayFontFamily

/**
 * A modern agri-tech palette: deep pine ink and fresh lime on a pale field cream, with white
 * cards. The names stay those of the field so every screen keeps its meaning: loam is the page,
 * furrow a card, chaff the main ink, straw the quiet ink, wheat the accent.
 */
object FarmColors {
    /** The page: a pale, slightly green cream. */
    val loam = Color(0xFFF2F3EE)
    /** Cards, rows and sheets. */
    val furrow = Color(0xFFFFFFFF)
    /** Raised or pressed areas inside a card, progress tracks. */
    val ridge = Color(0xFFE9EBE2)
    val crest = Color(0xFFE3E4D4)
    val line = Color(0xFFD5D9CA)
    /** A hairline that gives white cards an edge on the cream page without a heavy border. */
    val hairline = Color(0x1404303B)
    /** Main ink: deep pine. */
    val chaff = Color(0xFF04303B)
    /** Quiet ink for labels and secondary lines. */
    val straw = Color(0xFF5B6B6E)
    /** The accent on light ground (selection, links, key figures): pine. */
    val wheat = Color(0xFF04303B)
    /** Ink on a wheat fill: lime on pine. */
    val wheatInk = Color(0xFFE7F352)
    /** The signature lime, for primary calls to action and for lines on dark or busy ground (the map). */
    val lime = Color(0xFFE7F352)
    val limeInk = Color(0xFF04303B)
    /** Pine as a deep surface, for hero panels, and the lighter pine of things on it. */
    val pine = Color(0xFF04303B)
    val pineSoft = Color(0xFF0E4A58)
    val leaf = Color(0xFF2A7F48)
    val water = Color(0xFF1F78A3)
    val rust = Color(0xFFC4472A)
    val amber = Color(0xFFA86A0F)
}

object Space {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radii: one generous family, so nested shapes line up. */
object Radius {
    val sm = 10.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

/** The shape of every panel, list row and card, and of the borders drawn around them. */
val CardShape = RoundedCornerShape(Radius.lg)
val ControlShape = RoundedCornerShape(Radius.md)
val PillShape = RoundedCornerShape(50)

/** Motion: short for feedback, a little longer for things that enter, always eased. */
object Motion {
    const val quick = 150
    const val standard = 260
    const val enter = 360
    val easeOut = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val easeInOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
}

/** Figures use tabular digits, so counters and timers do not jitter as they change. */
private const val TABULAR = "tnum"

/**
 * Text styles of the app: display, title, subtitle, body, small and the condensed figure.
 * Titles and figures use the tight display face with negative tracking; reading text uses the body face.
 */
object FarmText {
    val display = TextStyle(fontFamily = displayFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 36.sp, color = FarmColors.chaff, letterSpacing = (-0.04).em)
    val title = TextStyle(fontFamily = displayFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp, color = FarmColors.chaff, letterSpacing = (-0.02).em)
    val subtitle = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = FarmColors.chaff, letterSpacing = (-0.01).em)
    val body = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, color = FarmColors.chaff)
    val small = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, color = FarmColors.straw)
    val label = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, color = FarmColors.straw, letterSpacing = 0.6.sp)
    val figure = TextStyle(
        fontFamily = displayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        color = FarmColors.chaff,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = TABULAR,
    )
}

private val colorScheme = lightColorScheme(
    // Filled buttons are pine pills with lime text; text buttons read in pine on the cream page.
    primary = FarmColors.pine,
    onPrimary = FarmColors.lime,
    // Floating action buttons and tonal highlights are lime.
    primaryContainer = FarmColors.lime,
    onPrimaryContainer = FarmColors.limeInk,
    secondary = FarmColors.leaf,
    onSecondary = Color.White,
    secondaryContainer = FarmColors.lime,
    onSecondaryContainer = FarmColors.limeInk,
    tertiary = FarmColors.water,
    onTertiary = Color.White,
    background = FarmColors.loam,
    onBackground = FarmColors.chaff,
    surface = FarmColors.furrow,
    onSurface = FarmColors.chaff,
    surfaceVariant = FarmColors.ridge,
    onSurfaceVariant = FarmColors.straw,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = FarmColors.ridge,
    inverseSurface = FarmColors.pine,
    inverseOnSurface = Color.White,
    inversePrimary = FarmColors.lime,
    outline = FarmColors.line,
    outlineVariant = FarmColors.crest,
    error = FarmColors.rust,
    onError = Color.White,
    scrim = Color(0xFF021C23),
)

/**
 * Material components (buttons, fields, dialogs, snackbars) read the same type scale as the
 * screens, but without its colours: a component picks its own content colour (lime on a pine
 * button, pine on a text button), and a colour baked into the style would override it.
 */
private fun TextStyle.forMaterial() = copy(color = Color.Unspecified)

private val typography = Typography(
    headlineMedium = FarmText.display.forMaterial(),
    headlineSmall = FarmText.title.copy(fontSize = 24.sp, lineHeight = 30.sp).forMaterial(),
    titleLarge = FarmText.title.forMaterial(),
    titleMedium = FarmText.subtitle.forMaterial(),
    titleSmall = FarmText.subtitle.copy(fontSize = 14.sp, lineHeight = 20.sp).forMaterial(),
    bodyLarge = FarmText.body.forMaterial(),
    bodyMedium = FarmText.body.forMaterial(),
    bodySmall = FarmText.small.forMaterial(),
    labelLarge = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = bodyFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

@Composable
fun FarmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(Radius.sm),
            medium = ControlShape,
            large = CardShape,
            extraLarge = RoundedCornerShape(Radius.xl),
        ),
    ) {
        // Plain text outside any surface is pine ink in the body face; components still set their own colour.
        CompositionLocalProvider(
            LocalContentColor provides FarmColors.chaff,
            LocalTextStyle provides FarmText.body.forMaterial(),
            content = content,
        )
    }
}

fun healthColor(healthClass: String?): Color = when (healthClass) {
    "GOOD" -> FarmColors.leaf
    "MODERATE" -> FarmColors.amber
    "PROBLEM" -> FarmColors.rust
    else -> FarmColors.straw
}

/** A colour written as #RRGGBB in the domain, as a Compose colour. */
fun hexColor(hex: String): Color {
    val value = hex.removePrefix("#").toLong(16)
    return Color(0xFF000000 or value)
}
