package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AlAmirLightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    primaryContainer = VaultBlueSoft,
    onPrimaryContainer = NavyDeep,
    secondary = VaultGreen,
    onSecondary = Color.White,
    secondaryContainer = VaultGreenSoft,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = VaultPurple,
    onTertiary = Color.White,
    tertiaryContainer = VaultPurpleSoft,
    onTertiaryContainer = Color(0xFF4C1D95),
    background = SlateBg,
    onBackground = DarkInk,
    surface = CardWhite,
    onSurface = DarkInk,
    surfaceVariant = Color(0xFFF8FAFC),
    onSurfaceVariant = MutedText,
    outline = CardBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedSoft,
    onErrorContainer = DangerRed
)

val AlAmirShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AlAmirProTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = AlAmirLightColorScheme,
            typography = AlAmirTypography,
            shapes = AlAmirShapes,
            content = content
        )
    }
}
