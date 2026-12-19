package com.amiya.localify.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.ui.graphics.vector.ImageVector

object LibraryIcons {
    val Library: ImageVector = Icons.Default.MusicNote
    val LibraryOutlined: ImageVector = Icons.Outlined.MusicNote

    fun Library(selected: Boolean): ImageVector = if (selected) Library else LibraryOutlined
}