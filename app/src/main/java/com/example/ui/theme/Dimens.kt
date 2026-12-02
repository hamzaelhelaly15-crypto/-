package com.example.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Compact Neon Glassmorphism layout & sizing tokens.
 * Bottom navigation bar dimensions are strictly preserved while cards, icons, and spacing are compact.
 */
object FinanceDimens {
    // Bottom Navigation Bar (KEPT UNCHANGED per user request)
    val BottomNavHeight = 76.dp
    val BottomNavIconSize = 24.dp
    val BottomNavTouchTarget = 48.dp
    val BottomNavLabelSize = 12.sp
    val BottomNavIconLabelGap = 5.dp

    // Compact Card & List Badges
    val CardIconSize = 15.dp
    val CardIconContainerSize = 30.dp
    val CardIconCornerRadius = 9.dp

    // Compact Primary Actions & Top Bar Controls
    val PrimaryActionIconSize = 16.dp
    val PrimaryActionButtonSize = 40.dp
    val TopBarButtonSize = 34.dp
    val TopBarIconSize = 16.dp
    val TopBarLogoSize = 22.dp
    val SmallIconButtonSize = 32.dp
    val SmallActionIconSize = 17.dp
    val MaxStandardIconSize = 20.dp

    // Compact AI Assistant Bar
    val AiAssistantIconSize = 16.dp
    val AiMicIconSize = 18.dp
    val AiSendIconSize = 16.dp
    val AiComposerButtonSize = 40.dp

    // Compact Global Rhythm & Spacing
    val CardGap = 7.dp
    val CardInnerPadding = 10.dp
    val ScreenHorizontalPadding = 10.dp
    val ScreenVerticalPadding = 8.dp
    val CardCornerRadius = 12.dp
    val HeroCornerRadius = 14.dp
}
