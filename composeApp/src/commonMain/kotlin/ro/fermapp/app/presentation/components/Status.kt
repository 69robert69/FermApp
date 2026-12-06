package ro.fermapp.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.fermapp.app.presentation.theme.FarmColors
import ro.fermapp.app.presentation.theme.PillShape
import ro.fermapp.app.presentation.theme.Space
import ro.fermapp.domain.RotationVerdict

/**
 * Status marks drawn with vector icons. The domain's labels for some states start with an emoji
 * (they are part of the API); on screen the icon carries that meaning instead, so the mark looks
 * the same on every phone and follows the theme's colours.
 */

/** Icon sizes, so marks beside text line up across screens. */
object IconSize {
    val inline = 16.dp
    val row = 20.dp
    val action = 24.dp
}

/** An icon followed by a line of text in the same colour. */
@Composable
fun IconText(icon: ImageVector, text: String, color: Color, variant: TextVariant = TextVariant.Small, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(if (variant == TextVariant.Small) IconSize.inline else IconSize.row))
        Txt(text, variant, color = color)
    }
}

/** A warning or conflict line: amber for advice, rust for a real problem. */
@Composable
fun WarningLine(text: String, color: Color = FarmColors.amber, variant: TextVariant = TextVariant.Small) =
    IconText(Icons.Outlined.WarningAmber, text, color, variant)

val VERDICT_COLORS = mapOf(
    RotationVerdict.RECOMMENDED to FarmColors.leaf,
    RotationVerdict.ACCEPTABLE to FarmColors.amber,
    RotationVerdict.NOT_RECOMMENDED to FarmColors.rust,
)

private val VERDICT_MARKS = mapOf(
    RotationVerdict.RECOMMENDED to (Icons.Outlined.CheckCircle to "Recommended"),
    RotationVerdict.ACCEPTABLE to (Icons.Outlined.WarningAmber to "Acceptable"),
    RotationVerdict.NOT_RECOMMENDED to (Icons.Outlined.HighlightOff to "Not recommended"),
)

/** The crop rotation verdict as an icon and a word, in the verdict's colour. */
@Composable
fun VerdictLabel(verdict: RotationVerdict, variant: TextVariant = TextVariant.Body) {
    val (icon, text) = VERDICT_MARKS.getValue(verdict)
    IconText(icon, text, VERDICT_COLORS.getValue(verdict), variant)
}

/** Marks a task or advice that the assistant generated. */
@Composable
fun AiBadge() {
    Row(
        Modifier.clip(PillShape).background(FarmColors.wheat.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, tint = FarmColors.wheat, modifier = Modifier.size(14.dp))
        Text("AI generated", style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, color = FarmColors.wheat))
    }
}

/**
 * The next step of a task (Start, Done, Reopen) as a compact tonal button: it looks pressable,
 * is announced as a button and keeps the 48dp touch target.
 */
@Composable
fun StepButton(label: String, onClick: () -> Unit, color: Color = FarmColors.wheat) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(PillShape).background(color.copy(alpha = 0.14f))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = Space.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = color), maxLines = 1)
    }
}
