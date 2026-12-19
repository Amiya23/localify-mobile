package com.amiya.localify.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Localify shapes — minimal, consistent corner radii.
 * No excessive rounded containers per DESIGN.md.
 */
object LocalifyShapes {

    val shapes = Shapes(
        // Small elements (buttons, chips, avatars)
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),

        // Medium elements (cards, sheets)
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),

        // Large elements (bottom sheets, dialogs)
        extraLarge = RoundedCornerShape(24.dp)
    )
}