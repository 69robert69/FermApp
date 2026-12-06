package ro.fermapp.app.presentation.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ro.fermapp.app.presentation.theme.FarmColors

/** Chat pieces shared by the copilot and the parcel assistant, so both conversations look alike. */

/** The corner towards the speaker stays sharp, so who said what reads at a glance. */
val MINE_BUBBLE = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 16.dp)
val THEIR_BUBBLE = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp)

/** A round send button that lights up once there is something to send. */
@Composable
fun SendButton(enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = FarmColors.wheat,
            contentColor = FarmColors.wheatInk,
            disabledContainerColor = FarmColors.ridge,
            disabledContentColor = FarmColors.straw,
        ),
    ) { Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send question") }
}
