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

private val LightColorScheme = lightColorScheme(
    primary = RoyalPurple,
    onPrimary = Color.White,
    primaryContainer = RoyalPurpleContainer,
    onPrimaryContainer = OnRoyalPurpleContainer,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = OnElectricBlueContainer,
    tertiary = ElegantGold,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    background = PearlBackground,
    onBackground = Color(0xFF181320),
    surface = PureSurface,
    onSurface = Color(0xFF181320),
    surfaceVariant = PearlSurfaceVariant,
    onSurfaceVariant = Color(0xFF4F4660),
    outline = PearlOutline,
    error = LossRed,
    onError = Color.White,
    errorContainer = LossRedContainer,
    onErrorContainer = Color(0xFF5F0A0A)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkRoyalPurple,
    onPrimary = Color(0xFF28004A),
    primaryContainer = RoyalPurpleDeep,
    onPrimaryContainer = Color(0xFFF3E5FF),
    secondary = DarkElectricBlue,
    onSecondary = Color(0xFF00235A),
    secondaryContainer = Color(0xFF003B99),
    onSecondaryContainer = Color(0xFFD9E9FF),
    tertiary = DarkGold,
    onTertiary = Color(0xFF3A2900),
    tertiaryContainer = Color(0xFF563E00),
    onTertiaryContainer = Color(0xFFFFEBA8),
    background = DarkBackground,
    onBackground = Color(0xFFF3EFFA),
    surface = DarkSurface,
    onSurface = Color(0xFFF3EFFA),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBC1DC),
    outline = Color(0xFF413657),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF690005)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NationalLogisticsTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
