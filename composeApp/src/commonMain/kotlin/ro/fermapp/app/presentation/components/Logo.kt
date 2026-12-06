package ro.fermapp.app.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ro.fermapp.app.presentation.theme.FarmColors

/**
 * The FermApp mark, the same drawing as the launcher icon: a pine leaf on a lime disc, its veins
 * drawn like field rows seen from above. The 56-unit box is the launcher's 108 viewport cut to the disc.
 */
val FarmMark: ImageVector by lazy {
    ImageVector.Builder("FarmMark", 56.dp, 56.dp, 56f, 56f).apply {
        addPath(pathData = addPathNodes("M28,28m-26,0a26,26 0,1 1,52 0a26,26 0,1 1,-52 0"), fill = SolidColor(FarmColors.lime))
        addPath(pathData = addPathNodes("M14,42C14,24 24,14 42,14C42,32 32,42 14,42Z"), fill = SolidColor(FarmColors.pine))
        addPath(
            stroke = SolidColor(FarmColors.lime),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            pathData = addPathNodes("M18,38L36,20M23,33L23,27M23,33L29,33M29.5,26.5L29.5,21.5M29.5,26.5L34.5,26.5"),
        )
    }.build()
}

@Composable
fun FarmLogo(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Image(FarmMark, contentDescription = "FermApp", modifier = modifier.size(size))
}
