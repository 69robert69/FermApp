package ro.fermapp.app.presentation.screens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ro.fermapp.app.data.canPlan
import ro.fermapp.app.data.rememberAuth
import ro.fermapp.app.navigation.Navigator
import ro.fermapp.app.navigation.Routes
import ro.fermapp.app.navigation.Tab
import ro.fermapp.app.presentation.components.ListItemRow
import ro.fermapp.app.presentation.components.Screen
import ro.fermapp.app.presentation.components.Section
import ro.fermapp.app.presentation.theme.FarmColors

/** One destination in the More list: a tab that lives behind More, or a stack screen. */
private class MoreItem(val title: String, val subtitle: String, val icon: ImageVector, val tint: Color, val open: (Navigator) -> Unit)

/**
 * The bottom bar keeps five primary places; everything else is one tap away here, grouped by
 * what the farmer is doing: following the season, or managing the farm.
 */
@Composable
fun MoreScreen(navigator: Navigator) {
    val auth = rememberAuth()
    val season = listOf(
        MoreItem("Calendar", "Tasks and field work by day and week", Icons.Outlined.CalendarMonth, FarmColors.wheat) { it.selectTab(Tab.CALENDAR) },
        MoreItem("Irrigation", "Start, follow and stop watering runs", Icons.Outlined.WaterDrop, FarmColors.water) { it.selectTab(Tab.IRRIGATION) },
        MoreItem("Reports", "Work, costs and yields to export", Icons.Outlined.Assessment, FarmColors.amber) { it.selectTab(Tab.REPORTS) },
        MoreItem("AI assistant", "Ask about your fields, weather and costs", Icons.Outlined.Spa, FarmColors.leaf) { it.selectTab(Tab.AI) },
    )
    val manage = buildList {
        add(MoreItem("Machines", "Tractors and implements, live on the map", Icons.Outlined.Agriculture, FarmColors.wheat) { it.open(Routes.Machines) })
        add(MoreItem("Farm catalog", "Seeds, fertilisers and crop protection", Icons.AutoMirrored.Outlined.MenuBook, FarmColors.leaf) { it.open(Routes.Catalog) })
        if (canPlan(auth.role)) {
            add(MoreItem("Financial dashboard", "Cost per hectare and profit by parcel", Icons.Outlined.Payments, FarmColors.amber) { it.open(Routes.FinancialDashboard) })
        }
        add(MoreItem("Settings", "Farm, team, sync and account", Icons.Outlined.Settings, FarmColors.straw) { it.open(Routes.Settings) })
    }

    Screen(title = "More", eyebrow = "Tools and settings") {
        Section("Season") { season.forEach { MoreRow(it, navigator) } }
        Section("Farm") { manage.forEach { MoreRow(it, navigator) } }
    }
}

@Composable
private fun MoreRow(item: MoreItem, navigator: Navigator) {
    ListItemRow(
        title = item.title,
        subtitle = item.subtitle,
        leading = {
            // A tinted tile behind the icon, so each destination is recognisable at a glance.
            Box(Modifier.size(44.dp).clip(CircleShape).background(item.tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(item.icon, null, tint = item.tint, modifier = Modifier.size(22.dp))
            }
        },
        trailing = {
            Box(Modifier.size(32.dp).clip(CircleShape).background(FarmColors.loam), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = FarmColors.chaff, modifier = Modifier.size(20.dp))
            }
        },
        onClick = { item.open(navigator) },
    )
}
