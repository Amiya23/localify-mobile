package com.amiya.localify.navigation

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.ui.home.HomeIcons
import com.amiya.localify.ui.library.LibraryIcons
import com.amiya.localify.ui.search.SearchIcons
import androidx.compose.ui.res.stringResource
import com.amiya.localify.R

@Composable
fun LocalifyBottomNavigation(
    navController: NavHostController,
    /** The tab the user is "in". Hoisted: this composable leaves composition on Now Playing. */
    activeTabRoute: String,
    /** Current top route, used to tell a tab root from a detail screen pushed on top of it. */
    currentRoute: String?,
    /**
     * Called with the tab base route the user tapped. The bar cannot always derive this:
     * `restoreState` can bring a saved detail screen back on top, so the destination after
     * a tap is not necessarily a tab route.
     */
    onTabSelected: (String) -> Unit,
    /**
     * Render as a vertical rail. Used when the window is short (phone in landscape): a
     * bottom bar plus the mini-player left almost no height for the content itself.
     */
    rail: Boolean = false
) {
    val items = listOf(
        BottomNavItem(AppRoutes.HOME, R.string.home, { selected -> HomeIcons.Home(selected) }),
        BottomNavItem(AppRoutes.SEARCH, R.string.search, { selected -> SearchIcons.Search(selected) }),
        BottomNavItem(AppRoutes.LIBRARY_BASE, R.string.library, { selected -> LibraryIcons.Library(selected) }),
    )
    // The bar is visible on detail screens too, so the top entry is often not a tab.
    // [activeTabRoute] keeps the tab the user came from lit: inside a playlist opened
    // from Library, Library stays lit instead of the bar going completely dead.
    val onTabDestination = AppRoutes.isTabRoute(currentRoute)

    fun onTabClick(item: BottomNavItem, isSelected: Boolean) {
        val destination = if (item.route == AppRoutes.LIBRARY_BASE) AppRoutes.library() else item.route
        // Library's destination route is the pattern "library?tab={tab}", not the base
        // path, so popping back to it needs the pattern. Resolved at tap time: the graph
        // does not exist yet during the first composition.
        val tabRootRoute = if (item.route == AppRoutes.LIBRARY_BASE) AppRoutes.LIBRARY else item.route
        // Report the tab first: `restoreState` may land on a saved detail screen,
        // and the highlight must follow the tap, not the destination.
        onTabSelected(item.route.substringBefore("?"))
        when {
            // Tapping the tab you are already in, while a detail screen is on top,
            // used to do nothing: the bar was visible but the tap was a dead end.
            // Pop back to that tab's root instead of navigating again.
            isSelected && !onTabDestination ->
                navController.popBackStack(tabRootRoute, inclusive = false)
            // Already at that tab's root: do nothing. Navigating again would
            // re-apply the "all" argument and silently drop the sub-tab the user
            // had picked (Artists -> All on a re-tap of Library).
            isSelected -> Unit
            else -> navController.navigate(destination) {
                popUpTo(navController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val icon: @Composable (BottomNavItem, Boolean) -> Unit = { item, isSelected ->
        Icon(
            imageVector = item.icon(isSelected),
            contentDescription = stringResource(item.labelRes),
            tint = if (isSelected) LocalifyColors.PrimaryRed else LocalifyColors.TextMuted
        )
    }
    val label: @Composable (BottomNavItem, Boolean) -> Unit = { item, isSelected ->
        Text(
            text = stringResource(item.labelRes),
            color = if (isSelected) LocalifyColors.PrimaryRed else LocalifyColors.TextMuted,
            fontSize = 12.sp
        )
    }

    if (rail) {
        NavigationRail(
            containerColor = LocalifyColors.BackgroundPrimary,
            contentColor = LocalifyColors.TextPrimary
        ) {
            Spacer(Modifier.weight(1f))
            items.forEach { item ->
                val isSelected = activeTabRoute == item.route.substringBefore("?")
                NavigationRailItem(
                    selected = isSelected,
                    onClick = { onTabClick(item, isSelected) },
                    icon = { icon(item, isSelected) },
                    label = { label(item, isSelected) },
                    alwaysShowLabel = true,
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = LocalifyColors.PrimaryRed,
                        unselectedIconColor = LocalifyColors.TextMuted,
                        selectedTextColor = LocalifyColors.PrimaryRed,
                        unselectedTextColor = LocalifyColors.TextMuted,
                        indicatorColor = LocalifyColors.PrimaryRedSoft.copy(alpha = 0.15f)
                    )
                )
            }
            Spacer(Modifier.weight(1f))
        }
        return
    }

    NavigationBar(
        containerColor = LocalifyColors.BackgroundPrimary,
        contentColor = LocalifyColors.TextPrimary
    ) {
        items.forEach { item ->
            val isSelected = activeTabRoute == item.route.substringBefore("?")
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabClick(item, isSelected) },
                icon = { icon(item, isSelected) },
                label = { label(item, isSelected) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = LocalifyColors.PrimaryRed,
                    unselectedIconColor = LocalifyColors.TextMuted,
                    selectedTextColor = LocalifyColors.PrimaryRed,
                    unselectedTextColor = LocalifyColors.TextMuted,
                    indicatorColor = LocalifyColors.PrimaryRedSoft.copy(alpha = 0.15f)
                )
            )
        }
    }
}

private data class BottomNavItem(
    val route: String,
    @androidx.annotation.StringRes val labelRes: Int,
    val icon: (Boolean) -> ImageVector
)
