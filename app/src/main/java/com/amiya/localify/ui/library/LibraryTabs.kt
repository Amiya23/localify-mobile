package com.amiya.localify.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amiya.localify.R
import com.amiya.localify.core.designsystem.LocalifyColors

/**
 * Library content filter. Held in UI state, not the ViewModel: switching tabs must not
 * restart the data subscriptions.
 *
 * [arg] is the value used in the navigation route (`library?tab=artists`) so Home and
 * Search can deep-link straight to a tab.
 */
enum class LibraryTab(val arg: String) {
    ALL("all"),
    PLAYLISTS("playlists"),
    ARTISTS("artists"),
    ALBUMS("albums");

    companion object {
        fun fromArg(arg: String?): LibraryTab =
            entries.firstOrNull { it.arg == arg } ?: ALL
    }
}

@Composable
fun LibraryTabRow(
    selected: LibraryTab,
    onSelect: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Narrow screens (the 360dp target) cannot fit four chips; scroll instead
            // of clipping the last tab.
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LibraryTab.entries.forEach { tab ->
            val isSelected = tab == selected
            AssistChip(
                onClick = { onSelect(tab) },
                label = {
                    Text(
                        text = stringResource(
                            when (tab) {
                                LibraryTab.ALL -> R.string.library_tab_all
                                LibraryTab.PLAYLISTS -> R.string.library_tab_playlists
                                LibraryTab.ARTISTS -> R.string.library_tab_artists
                                LibraryTab.ALBUMS -> R.string.library_tab_albums
                            }
                        ),
                        fontSize = 12.sp
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (isSelected) LocalifyColors.PrimaryRed else LocalifyColors.SurfaceElevated,
                    labelColor = if (isSelected) LocalifyColors.TextPrimary else LocalifyColors.TextSecondary
                ),
                border = null
            )
        }
    }
}
