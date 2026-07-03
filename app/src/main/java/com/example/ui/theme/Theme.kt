package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.viewmodel.PremiumTheme

private val SophisticatedDarkColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color.Black,
    secondary = SteelBlue,
    onSecondary = Color.White,
    tertiary = WarmSand,
    onTertiary = DeepNavy,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkBackground,
    onSurfaceVariant = DarkText,
    error = AlertRed,
    onError = Color.White
)

private val EmeraldVelvetColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color.Black,
    secondary = Color(0xFF1E8E5A),
    onSecondary = Color.White,
    tertiary = Color(0xFF82E0AA),
    onTertiary = Color(0xFF072216),
    background = Color(0xFF072216),
    onBackground = Color.White,
    surface = Color(0xFF0E3A24),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF072216),
    onSurfaceVariant = Color.White,
    error = AlertRed,
    onError = Color.White
)

private val CosmicCharcoalColorScheme = darkColorScheme(
    primary = Color(0xFFFFBF00),
    onPrimary = Color.Black,
    secondary = Color(0xFF333333),
    onSecondary = Color.White,
    tertiary = Color(0xFF555555),
    onTertiary = Color.White,
    background = Color(0xFF121212),
    onBackground = Color.White,
    surface = Color(0xFF1E1E1E),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF121212),
    onSurfaceVariant = Color.White,
    error = AlertRed,
    onError = Color.White
)

private val RoyalAmethystColorScheme = darkColorScheme(
    primary = Color(0xFFDFB5FF),
    onPrimary = Color.Black,
    secondary = Color(0xFF2B1A40),
    onSecondary = Color.White,
    tertiary = Gold,
    onTertiary = Color.Black,
    background = Color(0xFF120B1E),
    onBackground = Color.White,
    surface = Color(0xFF1D112E),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF120B1E),
    onSurfaceVariant = Color.White,
    error = AlertRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = Color.White,
    secondary = SteelBlue,
    onSecondary = Color.White,
    tertiary = Gold,
    onTertiary = Color.Black,
    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    error = AlertRed,
    onError = Color.White
)

@Composable
fun AtiswiniTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    theme: PremiumTheme = PremiumTheme.SOPHISTICATED_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = if (!darkTheme) {
        LightColorScheme
    } else {
        when (theme) {
            PremiumTheme.SOPHISTICATED_DARK -> SophisticatedDarkColorScheme
            PremiumTheme.EMERALD_VELVET -> EmeraldVelvetColorScheme
            PremiumTheme.COSMIC_CHARCOAL -> CosmicCharcoalColorScheme
            PremiumTheme.ROYAL_AMETHYST -> RoyalAmethystColorScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
