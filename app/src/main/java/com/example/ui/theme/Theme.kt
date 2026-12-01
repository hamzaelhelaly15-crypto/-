package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val NeonGlassColorScheme = darkColorScheme(
    primary = RoyalPurple,
    onPrimary = Color.White,
    primaryContainer = RoyalPurpleContainer,
    onPrimaryContainer = OnRoyalPurpleContainer,
    secondary = ElectricBlue,
    onSecondary = Color(0xFF070A14),
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = OnElectricBlueContainer,
    tertiary = ElegantGold,
    onTertiary = Color(0xFF070A14),
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    background = NeonBackground,
    onBackground = Color(0xFFF3EFFA),
    surface = NeonSurface,
    onSurface = Color(0xFFF3EFFA),
    surfaceVariant = NeonSurfaceVariant,
    onSurfaceVariant = Color(0xFFB8B2D0),
    outline = NeonOutline,
    outlineVariant = NeonOutlineActive,
    error = LossRed,
    onError = Color.White,
    errorContainer = LossRedContainer,
    onErrorContainer = Color(0xFFFFD2D8)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NationalLogisticsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = NeonGlassColorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
