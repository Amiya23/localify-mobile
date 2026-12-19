package com.amiya.localify.ui.search

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector

object SearchIcons {
    val Search: ImageVector = Icons.Default.Search
    val SearchOutlined: ImageVector = Icons.Outlined.Search

    fun Search(selected: Boolean): ImageVector = if (selected) Search else SearchOutlined
}